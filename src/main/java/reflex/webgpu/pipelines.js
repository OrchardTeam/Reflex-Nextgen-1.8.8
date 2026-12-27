/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

const COPY_CODE = `
struct Part { source: vec4<f32>, place: vec4<f32> }
@group(0) @binding(0) var<uniform> part: Part;
@group(1) @binding(0) var image: texture_2d<f32>;
@group(1) @binding(1) var how: sampler;
struct Passed { @builtin(position) spot: vec4<f32>, @location(0) uv: vec2<f32> }
@vertex fn vertex(@builtin(vertex_index) i: u32) -> Passed {
    let at = vec2<f32>(f32(i & 1u), f32(i >> 1u));
    var passed: Passed;
    passed.spot = vec4<f32>(mix(part.place.xy, part.place.zw, at), 0.0, 1.0);
    passed.uv = mix(part.source.xy, part.source.zw, at);
    return passed;
}
@fragment fn fragment(passed: Passed) -> @location(0) vec4<f32> {
    return textureSampleLevel(image, how, passed.uv, 0.0);
}
@fragment fn opaque(passed: Passed) -> @location(0) vec4<f32> {
    return vec4<f32>(textureSampleLevel(image, how, passed.uv, 0.0).rgb, 1.0);
}`;

const CLEAR_CODE = `
struct Clear { color: vec4<f32>, depth: vec4<f32> }
@group(0) @binding(0) var<uniform> clear: Clear;
@vertex fn vertex(@builtin(vertex_index) i: u32) -> @builtin(position) vec4<f32> {
    return vec4<f32>(f32(i & 1u) * 2.0 - 1.0, f32(i >> 1u) * 2.0 - 1.0, clear.depth.x, 1.0);
}
@fragment fn fragment() -> @location(0) vec4<f32> {
    return clear.color;
}`;

const BLENDS = {
    0: "zero", 1: "one", 0x300: "src", 0x301: "one-minus-src", 0x302: "src-alpha", 0x303: "one-minus-src-alpha",
    0x304: "dst-alpha", 0x305: "one-minus-dst-alpha", 0x306: "dst", 0x307: "one-minus-dst", 0x308: "src-alpha-saturated",
    0x8001: "constant", 0x8002: "one-minus-constant", 0x8003: "constant", 0x8004: "one-minus-constant"
};
const EQUATIONS = { 0x8006: "add", 0x800A: "subtract", 0x800B: "reverse-subtract", 0x8007: "min", 0x8008: "max" };
const COMPARES = {
    0x200: "never", 0x201: "less", 0x202: "equal", 0x203: "less-equal",
    0x204: "greater", 0x205: "not-equal", 0x206: "greater-equal", 0x207: "always"
};
const TOPOLOGIES = { 0: "point-list", 1: "line-list", 2: "line-strip", 3: "line-strip", 4: "triangle-list", 5: "triangle-strip", 6: "triangle-list" };
const ATTRIBUTES = {
    0x1406: { base: "f32", bytes: 4, plain: "float32" },
    0x140B: { base: "f32", bytes: 2, plain: "float16" },
    0x1400: { base: "i32", bytes: 1, plain: "sint8", normal: "snorm8" },
    0x1401: { base: "u32", bytes: 1, plain: "uint8", normal: "unorm8" },
    0x1402: { base: "i32", bytes: 2, plain: "sint16", normal: "snorm16" },
    0x1403: { base: "u32", bytes: 2, plain: "uint16", normal: "unorm16" },
    0x1404: { base: "i32", bytes: 4, plain: "sint32" },
    0x1405: { base: "u32", bytes: 4, plain: "uint32" }
};

function attributeFormat(each) {
    if (each.type === 0x8368) {
        return { base: "f32", size: 4, format: "unorm10-10-10-2" };
    }
    const kind = ATTRIBUTES[each.type];
    const normal = each.normalized && kind.normal;
    const count = each.size === 3 && kind.bytes < 4 ? 4 : each.size;
    return {
        base: normal ? "f32" : kind.base,
        size: count * kind.bytes,
        format: (normal || kind.plain) + (count > 1 ? "x" + count : "")
    };
}

class Pipelines {
    constructor(device) {
        this.device = device;
        this.cache = new Map();
        this.uniformLayout = device.createBindGroupLayout({
            entries: [{ binding: 0, visibility: 3, buffer: { type: "uniform", hasDynamicOffset: true } }]
        });
        this.textureLayouts = [];
        this.blockLayouts = [];
        this.own = new Map();
    }

    textureLayout(count) {
        if (!this.textureLayouts[count]) {
            const entries = [];
            for (let i = 0; i < count; i++) {
                entries.push({ binding: i * 2, visibility: 3, texture: { sampleType: "float" } });
                entries.push({ binding: i * 2 + 1, visibility: 3, sampler: { type: "filtering" } });
            }
            this.textureLayouts[count] = this.device.createBindGroupLayout({ entries: entries });
        }
        return this.textureLayouts[count];
    }

    blockLayout(count) {
        if (!this.blockLayouts[count]) {
            const entries = [];
            for (let i = 0; i < count; i++) {
                entries.push({ binding: i, visibility: 3, buffer: { type: "uniform", hasDynamicOffset: true } });
            }
            this.blockLayouts[count] = this.device.createBindGroupLayout({ entries: entries });
        }
        return this.blockLayouts[count];
    }

    layout(textures, blocks) {
        const groups = [this.uniformLayout, this.textureLayout(textures)];
        if (blocks) {
            groups.push(this.blockLayout(blocks));
        }
        return this.device.createPipelineLayout({ bindGroupLayouts: groups });
    }

    //10 bytes wasnt good enough for webgpu ig
    vertexLayout(program, vao, buffers) {
        const slots = [];
        const kinds = {};
        for (const input of program.linked.inputs) {
            const each = vao.attributes[input.location];
            if (!each || !each.on || !each.buffer) {
                slots.push({ buffer: null, stride: 0, divisor: 0, base: 0, list: [{ shaderLocation: input.location, offset: 0, format: "float32x4" }] });
                continue;
            }
            const format = attributeFormat(each);
            const stride = each.stride || format.size;
            kinds[input.location] = format.base;
            let slot = slots.find((other) => other.buffer === each.buffer && other.stride === stride && other.divisor === each.divisor
                && each.offset >= other.base && each.offset - other.base + format.size <= stride);
            if (!slot) {
                const near = vao.attributes.filter((other) => other && other.on && other.buffer === each.buffer && (other.stride || stride) === stride
                    && other.divisor === each.divisor && Math.abs(other.offset - each.offset) < stride);
                let base = Math.min(...near.map((other) => other.offset)) & ~3;
                if (each.offset - base + format.size > stride) {
                    base = each.offset & ~3;
                }
                slot = { buffer: each.buffer, stride: stride, divisor: each.divisor, base: base, list: [] };
                slots.push(slot);
            }
            slot.list.push({ shaderLocation: input.location, offset: each.offset - slot.base, format: format.format, size: format.size });
        }
        for (const slot of slots) {
            if (slot.stride % 4 === 0 && slot.list.every((each) => each.offset % Math.min(4, each.size || 4) === 0)) {
                continue;
            }
            slot.pack = [];
            slot.from = slot.stride;
            slot.stride = 0;
            for (const each of slot.list) {
                slot.pack.push({ from: slot.base + each.offset, to: slot.stride, size: each.size });
                each.offset = slot.stride;
                slot.stride += each.size + 3 & ~3;
            }
            slot.base = 0;
        }
        const key = slots.map((slot) => slot.stride + (slot.divisor ? "i" : "v") + slot.list.map((each) => each.shaderLocation + ":" + each.offset + each.format).join()).join("|");
        return { slots: slots, kinds: kinds, key: key };
    }

    get(program, layout, state, topology, index, target) {
        const key = program.id + ";" + layout.key + ";" + topology + (topology.endsWith("strip") ? index : "") + ";" + target.key + ";" + state.key();
        let found = this.cache.get(key);
        if (!found) {
            found = this.make(program, layout, state, topology, index, target);
            this.cache.set(key, found);
        }
        return found;
    }

    //40 settings just to draw a fucking triangle btw

    make(program, layout, state, topology, index, target) {
        const kinds = JSON.stringify(layout.kinds);
        let vertex = program.vertexModules.get(kinds);
        if (!vertex) {
            vertex = this.device.createShaderModule({ code: program.linked.vertexCode(layout.kinds) });
            program.vertexModules.set(kinds, vertex);
        }
        const buffers = layout.slots.map((slot) => ({ arrayStride: slot.stride, stepMode: slot.divisor ? "instance" : "vertex", attributes: slot.list.map((each) => ({ shaderLocation: each.shaderLocation, offset: each.offset, format: each.format })) }));
        return this.build(program, vertex, buffers, state, topology, index, target, this.layout(program.linked.samplers.length, program.linked.blocks.length));
    }

    build(program, vertex, buffers, state, topology, index, target, layout) {
        const blend = state.blend ? {
            color: { srcFactor: BLENDS[state.srcColor], dstFactor: BLENDS[state.dstColor], operation: EQUATIONS[state.equation] },
            alpha: { srcFactor: BLENDS[state.srcAlpha], dstFactor: BLENDS[state.dstAlpha], operation: EQUATIONS[state.equation] }
        } : undefined;
        if (blend && (state.equation === 0x8007 || state.equation === 0x8008)) {
            blend.color.srcFactor = blend.color.dstFactor = blend.alpha.srcFactor = blend.alpha.dstFactor = "one";
        }
        const list = topology.startsWith("triangle");
        const descriptor = {
            layout: layout,
            vertex: {
                module: vertex,
                buffers: buffers
            },
            primitive: { topology: topology, frontFace: "cw", cullMode: list && state.cull ? state.cullFace === 0x404 ? "front" : "back" : "none" },
            fragment: {
                module: program.fragmentModule,
                targets: target.color ? [{ format: target.color.format, blend: blend, writeMask: program.linked.colors ? state.mask : 0 }] : []
            }
        };
        if (topology.endsWith("strip") && index) {
            descriptor.primitive.stripIndexFormat = index;
        }
        if (target.depth) {
            descriptor.depthStencil = {
                format: target.depth.format,
                depthWriteEnabled: state.depthTest && state.depthMask,
                depthCompare: state.depthTest ? COMPARES[state.depthFunc] : "always"
            };
            if (state.offset && list) {
                descriptor.depthStencil.depthBias = Math.round(state.offsetUnits);
                descriptor.depthStencil.depthBiasSlopeScale = state.offsetFactor;
            }
        }
        return this.device.createRenderPipeline(descriptor);
    }

    copy(format, opaque) {
        const key = "copy" + format + opaque;
        let found = this.own.get(key);
        if (!found) {
            this.copyModule = this.copyModule || this.device.createShaderModule({ code: COPY_CODE });
            found = this.device.createRenderPipeline({
                layout: this.layout(1, 0),
                vertex: { module: this.copyModule, entryPoint: "vertex" },
                primitive: { topology: "triangle-strip" },
                fragment: { module: this.copyModule, entryPoint: opaque ? "opaque" : "fragment", targets: [{ format: format }] }
            });
            this.own.set(key, found);
        }
        return found;
    }

    clear(target, mask, depth) {
        const key = "clear" + target.key + mask + depth;
        let found = this.own.get(key);
        if (!found) {
            this.clearModule = this.clearModule || this.device.createShaderModule({ code: CLEAR_CODE });
            found = this.device.createRenderPipeline({
                layout: this.layout(0, 0),
                vertex: { module: this.clearModule },
                primitive: { topology: "triangle-strip" },
                fragment: { module: this.clearModule, targets: target.color ? [{ format: target.color.format, writeMask: mask }] : [] },
                depthStencil: target.depth ? { format: target.depth.format, depthWriteEnabled: depth, depthCompare: "always" } : undefined
            });
            this.own.set(key, found);
        }
        return found;
    }
}
