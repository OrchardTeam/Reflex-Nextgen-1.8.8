/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

//pls work
async function start() {
    if (!navigator.gpu) {
        throw new Error("This browser doesnt have WebGPU");
    }
    const adapter = await navigator.gpu.requestAdapter({ powerPreference: "high-performance" });
    if (!adapter) {
        throw new Error("No graphics card that works with WebGPU");
    }
    const device = await adapter.requestDevice({
        requiredLimits: { maxBufferSize: adapter.limits.maxBufferSize, maxStorageBufferBindingSize: adapter.limits.maxStorageBufferBindingSize, maxTextureDimension2D: adapter.limits.maxTextureDimension2D }
    });
    let shown = 0;
    device.addEventListener("uncapturederror", (event) => {
        if (shown++ < 30) {
            console.error("[webgpu] " + event.error.message);
        }
    });

    const name = adapter.info.description || [adapter.info.vendor, adapter.info.architecture].join(" ").trim() || "unknown";
    const contexts = new WeakMap();
    const normal = HTMLCanvasElement.prototype.getContext;
    HTMLCanvasElement.prototype.getContext = function(type, options) {
        if (type !== "webgl2") {
            return normal.call(this, type, options);
        }
        let context = contexts.get(this);
        if (!context) {
            context = new Context(device, this, name);
            contexts.set(this, context);
            window.reflexWebgpuContext = context;
            device.lost.then((info) => {
                context.lost = true;
                console.error("[webgpu] lost the graphics card: " + info.message);
                this.dispatchEvent(new Event("webglcontextlost"));
            });
        }
        return context;
    };
    console.log("[webgpu] on, " + name);
}

if (new URLSearchParams(location.search).get("webgpu") === "true") {
    window.reflexWebgpu = start().catch((error) => {
        console.error("[webgpu] using webgl instead: " + error.message);
        //welp
        alert("WebGPU didnt work, using WebGL instead.\n\n" + error.message);
    });
}
