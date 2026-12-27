/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

class State {
    constructor() {
        this.blend = false;
        this.srcColor = 1;
        this.dstColor = 0;
        this.srcAlpha = 1;
        this.dstAlpha = 0;
        this.equation = 0x8006;
        this.mask = 15;
        this.depthTest = false;
        this.depthMask = true;
        this.depthFunc = 0x201;
        this.cull = false;
        this.cullFace = 0x405;
        this.offset = false;
        this.offsetFactor = 0;
        this.offsetUnits = 0;
        this.changed = true;
        this.text = "";
    }

    set(name, value) {
        if (this[name] !== value) {
            this[name] = value;
            this.changed = true;
        }
    }

    key() {
        if (this.changed) {
            this.changed = false;
            this.text = (this.blend ? this.srcColor + "," + this.dstColor + "," + this.srcAlpha + "," + this.dstAlpha + "," + this.equation : "-")
                + "," + this.mask + "," + (this.depthTest ? this.depthFunc + (this.depthMask ? "w" : "r") : "-")
                + "," + (this.cull ? this.cullFace : "-") + "," + (this.offset ? this.offsetFactor + "/" + this.offsetUnits : "-");
        }
        return this.text;
    }
}

class VertexArray {
    constructor() {
        this.attributes = [];
        this.index = null;
        this.layouts = new Map();
    }

    attribute(i) {
        return this.attributes[i] || (this.attributes[i] = { on: false, buffer: null, size: 4, type: 0x1406, normalized: false, stride: 0, offset: 0, divisor: 0 });
    }

    changed() {
        if (this.layouts.size) {
            this.layouts.clear();
        }
    }
}

const QUERIES = {
    0x1F00: "Reflex", 0x1F02: "WebGL 2.0 (Reflex WebGPU)", 0x8B8C: "WebGL GLSL ES 3.00 (Reflex WebGPU)",
    0x0D33: 8192, 0x8872: 16, 0x8B4D: 32, 0x8B4C: 16, 0x8869: 16, 0x84E8: 8192, 0x8A34: 256, 0x8CDF: 8, 0x8824: 8, 0x84FF: 16,
    0x8073: 2048, 0x88FF: 256
};

//webgpu acting like webg

class Context {
    constructor(device, canvas, name) {
        this.device = device;
        this.canvas = canvas;
        this.name = name;
        this.drawingBufferWidth = canvas.width;
        this.drawingBufferHeight = canvas.height;
        this.screen = canvas.getContext("webgpu");
        this.screenFormat = navigator.gpu.getPreferredCanvasFormat();
        this.screen.configure({ device: device, format: this.screenFormat, alphaMode: "opaque" });
        this.serial = 0;
        this.encoder = null;
        this.pass = null;
        this.memory = new Memory(device);
        this.textures = new Textures(device, this);
        this.pipelines = new Pipelines(device);
        this.state = new State();
        this.nextProgram = 1;
        this.program = null;
        this.vao = this.mainVao = new VertexArray();
        this.arrayBuffer = null;
        this.uniformBuffer = null;
        this.uniformRanges = [];
        this.units = [];
        this.unit = 0;
        this.drawTarget = null;
        this.readTarget = null;
        this.renderbuffer = null;
        this.clearRgba = [0, 0, 0, 0];
        this.clearZ = 1;
        this.view = [0, 0, canvas.width, canvas.height];
        this.scissorOn = false;
        this.box = [0, 0, canvas.width, canvas.height];
        this.blendRgba = [0, 0, 0, 0];
        this.align = 4;
        this.pendingColor = null;
        this.pendingDepth = null;
        this.fans = new Map();
        this.textureGroups = new Map();
        this.uniformGroups = new Map();
        this.zeros = new Chunk(device, 256);
        new Float32Array(this.zeros.shadow.buffer)[3] = 1;
        this.zeros.touch(0, 16);
        this.zeros.upload(device.queue);
        this.draws = 0;
        this.stats = { draws: 0, passes: 0, frames: 0 };
        this.terrain = new Terrain(this);
    }

    commands() {
        this.endPass();
        return this.encoder || (this.encoder = this.device.createCommandEncoder());
    }

    endPass() {
        if (this.pendingColor || this.pendingDepth) {
            this.begin();
        }
        if (this.pass) {
            this.pass.end();
            this.pass = null;
        }
    }

    flush() {
        this.endPass();
        this.memory.upload();
        if (this.encoder) {
            this.device.queue.submit([this.encoder.finish()]);
            this.encoder = null;
        }
        this.serial++;
        this.memory.submitted();
    }

    begin() {
        if (this.pass) {
            return this.pass;
        }
        const target = this.target();
        const descriptor = { colorAttachments: [] };
        if (target.color) {
            target.color.texture.used = this.serial;
            descriptor.colorAttachments.push({
                view: target.color.texture.levelView(target.color.level),
                loadOp: this.pendingColor ? "clear" : "load",
                clearValue: this.pendingColor || undefined,
                storeOp: "store"
            });
        }
        if (target.depth) {
            target.depth.texture.used = this.serial;
            descriptor.depthStencilAttachment = {
                view: target.depth.texture.levelView(0),
                depthLoadOp: this.pendingDepth !== null ? "clear" : "load",
                depthClearValue: this.pendingDepth !== null ? this.pendingDepth : undefined,
                depthStoreOp: "store"
            };
        }
        this.pendingColor = null;
        this.pendingDepth = null;
        this.encoder = this.encoder || this.device.createCommandEncoder();
        this.pass = this.encoder.beginRenderPass(descriptor);
        this.stats.passes++;
        this.lastPipeline = null;
        this.lastGroup = null;
        this.lastBlocks = null;
        this.lastVertex = [];
        this.lastIndex = null;
        this.uniformOwner = null;
        this.viewDirty = true;
        return this.pass;
    }

    target() {
        const target = this.drawTarget;
        if (target.version !== target.checked) {
            target.checked = target.version;
            target.key = (target.color ? target.color.format : "-") + (target.depth ? target.depth.format : "-");
        }
        return target;
    }

    size(target) {
        const part = target.color || target.depth;
        return [Math.max(1, part.texture.width >> part.level), Math.max(1, part.texture.height >> part.level)];
    }

    applyView(target) {
        if (!this.viewDirty) {
            return;
        }
        this.viewDirty = false;
        const [width, height] = this.size(target);
        this.pass.setViewport(this.view[0], this.view[1], Math.max(0, this.view[2]), Math.max(0, this.view[3]), 0, 1);
        if (this.scissorOn) {
            const x = Math.max(0, Math.min(width, this.box[0]));
            const y = Math.max(0, Math.min(height, this.box[1]));
            this.pass.setScissorRect(x, y, Math.max(0, Math.min(width, this.box[0] + this.box[2]) - x), Math.max(0, Math.min(height, this.box[1] + this.box[3]) - y));
        } else {
            this.pass.setScissorRect(0, 0, width, height);
        }
        this.pass.setBlendConstant(this.blendRgba);
    }

    switch(name, on) {
        switch (name) {
            case 0x0BE2: this.state.set("blend", on); break;
            case 0x0B71: this.state.set("depthTest", on); break;
            case 0x0B44: this.state.set("cull", on); break;
            case 0x8037: this.state.set("offset", on); break;
            case 0x0C11: this.scissorOn = on; this.viewDirty = true;
        }
    }

    enable(name) {
        this.switch(name, true);
    }

    disable(name) {
        this.switch(name, false);
    }

    clearColor(r, g, b, a) {
        this.clearRgba = [r, g, b, a];
    }

    clearDepth(depth) {
        this.clearZ = Math.max(0, Math.min(1, depth));
    }

    clear(bits) {
        const target = this.target();
        const color = !!(bits & 0x4000) && !!target.color && this.state.mask !== 0;
        const depth = !!(bits & 0x100) && !!target.depth && this.state.depthMask;
        if (!color && !depth) {
            return;
        }
        if (this.scissorOn || color && this.state.mask !== 15) {
            this.clearPart(target, color, depth);
            return;
        }
        if (this.pass) {
            this.endPass();
        }
        if (color) {
            this.pendingColor = this.clearRgba;
        }
        if (depth) {
            this.pendingDepth = this.clearZ;
        }
    }

    clearPart(target, color, depth) {
        const pass = this.begin();
        this.applyView(target);
        const [width, height] = this.size(target);
        pass.setViewport(0, 0, width, height, 0, 1);
        this.viewDirty = true;
        pass.setPipeline(this.pipelines.clear(target, color ? this.state.mask : 0, depth));
        this.lastPipeline = null;
        this.numbers([...this.clearRgba, this.clearZ, 0, 0, 0]);
        pass.setBindGroup(1, this.emptyGroup());
        this.lastGroup = null;
        pass.draw(4);
    }

    emptyGroup() {
        return this.noTextures || (this.noTextures = this.device.createBindGroup({ layout: this.pipelines.textureLayout(0), entries: [] }));
    }

    numbers(list) {
        const offset = this.memory.uniform(list.length * 4);
        const chunk = this.memory.uniforms[this.memory.uniformAt];
        new Float32Array(chunk.shadow.buffer, offset, list.length).set(list);
        chunk.touch(offset, offset + list.length * 4);
        this.pass.setBindGroup(0, this.uniformGroup(chunk), [offset]);
        this.uniformOwner = null;
    }

    uniformGroup(chunk) {
        let group = this.uniformGroups.get(chunk);
        if (!group) {
            group = this.device.createBindGroup({ layout: this.pipelines.uniformLayout, entries: [{ binding: 0, resource: { buffer: chunk.gpu, size: 2048 } }] });
            this.uniformGroups.set(chunk, group);
        }
        return group;
    }

    depthFunc(value) {
        this.state.set("depthFunc", value);
    }

    depthMask(value) {
        this.state.set("depthMask", !!value);
    }

    cullFace(value) {
        this.state.set("cullFace", value);
    }

    frontFace() {
    }

    lineWidth() {
    }

    hint() {
    }

    viewport(x, y, width, height) {
        this.view = [x, y, width, height];
        this.viewDirty = true;
    }

    scissor(x, y, width, height) {
        this.box = [x, y, width, height];
        this.viewDirty = true;
    }

    blendFunc(source, destination) {
        this.blendFuncSeparate(source, destination, source, destination);
    }

    blendFuncSeparate(srcColor, dstColor, srcAlpha, dstAlpha) {
        this.state.set("srcColor", srcColor);
        this.state.set("dstColor", dstColor);
        this.state.set("srcAlpha", srcAlpha);
        this.state.set("dstAlpha", dstAlpha);
    }

    blendEquation(value) {
        this.state.set("equation", value);
    }

    blendColor(r, g, b, a) {
        this.blendRgba = [r, g, b, a];
        this.viewDirty = true;
    }

    colorMask(r, g, b, a) {
        this.state.set("mask", (r ? 1 : 0) | (g ? 2 : 0) | (b ? 4 : 0) | (a ? 8 : 0));
    }

    polygonOffset(factor, units) {
        this.state.set("offsetFactor", factor);
        this.state.set("offsetUnits", units);
    }

    createBuffer() {
        return { chunk: null, size: 0, used: -1, end: 0 };
    }

    deleteBuffer(buffer) {
        if (buffer && buffer.chunk) {
            this.memory.retire(buffer.chunk);
            buffer.chunk = null;
        }
    }

    bindBuffer(target, buffer) {
        if (target === 0x8892) {
            this.arrayBuffer = buffer;
        } else if (target === 0x8893) {
            this.vao.index = buffer;
        } else if (target === 0x8A11) {
            this.uniformBuffer = buffer;
        }
    }

    bound(target) {
        return target === 0x8892 ? this.arrayBuffer : target === 0x8893 ? this.vao.index : this.uniformBuffer;
    }

    bufferData(target, data) {
        const buffer = this.bound(target);
        const size = typeof data === "number" ? data : data.byteLength;
        if (!buffer.chunk || buffer.used === this.serial || buffer.chunk.size < size || buffer.chunk.size > size * 2 + 256) {
            if (buffer.chunk) {
                this.memory.retire(buffer.chunk);
            }
            buffer.chunk = this.memory.take(size);
        }
        buffer.size = size;
        buffer.used = -1;
        buffer.end = 0;
        if (typeof data !== "number") {
            buffer.chunk.put(new Uint8Array(data.buffer, data.byteOffset, data.byteLength), 0);
            this.memory.dirty.add(buffer.chunk);
        }
    }

    bufferSubData(target, offset, data, from, length) {
        if (target >= TERRAIN && target <= TERRAIN_FRAME) {
            this.terrain.receive(target, offset, data, from, length);
            return;
        }
        const buffer = this.bound(target);
        if (buffer.used === this.serial && offset < buffer.end) {
            this.flush();
        }
        buffer.chunk.put(new Uint8Array(data.buffer, data.byteOffset, data.byteLength), offset);
        this.memory.dirty.add(buffer.chunk);
    }

    bindBufferRange(target, index, buffer, offset, size) {
        this.uniformRanges[index] = { buffer: buffer, offset: offset, size: size };
        this.uniformBuffer = buffer;
    }

    createVertexArray() {
        return new VertexArray();
    }

    deleteVertexArray(vao) {
        if (vao === this.vao) {
            this.vao = this.mainVao;
        }
    }

    bindVertexArray(vao) {
        this.vao = vao || this.mainVao;
    }

    enableVertexAttribArray(i) {
        const each = this.vao.attribute(i);
        if (!each.on) {
            each.on = true;
            this.vao.changed();
        }
    }

    disableVertexAttribArray(i) {
        const each = this.vao.attribute(i);
        if (each.on) {
            each.on = false;
            this.vao.changed();
        }
    }

    vertexAttribPointer(i, size, type, normalized, stride, offset) {
        const each = this.vao.attribute(i);
        each.buffer = this.arrayBuffer;
        each.size = size;
        each.type = type;
        each.normalized = !!normalized;
        each.stride = stride;
        each.offset = offset;
        this.vao.changed();
    }

    vertexAttribDivisor(i, divisor) {
        this.vao.attribute(i).divisor = divisor;
        this.vao.changed();
    }

    createTexture() {
        return this.textures.create();
    }

    deleteTexture(texture) {
        if (texture && texture.gpu) {
            this.memory.rubbish.push(texture.gpu);
            texture.gpu = null;
            texture.changed();
            for (let i = 0; i < this.units.length; i++) {
                if (this.units[i] === texture) {
                    this.units[i] = null;
                }
            }
        }
    }

    activeTexture(unit) {
        this.unit = unit - 0x84C0;
    }

    bindTexture(target, texture) {
        this.units[this.unit] = target === 0x0DE1 ? texture : null;
    }

    texParameteri(target, name, value) {
        const texture = this.units[this.unit];
        const field = { 0x2801: "minFilter", 0x2800: "magFilter", 0x2802: "wrapS", 0x2803: "wrapT", 0x813D: "maxLevel", 0x813B: "maxLod", 0x813A: "minLod", 0x84FE: "anisotropy" }[name];
        if (!texture || !field || texture[field] === value) {
            return;
        }
        texture[field] = value;
        texture.sampler = null;
        if (field === "maxLevel") {
            texture.changed();
        }
    }

    texParameterf(target, name, value) {
        this.texParameteri(target, name, value);
    }

    pixelStorei(name, value) {
        if (name === 0x0CF5) {
            this.align = value;
        }
    }

    texImage2D(target, level, internal, width, height, border, format, type, data) {
        const texture = this.units[this.unit];
        if (texture) {
            this.textures.image(texture, level, internal, width, height, format, type, data, this.align);
        }
    }

    texImage3D() {
    }

    texStorage2D(target, levels, internal, width, height) {
        const texture = this.units[this.unit];
        this.textures.allocate(texture, width, height, levels, FORMATS[internal] || "rgba8unorm");
        texture.levels = levels;
        texture.changed();
    }

    texSubImage2D(target, level, x, y, width, height, format, type, data) {
        const texture = this.units[this.unit];
        if (texture && data) {
            this.textures.write(texture, level, x, y, width, height, format, type, data, this.align);
        }
    }

    copyTexSubImage2D(target, level, x, y, fromX, fromY, width, height) {
        const texture = this.units[this.unit];
        const from = this.readTarget.color;
        if (!texture || !texture.gpu || !from) {
            return;
        }
        const encoder = this.commands();
        texture.used = this.serial;
        if (from.format === texture.format && from.texture !== texture) {
            const [fullWidth, fullHeight] = this.size(this.readTarget);
            width = Math.min(width, fullWidth - fromX, (texture.width >> level) - x);
            height = Math.min(height, fullHeight - fromY, (texture.height >> level) - y);
            if (width > 0 && height > 0) {
                encoder.copyTextureToTexture({ texture: from.texture.gpu, mipLevel: from.level, origin: [fromX, fromY] },
                    { texture: texture.gpu, mipLevel: level, origin: [x, y] }, [width, height]);
            }
        }
    }

    generateMipmap() {
        const texture = this.units[this.unit];
        if (!texture || !texture.gpu) {
            return;
        }
        const levels = 1 + Math.floor(Math.log2(Math.max(texture.width, texture.height)));
        if (texture.space < levels) {
            this.textures.grow(texture);
        }
        texture.levels = levels;
        texture.changed();
        for (let i = 1; i < levels; i++) {
            this.copy(texture.levelView(i - 1), texture.levelView(i), texture.format, [0, 1, 1, 0], [-1, -1, 1, 1], true, false);
        }
        texture.used = this.serial;
    }

    copy(from, to, format, uv, spot, linear, opaque) {
        const pass = this.commands().beginRenderPass({ colorAttachments: [{ view: to, loadOp: "load", storeOp: "store" }] });
        this.pass = pass;
        pass.setPipeline(this.pipelines.copy(format, opaque));
        this.numbers([...uv, ...spot]);
        this.linear = this.linear || this.device.createSampler({ minFilter: "linear", magFilter: "linear" });
        this.nearest = this.nearest || this.device.createSampler({});
        pass.setBindGroup(1, this.device.createBindGroup({
            layout: this.pipelines.textureLayout(1),
            entries: [{ binding: 0, resource: from }, { binding: 1, resource: linear ? this.linear : this.nearest }]
        }));
        pass.draw(4);
        pass.end();
        this.pass = null;
    }

    createFramebuffer() {
        return { color: null, depth: null, version: 1, checked: 0, key: "" };
    }

    deleteFramebuffer() {
    }

    createRenderbuffer() {
        return this.textures.create();
    }

    deleteRenderbuffer(buffer) {
        this.deleteTexture(buffer);
    }

    bindRenderbuffer(target, buffer) {
        this.renderbuffer = buffer;
    }

    renderbufferStorage(target, internal, width, height) {
        this.endPass();
        this.textures.allocate(this.renderbuffer, width, height, 1, FORMATS[internal] || "rgba8unorm");
        this.renderbuffer.levels = 1;
    }

    bindFramebuffer(target, framebuffer) {
        if (target !== 0x8CA8 && framebuffer !== this.drawTarget) {
            this.endPass();
            this.drawTarget = framebuffer;
        }
        if (target !== 0x8CA9) {
            this.readTarget = framebuffer;
        }
    }

    attach(target, place, texture, level) {
        this.endPass();
        const framebuffer = target === 0x8CA8 ? this.readTarget : this.drawTarget;
        const part = texture ? { texture: texture, level: level, get format() { return texture.format; } } : null;
        if (place === 0x8CE0) {
            framebuffer.color = part;
        } else if (place === 0x8D00 || place === 0x821A) {
            framebuffer.depth = part;
        }
        framebuffer.version++;
    }

    framebufferTexture2D(target, place, kind, texture, level) {
        this.attach(target, place, texture, level);
    }

    framebufferRenderbuffer(target, place, kind, buffer) {
        this.attach(target, place, buffer, 0);
    }

    framebufferTextureLayer() {
    }

    checkFramebufferStatus() {
        return 0x8CD5;
    }

    drawBuffers() {
    }

    readBuffer() {
    }

    //everything is upside down so flip it
    blitFramebuffer(x0, y0, x1, y1, toX0, toY0, toX1, toY1, bits, filter) {
        const from = this.readTarget;
        const to = this.drawTarget;
        this.endPass();
        if (!to) {
            this.present(from.color);
            return;
        }
        if (bits & 0x100 && from.depth && to.depth) {
            const a = from.depth.texture;
            const b = to.depth.texture;
            if (a.width === b.width && a.height === b.height) {
                this.commands().copyTextureToTexture({ texture: a.gpu }, { texture: b.gpu }, [a.width, a.height]);
                a.used = b.used = this.serial;
            }
        }
        if (bits & 0x4000 && from.color && to.color) {
            const [width, height] = this.size(from);
            const [toWidth, toHeight] = this.size(to);
            const spot = [toX0 / toWidth * 2 - 1, 1 - toY1 / toHeight * 2, toX1 / toWidth * 2 - 1, 1 - toY0 / toHeight * 2];
            this.copy(from.color.texture.levelView(from.color.level), to.color.texture.levelView(to.color.level), to.color.format,
                [x0 / width, y1 / height, x1 / width, y0 / height], spot, filter === 0x2601, false);
            from.color.texture.used = to.color.texture.used = this.serial;
        }
    }

    present(color) {
        this.drawingBufferWidth = this.canvas.width;
        this.drawingBufferHeight = this.canvas.height;
        this.copy(color.texture.levelView(color.level), this.screen.getCurrentTexture().createView(), this.screenFormat, [0, 0, 1, 1], [-1, -1, 1, 1], false, true);
        this.flush();
        this.stats.frames++;
    }

    createShader(type) {
        return { vertex: type === 0x8B31, source: "", translated: null, error: "" };
    }

    shaderSource(shader, source) {
        shader.source = source;
    }

    compileShader(shader) {
        try {
            shader.translated = new Translator(shader.source, shader.vertex);
        } catch (error) {
            shader.error = "" + error.message;
            console.error("[webgpu] couldnt translate a shader: " + shader.error);
        }
    }

    getShaderParameter(shader, name) {
        return name === 0x8B81 ? shader.translated !== null : 0;
    }

    getShaderInfoLog(shader) {
        return shader.error;
    }

    deleteShader() {
    }

    createProgram() {
        return { id: this.nextProgram++, shaders: [], bindings: new Map(), linked: null, error: "", vertexModules: new Map(), locations: new Map(), blockBindings: [] };
    }

    deleteProgram() {
    }

    attachShader(program, shader) {
        program.shaders.push(shader);
    }

    detachShader() {
    }

    bindAttribLocation(program, index, name) {
        program.bindings.set(name, index);
    }

    linkProgram(program) {
        const vertex = program.shaders.find((shader) => shader.vertex).translated;
        const fragment = program.shaders.find((shader) => !shader.vertex).translated;
        if (!vertex || !fragment) {
            program.error = "A shader is missing";
            return;
        }
        for (const input of vertex.inputs) {
            if (program.bindings.has(input.name)) {
                input.location = program.bindings.get(input.name);
            }
        }
        program.linked = linkShaders(vertex, fragment);
        program.fragmentModule = this.device.createShaderModule({ code: program.linked.fragmentCode });
        program.data = new ArrayBuffer(Math.max(16, program.linked.size));
        program.floats = new Float32Array(program.data);
        program.ints = new Int32Array(program.data);
        program.units = program.linked.samplers.map(() => 0);
        program.dirty = true;
        program.offset = -1;
    }

    getProgramParameter(program, name) {
        return name === 0x8B82 ? program.linked !== null : 0;
    }

    getProgramInfoLog(program) {
        return program.error;
    }

    useProgram(program) {
        this.program = program;
    }

    getAttribLocation(program, name) {
        const input = program.linked.inputs.find((each) => each.name === name);
        return input ? input.location : -1;
    }

    getUniformLocation(program, name) {
        const found = /^(\w+)(?:\[(\d+)\])?$/.exec(name);
        const sampler = program.linked.samplers.indexOf(found[1]);
        if (sampler >= 0) {
            return { program: program, sampler: sampler };
        }
        const uniform = program.linked.uniforms.get(found[1]);
        if (!uniform) {
            return null;
        }
        return { program: program, sampler: -1, at: (uniform.offset + (uniform.step || 0) * (+found[2] || 0)) / 4, layout: uniform };
    }

    getUniformBlockIndex(program, name) {
        return program.linked.blocks.findIndex((block) => block.name === name);
    }

    uniformBlockBinding(program, block, binding) {
        program.blockBindings[block] = binding;
    }

    floats(place, a, b, c, d, count) {
        if (!place) {
            return;
        }
        const list = place.program.floats;
        const at = place.at;
        if (list[at] !== Math.fround(a) || count > 1 && list[at + 1] !== Math.fround(b) || count > 2 && list[at + 2] !== Math.fround(c) || count > 3 && list[at + 3] !== Math.fround(d)) {
            list[at] = a;
            if (count > 1) {
                list[at + 1] = b;
            }
            if (count > 2) {
                list[at + 2] = c;
            }
            if (count > 3) {
                list[at + 3] = d;
            }
            place.program.dirty = true;
        }
    }

    uniform1f(place, a) {
        this.floats(place, a, 0, 0, 0, 1);
    }

    uniform2f(place, a, b) {
        this.floats(place, a, b, 0, 0, 2);
    }

    uniform3f(place, a, b, c) {
        this.floats(place, a, b, c, 0, 3);
    }

    uniform4f(place, a, b, c, d) {
        this.floats(place, a, b, c, d, 4);
    }

    uniform1i(place, a) {
        if (!place) {
            return;
        }
        if (place.sampler >= 0) {
            place.program.units[place.sampler] = a;
            return;
        }
        place.program.ints[place.at] = a;
        place.program.dirty = true;
    }

    uniform2i(place, a, b) {
        this.uniform4i(place, a, b);
    }

    uniform3i(place, a, b, c) {
        this.uniform4i(place, a, b, c);
    }

    uniform4i(place, ...values) {
        if (place) {
            values.forEach((value, i) => {
                if (value !== undefined) {
                    place.program.ints[place.at + i] = value;
                }
            });
            place.program.dirty = true;
        }
    }

    matrix(place, transpose, values) {
        if (!place) {
            return;
        }
        const { columns, rows } = place.layout;
        const step = rows === 2 ? 2 : 4;
        const list = place.program.floats;
        for (let c = 0; c < columns; c++) {
            for (let r = 0; r < rows; r++) {
                list[place.at + c * step + r] = values[transpose ? r * columns + c : c * rows + r];
            }
        }
        place.program.dirty = true;
    }

    uniformMatrix2fv(place, transpose, values) {
        this.matrix(place, transpose, values);
    }

    uniformMatrix3fv(place, transpose, values) {
        this.matrix(place, transpose, values);
    }

    uniformMatrix4fv(place, transpose, values) {
        this.matrix(place, transpose, values);
    }

    uniformMatrix3x2fv(place, transpose, values) {
        this.matrix(place, transpose, values);
    }

    uniformMatrix4x2fv(place, transpose, values) {
        this.matrix(place, transpose, values);
    }

    uniformMatrix4x3fv(place, transpose, values) {
        this.matrix(place, transpose, values);
    }

    prepare(mode, index, end, instances) {
        const program = this.program;
        if (!program || !program.linked || !this.drawTarget) {
            return null;
        }
        const linked = program.linked;
        let layout = this.vao.layouts.get(program.id);
        if (!layout) {
            layout = this.pipelines.vertexLayout(program, this.vao);
            this.vao.layouts.set(program.id, layout);
        }
        for (const slot of layout.slots) {
            if (slot.buffer && !slot.buffer.chunk) {
                return null;
            }
        }
        const target = this.target();
        const pass = this.begin();
        const pipeline = this.pipelines.get(program, layout, this.state, TOPOLOGIES[mode], index, target);
        if (pipeline !== this.lastPipeline) {
            this.lastPipeline = pipeline;
            pass.setPipeline(pipeline);
        }
        this.applyView(target);
        if (program.dirty || this.uniformOwner !== program || program.serial !== this.serial) {
            this.sendUniforms(program, pass);
        }
        this.sendTextures(program, pass);
        if (linked.blocks.length) {
            this.sendBlocks(program, pass);
        }
        for (let i = 0; i < layout.slots.length; i++) {
            const slot = layout.slots[i];
            const chunk = !slot.buffer ? this.zeros : slot.pack ? this.repack(slot, slot.divisor ? instances : Math.min(end, Math.floor(slot.buffer.size / slot.from))) : slot.buffer.chunk;
            if (this.lastVertex[i * 2] !== chunk || this.lastVertex[i * 2 + 1] !== slot.base) {
                this.lastVertex[i * 2] = chunk;
                this.lastVertex[i * 2 + 1] = slot.base;
                pass.setVertexBuffer(i, chunk.gpu, slot.base);
            }
            if (slot.buffer) {
                if (slot.buffer.used !== this.serial) {
                    slot.buffer.used = this.serial;
                    slot.buffer.end = 0;
                }
                slot.buffer.end = Math.max(slot.buffer.end, slot.base + slot.stride * (slot.divisor ? instances : end));
            }
        }
        this.stats.draws++;
        return pass;
    }

    repack(slot, count) {
        const chunk = this.memory.take(count * slot.stride);
        const from = slot.buffer.chunk.shadow;
        for (let i = 0; i < count; i++) {
            for (const part of slot.pack) {
                const at = i * slot.from + part.from;
                const to = i * slot.stride + part.to;
                for (let b = 0; b < part.size; b++) {
                    chunk.shadow[to + b] = from[at + b];
                }
            }
        }
        chunk.touch(0, count * slot.stride);
        this.memory.dirty.add(chunk);
        this.memory.retire(chunk);
        return chunk;
    }

    sendUniforms(program, pass) {
        if (program.dirty || program.serial !== this.serial) {
            const size = program.data.byteLength;
            program.offset = this.memory.uniform(size);
            program.chunk = this.memory.uniforms[this.memory.uniformAt];
            program.chunk.shadow.set(new Uint8Array(program.data), program.offset);
            program.chunk.touch(program.offset, program.offset + size);
            program.dirty = false;
            program.serial = this.serial;
        }
        pass.setBindGroup(0, this.uniformGroup(program.chunk), [program.offset]);
        this.uniformOwner = program;
    }

    sendTextures(program, pass) {
        const count = program.linked.samplers.length;
        let key = "" + count;
        for (let i = 0; i < count; i++) {
            const texture = this.sampled(program.units[i]);
            texture.used = this.serial;
            key += "," + texture.id + "." + texture.version + "." + this.textures.sampler(texture).id;
        }
        if (key === this.lastGroup) {
            return;
        }
        this.lastGroup = key;
        let group = count ? this.textureGroups.get(key) : this.emptyGroup();
        if (!group) {
            const entries = [];
            for (let i = 0; i < count; i++) {
                const texture = this.sampled(program.units[i]);
                entries.push({ binding: i * 2, resource: texture.viewForSampling() });
                entries.push({ binding: i * 2 + 1, resource: this.textures.sampler(texture).gpu });
            }
            group = this.device.createBindGroup({ layout: this.pipelines.textureLayout(count), entries: entries });
            if (this.textureGroups.size > 4096) {
                this.textureGroups.clear();
            }
            this.textureGroups.set(key, group);
        }
        pass.setBindGroup(1, group);
    }

    sampled(unit) {
        const texture = this.units[unit];
        return texture && texture.gpu && !texture.isDepth() ? texture : this.textures.empty;
    }

    sendBlocks(program, pass) {
        const blocks = program.linked.blocks;
        const entries = [];
        const offsets = [];
        blocks.forEach((block, i) => {
            const range = this.uniformRanges[program.blockBindings[i] || 0];
            const buffer = range && range.buffer;
            const chunk = buffer && buffer.chunk;
            entries.push({ binding: i, resource: { buffer: chunk ? chunk.gpu : this.zeros.gpu, size: chunk ? range.size + 15 & ~15 : 256 } });
            offsets.push(chunk ? range.offset : 0);
            if (chunk) {
                buffer.used = this.serial;
                buffer.end = buffer.size;
            }
        });
        pass.setBindGroup(2, this.device.createBindGroup({ layout: this.pipelines.blockLayout(blocks.length), entries: entries }), offsets);
    }

    drawArrays(mode, first, count) {
        if (mode >= TERRAIN && mode <= TERRAIN_RESET) {
            this.terrain.command(mode, first);
            return;
        }
        this.drawArraysInstanced(mode, first, count, 1);
    }

    drawArraysInstanced(mode, first, count, instances) {
        if (count <= 0 || instances <= 0) {
            return;
        }
        const round = mode === 6 || mode === 2;
        const pass = this.prepare(mode, round ? "uint32" : null, first + count, instances);
        if (!pass) {
            return;
        }
        if (!round) {
            pass.draw(count, instances, first, 0);
            return;
        }
        const fan = this.fan(mode, count);
        pass.setIndexBuffer(fan.gpu, "uint32");
        this.lastIndex = null;
        pass.drawIndexed(fan.count, instances, 0, first, 0);
    }

    //webgpu dont have triangle fans for some fucking reason
    fan(mode, count) {
        const key = mode + ":" + count;
        let found = this.fans.get(key);
        if (!found) {
            const list = [];
            if (mode === 6) {
                for (let i = 2; i < count; i++) {
                    list.push(0, i - 1, i);
                }
            } else {
                for (let i = 0; i <= count; i++) {
                    list.push(i % count);
                }
            }
            const chunk = new Chunk(this.device, Math.max(4, list.length * 4));
            chunk.put(new Uint8Array(new Uint32Array(list).buffer), 0);
            chunk.upload(this.device.queue);
            found = { gpu: chunk.gpu, count: list.length };
            this.fans.set(key, found);
        }
        return found;
    }

    drawElements(mode, count, type, offset) {
        this.drawElementsInstanced(mode, count, type, offset, 1);
    }

    drawRangeElements(mode, start, end, count, type, offset) {
        this.drawElementsInstanced(mode, count, type, offset, 1, end + 1);
    }

    drawElementsInstanced(mode, count, type, offset, instances, end) {
        const buffer = this.vao.index;
        if (count <= 0 || instances <= 0 || !buffer || !buffer.chunk) {
            return;
        }
        const wide = type === 0x1405;
        const format = wide ? "uint32" : "uint16";
        const pass = this.prepare(mode, format, end || 1 << 30, instances);
        if (!pass) {
            return;
        }
        if (this.lastIndex !== buffer.chunk || this.lastFormat !== format) {
            this.lastIndex = buffer.chunk;
            this.lastFormat = format;
            pass.setIndexBuffer(buffer.chunk.gpu, format);
        }
        buffer.used = this.serial;
        buffer.end = Math.max(buffer.end, offset + count * (wide ? 4 : 2));
        pass.drawIndexed(count, instances, offset / (wide ? 4 : 2), 0, 0);
    }

    readPixels(x, y, width, height, format, type, data) {
        data.fill(0);
    }

    createQuery() {
        return {};
    }

    beginQuery() {
    }

    endQuery() {
    }

    deleteQuery() {
    }

    getQueryParameter() {
        return 1;
    }

    getParameter(name) {
        return name === 0x1F01 || name === 0x9246 ? "WebGPU (" + this.name + ")" : name === 0x9245 ? "Reflex" : QUERIES[name] || 0;
    }

    getExtension(name) {
        return ["EXT_texture_filter_anisotropic", "WEBGL_debug_renderer_info"].includes(name) ? {} : null;
    }

    getSupportedExtensions() {
        return ["EXT_texture_filter_anisotropic", "WEBGL_debug_renderer_info"];
    }

    getContextAttributes() {
        return { alpha: false };
    }

    //no errors ever trust meee
    getError() {
        return 0;
    }

    isContextLost() {
        return this.lost === true;
    }

}
