/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

const FORMATS = {
    0x1908: "rgba8unorm", 0x8058: "rgba8unorm", 0x1907: "rgba8unorm", 0x8051: "rgba8unorm", 0x1909: "rgba8unorm",
    0x190A: "rgba8unorm", 0x1906: "rgba8unorm", 0x8056: "rgba8unorm", 0x8057: "rgba8unorm", 0x8D62: "rgba8unorm",
    0x1903: "r8unorm", 0x8229: "r8unorm", 0x8227: "rg8unorm", 0x822B: "rg8unorm",
    0x881A: "rgba16float", 0x822D: "r16float", 0x822F: "rg16float", 0x822E: "r32float", 0x8230: "rg32float", 0x8814: "rgba32float",
    0x8C3A: "rg11b10ufloat",
    0x1902: "depth32float", 0x81A5: "depth32float", 0x81A6: "depth32float", 0x8CAC: "depth32float",
    0x84F9: "depth32float", 0x88F0: "depth32float", 0x8CAD: "depth32float"
};
const SIZES = {
    "rgba8unorm": 4, "r8unorm": 1, "rg8unorm": 2, "rgba16float": 8, "r16float": 2, "rg16float": 4,
    "r32float": 4, "rg32float": 8, "rgba32float": 16, "rg11b10ufloat": 4, "depth32float": 4
};

class Texture {
    constructor(id) {
        this.id = id;
        this.gpu = null;
        this.width = 0;
        this.height = 0;
        this.levels = 0;
        this.space = 0;
        this.version = 0;
        this.used = -1;
        this.views = [];
        this.sampleView = null;
        this.minFilter = 0x2702;
        this.magFilter = 0x2601;
        this.wrapS = 0x2901;
        this.wrapT = 0x2901;
        this.maxLevel = 1000;
        this.maxLod = 1000;
        this.minLod = -1000;
        this.anisotropy = 1;
        this.sampler = null;
    }

    isDepth() {
        return this.format === "depth32float";
    }

    levelView(level) {
        return this.views[level] || (this.views[level] = this.gpu.createView({ baseMipLevel: level, mipLevelCount: 1 }));
    }

    viewForSampling() {
        return this.sampleView || (this.sampleView = this.gpu.createView({ mipLevelCount: Math.max(1, Math.min(this.levels, this.maxLevel + 1)) }));
    }

    changed() {
        this.sampleView = null;
        this.version++;
    }
}

//i luv arlen
function toPixels(format, type, width, height, data, align) {
    const bytes = new Uint8Array(data.buffer, data.byteOffset, data.byteLength);
    const count = width * height;
    if (type === 0x1401 && (format === 0x1908 || format === 0x1903 || format === 0x8227)) {
        return bytes;
    }
    const out = new Uint8Array(count * 4);
    if (type === 0x8363 || type === 0x8033 || type === 0x8034) {
        const shorts = new Uint16Array(data.buffer, data.byteOffset, count);
        for (let i = 0; i < count; i++) {
            const n = shorts[i];
            if (type === 0x8033) {
                out[i * 4] = (n >> 12) * 17;
                out[i * 4 + 1] = (n >> 8 & 15) * 17;
                out[i * 4 + 2] = (n >> 4 & 15) * 17;
                out[i * 4 + 3] = (n & 15) * 17;
            } else if (type === 0x8034) {
                out[i * 4] = (n >> 11) * 255 / 31;
                out[i * 4 + 1] = (n >> 6 & 31) * 255 / 31;
                out[i * 4 + 2] = (n >> 1 & 31) * 255 / 31;
                out[i * 4 + 3] = (n & 1) * 255;
            } else {
                out[i * 4] = (n >> 11) * 255 / 31;
                out[i * 4 + 1] = (n >> 5 & 63) * 255 / 63;
                out[i * 4 + 2] = (n & 31) * 255 / 31;
                out[i * 4 + 3] = 255;
            }
        }
        return out;
    }
    const size = { 0x1907: 3, 0x1909: 1, 0x190A: 2, 0x1906: 1 }[format];
    if (type !== 0x1401 || !size) {
        return bytes;
    }
    const row = Math.ceil(width * size / align) * align;
    for (let y = 0; y < height; y++) {
        for (let x = 0; x < width; x++) {
            const from = y * row + x * size;
            const to = (y * width + x) * 4;
            if (size === 3) {
                out[to] = bytes[from];
                out[to + 1] = bytes[from + 1];
                out[to + 2] = bytes[from + 2];
                out[to + 3] = 255;
            } else if (format === 0x1906) {
                out[to + 3] = bytes[from];
            } else {
                out[to] = out[to + 1] = out[to + 2] = bytes[from];
                out[to + 3] = size === 2 ? bytes[from + 1] : 255;
            }
        }
    }
    return out;
}

class Textures {
    constructor(device, gpu) {
        this.device = device;
        this.gpu = gpu;
        this.samplers = new Map();
        this.nextId = 1;
        this.empty = this.create();
        this.allocate(this.empty, 1, 1, 1, "rgba8unorm");
        this.empty.levels = 1;
    }

    create() {
        return new Texture(this.nextId++);
    }

    allocate(texture, width, height, levels, format) {
        const old = texture.gpu;
        if (old) {
            this.gpu.memory.rubbish.push(old);
        }
        texture.format = format;
        texture.width = width;
        texture.height = height;
        texture.space = levels;
        texture.gpu = this.device.createTexture({
            size: [Math.max(1, width), Math.max(1, height)],
            mipLevelCount: levels,
            format: format,
            usage: GPUTextureUsage.TEXTURE_BINDING | GPUTextureUsage.COPY_SRC | GPUTextureUsage.COPY_DST | GPUTextureUsage.RENDER_ATTACHMENT
        });
        texture.views = [];
        texture.changed();
    }

    image(texture, level, internal, width, height, format, type, data, align) {
        const wanted = FORMATS[internal] || "rgba8unorm";
        if (level === 0) {
            if (!texture.gpu || texture.width !== width || texture.height !== height || texture.format !== wanted) {
                this.allocate(texture, width, height, 1, wanted);
                texture.levels = 1;
                texture.changed();
            }
        } else {
            if (!texture.gpu) {
                return;
            }
            if (level >= texture.space) {
                this.grow(texture);
            }
            if (level >= texture.space) {
                return;
            }
            if (level + 1 > texture.levels) {
                texture.levels = level + 1;
                texture.changed();
            }
        }
        if (data) {
            this.write(texture, level, 0, 0, width, height, format, type, data, align);
        }
    }

    //stil lgrowing like my meat :eyes:
    grow(texture) {
        const old = texture.gpu;
        const count = texture.space;
        const levels = texture.levels;
        texture.gpu = null;
        this.allocate(texture, texture.width, texture.height, 1 + Math.floor(Math.log2(Math.max(texture.width, texture.height))), texture.format);
        texture.levels = levels;
        const encoder = this.gpu.commands();
        for (let i = 0; i < count; i++) {
            encoder.copyTextureToTexture({ texture: old, mipLevel: i }, { texture: texture.gpu, mipLevel: i },
                [Math.max(1, texture.width >> i), Math.max(1, texture.height >> i)]);
        }
        texture.used = this.gpu.serial;
        this.gpu.memory.rubbish.push(old);
    }

    write(texture, level, x, y, width, height, format, type, data, align) {
        if (!texture.gpu || texture.isDepth() || !width || !height || level >= texture.space) {
            return;
        }
        if (texture.used === this.gpu.serial) {
            this.gpu.flush();
        }
        const pixels = toPixels(format, type, width, height, data, align);
        const size = SIZES[texture.format];
        let row = width * size;
        if (size < 4 && pixels.byteLength >= Math.ceil(row / align) * align * height) {
            row = Math.ceil(row / align) * align;
        }
        this.device.queue.writeTexture({ texture: texture.gpu, mipLevel: level, origin: [x, y] }, pixels,
            { bytesPerRow: row, rowsPerImage: height }, [width, height]);
    }

    sampler(texture) {
        if (texture.sampler) {
            return texture.sampler;
        }
        const min = texture.minFilter;
        const mips = min >= 0x2700;
        const wrap = (mode) => mode === 0x812F ? "clamp-to-edge" : mode === 0x8370 ? "mirror-repeat" : "repeat";
        const linear = min === 0x2601 || min === 0x2701 || min === 0x2703;
        const mag = texture.magFilter === 0x2601;
        const between = min === 0x2702 || min === 0x2703;
        const many = linear && mag && between && texture.anisotropy > 1 ? Math.min(16, texture.anisotropy) : 1;
        const key = [linear, mag, between, mips, texture.wrapS, texture.wrapT, texture.minLod, texture.maxLod, many].join();
        let found = this.samplers.get(key);
        if (!found) {
            found = {
                id: this.samplers.size,
                gpu: this.device.createSampler({
                    minFilter: linear ? "linear" : "nearest",
                    magFilter: mag ? "linear" : "nearest",
                    mipmapFilter: between ? "linear" : "nearest",
                    addressModeU: wrap(texture.wrapS),
                    addressModeV: wrap(texture.wrapT),
                    lodMinClamp: mips ? Math.max(0, texture.minLod) : 0,
                    lodMaxClamp: mips ? Math.max(0, texture.maxLod) : 0,
                    maxAnisotropy: many
                })
            };
            this.samplers.set(key, found);
        }
        return texture.sampler = found;
    }
}
