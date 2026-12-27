/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

class Chunk {
    constructor(device, size) {
        this.size = size;
        this.gpu = device.createBuffer({ size: size, usage: GPUBufferUsage.VERTEX | GPUBufferUsage.INDEX | GPUBufferUsage.UNIFORM | GPUBufferUsage.COPY_DST });
        this.shadow = new Uint8Array(size);
        this.low = size;
        this.high = 0;
    }

    put(bytes, offset) {
        this.shadow.set(bytes, offset);
        this.touch(offset, offset + bytes.length);
    }

    touch(from, to) {
        this.low = Math.min(this.low, from);
        this.high = Math.max(this.high, to);
    }

    upload(queue) {
        if (this.high > this.low) {
            const from = this.low & ~3;
            queue.writeBuffer(this.gpu, from, this.shadow, from, Math.min(this.size, this.high + 3 & ~3) - from);
            this.low = this.size;
            this.high = 0;
        }
    }
}

class Memory {
    constructor(device) {
        this.device = device;
        this.free = new Map();
        this.dirty = new Set();
        this.retired = [];
        this.rubbish = [];
        this.uniforms = [];
        this.uniformAt = 0;
        this.uniformUsed = 0;
    }

    take(size) {
        size = Math.max(256, size + 255 & ~255);
        const list = this.free.get(size);
        return list && list.length ? list.pop() : new Chunk(this.device, size);
    }

    //rip
    retire(chunk) {
        this.retired.push(chunk);
    }

    uniform(size) {
        if (!this.uniforms.length) {
            this.uniforms.push(this.take(UNIFORM_PAGE));
        }
        if (this.uniformUsed + size + 2048 > UNIFORM_PAGE) {
            this.uniformAt++;
            this.uniformUsed = 0;
            if (this.uniformAt === this.uniforms.length) {
                this.uniforms.push(this.take(UNIFORM_PAGE));
            }
        }
        const offset = this.uniformUsed;
        this.uniformUsed = offset + size + 255 & ~255;
        this.dirty.add(this.uniforms[this.uniformAt]);
        return offset;
    }

    upload() {
        for (const chunk of this.dirty) {
            chunk.upload(this.device.queue);
        }
        this.dirty.clear();
    }

    submitted() {
        for (const chunk of this.retired) {
            const list = this.free.get(chunk.size);
            if (!list) {
                this.free.set(chunk.size, [chunk]);
            } else if (list.length < 32) {
                list.push(chunk);
            } else {
                chunk.gpu.destroy();
            }
        }
        this.retired.length = 0;
        for (const each of this.rubbish) {
            each.destroy();
        }
        this.rubbish.length = 0;
        this.uniformAt = 0;
        this.uniformUsed = 0;
    }
}

const UNIFORM_PAGE = 1 << 20;
