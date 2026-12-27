/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

const TERRAIN = 0x5E00;
const TERRAIN_CLEAR = 0x5E01;
const TERRAIN_RESET = 0x5E02;
const TERRAIN_SECTIONS = 0x5E03;
const TERRAIN_FRAME = 0x5E04;

const PAGE_QUADS = 64;
const PAGE_BYTES = PAGE_QUADS * 64;
const PAGE_WORDS = PAGE_BYTES / 4;
const FIRST_PAGES = 8192;
const BUCKETS = 16;
const TRANSLUCENT = 3;

const TERRAIN_FRAME_CODE = `
struct Frame {
    planes: array<vec4<f32>, 6>,
    block: vec4<i32>,
    part: vec4<f32>,
    eye: vec4<f32>,
    pages: u32,
    span: u32,
    time: i32,
    slide: u32
}
`;

const CULL_CODE = TERRAIN_FRAME_CODE + `
@group(0) @binding(0) var<uniform> frame: Frame;
@group(0) @binding(1) var<storage, read> pages: array<u32>;
@group(0) @binding(2) var<storage, read> sections: array<vec4<i32>>;
@group(0) @binding(3) var<storage, read_write> counts: array<atomic<u32>>;
@group(0) @binding(4) var<storage, read_write> list: array<u32>;
@group(0) @binding(5) var<storage, read_write> draws: array<u32>;

fn bucket(page: u32) -> i32 {
    if ((page & 0x80000000u) == 0u) {
        return -1;
    }
    let layer = (page >> 25u) & 3u;
    let section = sections[page & 0x3ffffu];
    if (layer == 3u || (section.w & 1) == 0) {
        return -1;
    }
    let corner = vec3<f32>(section.xyz - frame.block.xyz) - frame.part.xyz;
    var middle = corner + 8.0;
    var reach = vec3<f32>(8.0);
    if (frame.slide != 0u) {
        middle.y -= 8.0;
        reach.y += 8.0;
    }
    for (var i = 0; i < 6; i++) {
        let plane = frame.planes[i];
        if (dot(plane.xyz, middle) + dot(abs(plane.xyz), reach) + plane.w <= 0.0) {
            return -1;
        }
    }
    var low = frame.eye.xyz - corner + 1.0;
    let high = corner + 17.0 - frame.eye.xyz;
    if (frame.slide != 0u) {
        low.y += 16.0;
    }
    var faces = 64u;
    faces |= select(0u, 1u, high.y > 0.0) | select(0u, 2u, low.y > 0.0);
    faces |= select(0u, 4u, high.z > 0.0) | select(0u, 8u, low.z > 0.0);
    faces |= select(0u, 16u, high.x > 0.0) | select(0u, 32u, low.x > 0.0);
    if (((page >> 18u) & faces) == 0u) {
        return -1;
    }
    return i32(layer * ${BUCKETS}u + min(${BUCKETS - 1}u, u32(length(middle - frame.eye.xyz) / 16.0)));
}

@compute @workgroup_size(64) fn count(@builtin(global_invocation_id) id: vec3<u32>) {
    if (id.x < frame.pages) {
        let at = bucket(pages[id.x]);
        if (at >= 0) {
            atomicAdd(&counts[at], 1u);
        }
    }
}

@compute @workgroup_size(1) fn sum() {
    for (var layer = 0u; layer < 3u; layer++) {
        var total = 0u;
        for (var i = 0u; i < ${BUCKETS}u; i++) {
            let at = layer * ${BUCKETS}u + i;
            let here = atomicLoad(&counts[at]);
            atomicStore(&counts[at], total);
            total += here;
        }
        draws[layer * 5u] = ${PAGE_QUADS * 6}u;
        draws[layer * 5u + 1u] = total;
        draws[layer * 5u + 2u] = 0u;
        draws[layer * 5u + 3u] = 0u;
        draws[layer * 5u + 4u] = 0u;
    }
}

@compute @workgroup_size(64) fn place(@builtin(global_invocation_id) id: vec3<u32>) {
    if (id.x < frame.pages) {
        let at = bucket(pages[id.x]);
        if (at >= 0) {
            let spot = atomicAdd(&counts[at], 1u);
            list[(u32(at) / ${BUCKETS}u) * frame.span + spot] = id.x;
        }
    }
}
`;

const PULL_GLOBALS = TERRAIN_FRAME_CODE + `
@group(2) @binding(0) var<uniform> g_frame: Frame;
@group(2) @binding(1) var<storage, read> g_pages: array<u32>;
@group(2) @binding(2) var<storage, read> g_sections: array<vec4<i32>>;
@group(2) @binding(3) var<storage, read> g_corners: array<vec4<u32>>;
@group(2) @binding(4) var<storage, read> g_list: array<u32>;
`;

const PULL_CODE = `
let g_page = g_list[instance];
let g_corner = g_corners[g_page * ${PAGE_QUADS * 4}u + vertex];
let g_section = g_sections[g_pages[g_page] & 0x3ffffu];
var g_place = vec3<f32>(g_section.xyz - g_frame.block.xyz) - g_frame.part.xyz;
if (g_frame.slide != 0u && dot(g_place.xz, g_place.xz) >= 1024.0) {
    let left = 1.0 - clamp(f32(g_frame.time - (g_section.w >> 1u)) / 500.0, 0.0, 1.0);
    g_place.y -= 16.0 * left * left * left;
}
x_a_position3f = g_place + vec3<f32>(f32(g_corner.x & 0xffffu), f32(g_corner.x >> 16u), f32(g_corner.y & 0xffffu)) / 2048.0 - 8.0;
x_a_lightmap2f = vec2<f32>(f32((g_corner.y >> 16u) & 0xffu), f32(g_corner.y >> 24u));
x_a_texture2f = vec2<f32>(f32(g_corner.z & 0xffffu), f32(g_corner.z >> 16u)) / 65536.0;
x_a_color4f = unpack4x8unorm(g_corner.w);
`;

class Terrain {
    constructor(context) {
        this.context = context;
        this.device = context.device;
        this.limit = Math.floor(Math.min(this.device.limits.maxStorageBufferBindingSize, this.device.limits.maxBufferSize) / PAGE_BYTES);
        this.work = new Uint32Array(PAGE_WORDS * 64);
        this.modules = new Map();
        this.pipelines = new Map();
        this.frame = new Uint8Array(160);
        this.frameInts = new Uint32Array(this.frame.buffer);
        this.frameBuffer = this.buffer(160, GPUBufferUsage.UNIFORM);
        this.counts = this.buffer(BUCKETS * 12, GPUBufferUsage.STORAGE);
        this.draws = this.buffer(60, GPUBufferUsage.STORAGE | GPUBufferUsage.INDIRECT);
        const corners = new Uint16Array(PAGE_QUADS * 6);
        for (let i = 0; i < PAGE_QUADS; i++) {
            corners.set([i * 4, i * 4 + 1, i * 4 + 2, i * 4, i * 4 + 2, i * 4 + 3], i * 6);
        }
        this.index = this.buffer(corners.byteLength, GPUBufferUsage.INDEX);
        this.device.queue.writeBuffer(this.index, 0, corners);

        const storage = (binding, type, visibility) => ({ binding: binding, visibility: visibility, buffer: { type: type } });
        this.cullLayout = this.device.createBindGroupLayout({
            entries: [storage(0, "uniform", 4), storage(1, "read-only-storage", 4), storage(2, "read-only-storage", 4),
                storage(3, "storage", 4), storage(4, "storage", 4), storage(5, "storage", 4)]
        });
        this.pullLayout = this.device.createBindGroupLayout({
            entries: [storage(0, "uniform", 1), storage(1, "read-only-storage", 1), storage(2, "read-only-storage", 1),
                storage(3, "read-only-storage", 1), storage(4, "read-only-storage", 1)]
        });
        const module = this.device.createShaderModule({ code: CULL_CODE });
        const layout = this.device.createPipelineLayout({ bindGroupLayouts: [this.cullLayout] });
        const compute = (name) => this.device.createComputePipeline({ layout: layout, compute: { module: module, entryPoint: name } });
        this.count = compute("count");
        this.sum = compute("sum");
        this.place = compute("place");
        this.reset(1);
    }

    buffer(size, usage) {
        return this.device.createBuffer({ size: size, usage: usage | GPUBufferUsage.COPY_DST | GPUBufferUsage.COPY_SRC });
    }

    reset(sections) {
        this.free = [];
        this.owned = new Map();
        this.top = 0;
        this.used = -1;
        this.sectionCount = Math.max(1, sections);
        this.sections = new Int32Array(this.sectionCount * 4);
        this.context.memory.rubbish.push(...[this.corners, this.pages, this.list, this.sectionBuffer, this.lastList].filter((each) => each));
        this.sectionBuffer = this.buffer(this.sections.byteLength, GPUBufferUsage.STORAGE);
        this.capacity = 0;
        this.corners = null;
        this.pages = null;
        this.table = new Uint32Array(0);
        this.resize(Math.min(this.limit, FIRST_PAGES));
        this.full = false;
        this.culled = false;
        this.sorted = false;
        this.translucent = 0;
    }

    resize(capacity) {
        const corners = this.buffer(capacity * PAGE_BYTES, GPUBufferUsage.STORAGE);
        const pages = this.buffer(capacity * 4, GPUBufferUsage.STORAGE);
        if (this.corners) {
            this.context.flush();
            const encoder = this.device.createCommandEncoder();
            encoder.copyBufferToBuffer(this.corners, 0, corners, 0, this.top * PAGE_BYTES);
            encoder.copyBufferToBuffer(this.pages, 0, pages, 0, this.capacity * 4);
            this.device.queue.submit([encoder.finish()]);
            this.corners.destroy();
            this.pages.destroy();
            this.list.destroy();
            this.lastList.destroy();
        }
        this.corners = corners;
        this.pages = pages;
        const table = new Uint32Array(capacity);
        table.set(this.table);
        this.table = table;
        this.capacity = capacity;
        this.span = Math.ceil(capacity / 64) * 64;
        this.list = this.buffer(this.span * 12, GPUBufferUsage.STORAGE);
        this.lastList = this.buffer(this.span * 4, GPUBufferUsage.STORAGE);
        const bind = (layout, buffers) => this.device.createBindGroup({ layout: layout, entries: buffers.map((each, i) => ({ binding: i, resource: each })) });
        this.cullGroup = bind(this.cullLayout, [{ buffer: this.frameBuffer }, { buffer: this.pages }, { buffer: this.sectionBuffer },
            { buffer: this.counts }, { buffer: this.list }, { buffer: this.draws }]);
        this.groups = [0, 1, 2, 3].map((layer) => bind(this.pullLayout, [{ buffer: this.frameBuffer }, { buffer: this.pages }, { buffer: this.sectionBuffer },
            { buffer: this.corners }, layer === TRANSLUCENT ? { buffer: this.lastList } : { buffer: this.list, offset: this.span * 4 * layer, size: this.span * 4 }]));
        this.sorted = false;
        this.culled = false;
    }

    take(amount) {
        const missing = amount - this.free.length - (this.capacity - this.top);
        if (missing > 0) {
            const wanted = Math.min(this.limit, Math.max(this.capacity * 2, this.capacity + missing));
            if (wanted < this.capacity + missing) {
                if (!this.full) {
                    this.full = true;
                    console.error("[webgpu] out of room for chunks, lower the render distance");
                }
                return null;
            }
            this.resize(wanted);
        }
        const list = new Uint32Array(amount);
        for (let i = 0; i < amount; i++) {
            list[i] = this.free.length ? this.free.pop() : this.top++;
        }
        return list.sort();
    }

    busy() {
        if (this.used === this.context.serial) {
            this.context.flush();
        }
    }

    clear(key) {
        const list = this.owned.get(key);
        if (!list) {
            return;
        }
        this.busy();
        this.owned.delete(key);
        for (let i = list.length - 1; i >= 0; i--) {
            this.table[list[i]] = 0;
            this.free.push(list[i]);
        }
        this.mark(list);
        if ((key & 7) === TRANSLUCENT) {
            this.sorted = false;
        }
        this.culled = false;
    }

    mark(list) {
        this.runs(list, (first, from, size) => this.device.queue.writeBuffer(this.pages, first * 4, this.table, first, size));
    }

    runs(list, run) {
        for (let from = 0; from < list.length;) {
            let to = from + 1;
            while (to < list.length && list[to] === list[to - 1] + 1) {
                to++;
            }
            run(list[from], from, to - from);
            from = to;
        }
    }

    upload(key, data) {
        const layer = key & 7;
        if (layer > TRANSLUCENT) {
            return;
        }
        this.clear(key);
        const quads = Math.floor(data.byteLength / 112);
        if (!quads) {
            return;
        }
        const list = this.take(Math.ceil(quads / PAGE_QUADS));
        if (!list) {
            return;
        }
        this.busy();
        const size = list.length * PAGE_WORDS;
        if (this.work.length < size) {
            this.work = new Uint32Array(size * 2);
        }
        const work = this.work;
        const from = data.byteOffset & 3 ? data.slice() : data;
        const floats = new Float32Array(from.buffer, from.byteOffset, quads * 28);
        const ints = new Uint32Array(from.buffer, from.byteOffset, quads * 28);
        const faces = new Uint8Array(quads);
        const starts = new Uint32Array(8);
        for (let q = 0; q < quads; q++) {
            faces[q] = layer === TRANSLUCENT ? 6 : this.face(floats, q * 28);
            starts[faces[q] + 1]++;
        }
        for (let i = 1; i < 8; i++) {
            starts[i] += starts[i - 1];
        }
        const masks = new Uint8Array(list.length);
        for (let q = 0; q < quads; q++) {
            const spot = starts[faces[q]]++;
            masks[Math.floor(spot / PAGE_QUADS)] |= 1 << faces[q];
            for (let i = 0; i < 4; i++) {
                const at = q * 28 + i * 7;
                const to = spot * 16 + i * 4;
                const light = ints[at + 6];
                work[to] = fixed(floats[at]) | fixed(floats[at + 1]) << 16;
                work[to + 1] = fixed(floats[at + 2]) | Math.min(255, light & 0xffff) << 16 | Math.min(255, light >>> 16) << 24;
                work[to + 2] = atlas(floats[at + 4]) | atlas(floats[at + 5]) << 16;
                work[to + 3] = ints[at + 3];
            }
        }
        work.fill(0, quads * 16, size);
        const section = key >>> 3;
        list.forEach((page, i) => {
            this.table[page] = (section | masks[i] << 18 | layer << 25 | 1 << 31) >>> 0;
        });
        this.runs(list, (first, at, amount) => this.device.queue.writeBuffer(this.corners, first * PAGE_BYTES, work, at * PAGE_WORDS, amount * PAGE_WORDS));
        this.mark(list);
        this.owned.set(key, list);
    }

    face(floats, at) {
        const ax = floats[at + 14] - floats[at];
        const ay = floats[at + 15] - floats[at + 1];
        const az = floats[at + 16] - floats[at + 2];
        const bx = floats[at + 21] - floats[at + 7];
        const by = floats[at + 22] - floats[at + 8];
        const bz = floats[at + 23] - floats[at + 9];
        const x = ay * bz - az * by;
        const y = az * bx - ax * bz;
        const z = ax * by - ay * bx;
        const most = Math.max(Math.abs(x), Math.abs(y), Math.abs(z)) * 0.0001;
        if (Math.abs(x) <= most && Math.abs(z) <= most) {
            return y < 0 ? 0 : 1;
        }
        if (Math.abs(x) <= most && Math.abs(y) <= most) {
            return z < 0 ? 2 : 3;
        }
        if (Math.abs(y) <= most && Math.abs(z) <= most) {
            return x < 0 ? 4 : 5;
        }
        return 6;
    }

    receive(target, offset, data, from, length) {
        let bytes = new Uint8Array(data.buffer, data.byteOffset, data.byteLength);
        if (length !== undefined) {
            const step = data.BYTES_PER_ELEMENT;
            bytes = bytes.subarray(from * step, (from + length) * step);
        }
        if (target === TERRAIN) {
            this.upload(offset, bytes);
            return;
        }
        this.busy();
        if (target === TERRAIN_SECTIONS) {
            new Uint8Array(this.sections.buffer).set(bytes);
            this.device.queue.writeBuffer(this.sectionBuffer, 0, this.sections);
            this.sorted = false;
        } else if (target === TERRAIN_FRAME) {
            this.frame.set(bytes);
        }
        this.culled = false;
    }

    command(mode, value) {
        if (mode === TERRAIN) {
            this.draw(value);
        } else if (mode === TERRAIN_CLEAR) {
            this.clear(value);
        } else if (mode === TERRAIN_RESET) {
            this.context.flush();
            this.reset(value);
        }
    }

    cull() {
        this.culled = true;
        this.frameInts[36] = this.top;
        this.frameInts[37] = this.span;
        this.device.queue.writeBuffer(this.frameBuffer, 0, this.frame);
        const encoder = this.context.commands();
        encoder.clearBuffer(this.counts);
        const pass = encoder.beginComputePass();
        const groups = Math.ceil(this.top / 64);
        pass.setBindGroup(0, this.cullGroup);
        pass.setPipeline(this.count);
        pass.dispatchWorkgroups(groups);
        pass.setPipeline(this.sum);
        pass.dispatchWorkgroups(1);
        pass.setPipeline(this.place);
        pass.dispatchWorkgroups(groups);
        pass.end();
    }

    sort() {
        const place = new Int32Array(this.frame.buffer, 96, 3);
        const at = place.join();
        if (this.sorted && this.sortedAt === at) {
            return;
        }
        this.sorted = true;
        this.sortedAt = at;
        const found = [];
        for (const [key, list] of this.owned) {
            const s = (key >>> 3) * 4;
            if ((key & 7) === TRANSLUCENT && this.sections[s + 3] & 1) {
                const x = this.sections[s] + 8 - place[0];
                const y = this.sections[s + 1] + 8 - place[1];
                const z = this.sections[s + 2] + 8 - place[2];
                found.push({ far: x * x + y * y + z * z, list: list });
            }
        }
        found.sort((a, b) => b.far - a.far);
        let total = 0;
        for (const each of found) {
            total += each.list.length;
        }
        const order = new Uint32Array(total);
        let next = 0;
        for (const each of found) {
            order.set(each.list, next);
            next += each.list.length;
        }
        this.translucent = total;
        if (total) {
            this.device.queue.writeBuffer(this.lastList, 0, order);
        }
    }

    pipeline(program, target) {
        const context = this.context;
        const key = program.id + ";" + target.key + ";" + context.state.key();
        let found = this.pipelines.get(key);
        if (!found) {
            let module = this.modules.get(program);
            if (!module) {
                module = this.device.createShaderModule({ code: program.linked.vertexCode({}, { globals: PULL_GLOBALS, code: PULL_CODE }) });
                this.modules.set(program, module);
            }
            found = context.pipelines.build(program, module, [], context.state, "triangle-list", "uint16", target,
                this.device.createPipelineLayout({ bindGroupLayouts: [context.pipelines.uniformLayout, context.pipelines.textureLayout(program.linked.samplers.length), this.pullLayout] }));
            this.pipelines.set(key, found);
        }
        return found;
    }

    draw(layer) {
        const context = this.context;
        const program = context.program;
        if (!this.top || !program || !program.linked || !context.drawTarget) {
            return;
        }
        if (!this.culled) {
            this.busy();
            this.cull();
        }
        if (layer === TRANSLUCENT) {
            this.sort();
            if (!this.translucent) {
                return;
            }
        }
        const target = context.target();
        const pass = context.begin();
        const pipeline = this.pipeline(program, target);
        context.lastPipeline = pipeline;
        pass.setPipeline(pipeline);
        context.applyView(target);
        context.sendUniforms(program, pass);
        context.sendTextures(program, pass);
        pass.setBindGroup(2, this.groups[layer]);
        pass.setIndexBuffer(this.index, "uint16");
        context.lastIndex = null;
        if (layer === TRANSLUCENT) {
            pass.drawIndexed(PAGE_QUADS * 6, this.translucent);
        } else {
            pass.drawIndexedIndirect(this.draws, layer * 20);
        }
        this.used = context.serial;
        context.stats.draws++;
    }
}

function fixed(value) {
    return Math.max(0, Math.min(65535, Math.round((value + 8) * 2048)));
}

function atlas(value) {
    return Math.max(0, Math.min(65535, Math.round(value * 65536)));
}
