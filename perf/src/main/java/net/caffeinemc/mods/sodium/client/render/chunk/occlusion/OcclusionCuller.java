package net.caffeinemc.mods.sodium.client.render.chunk.occlusion;

import net.caffeinemc.mods.sodium.client.util.collections.DoubleBufferedQueue;
import net.caffeinemc.mods.sodium.client.util.collections.ReadQueue;
import net.caffeinemc.mods.sodium.client.util.collections.WriteQueue;
import net.minecraft.client.renderer.ViewFrustum;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.util.MathHelper;

public class OcclusionCuller {
    private final DoubleBufferedQueue<RenderChunk> queue = new DoubleBufferedQueue<>();

    private ViewFrustum sections;
    private ICamera camera;
    private double cameraX, cameraY, cameraZ;
    private int originX, originY, originZ;
    private int frame;

    public void findVisible(Visitor visitor,
                            ViewFrustum sections,
                            ICamera camera,
                            double cameraX, double cameraY, double cameraZ,
                            float searchDistance,
                            int renderDistance,
                            boolean useOcclusionCulling)
    {
        this.sections = sections;
        this.camera = camera;
        this.cameraX = cameraX;
        this.cameraY = cameraY;
        this.cameraZ = cameraZ;
        this.originX = MathHelper.floor_double(cameraX) >> 4;
        this.originY = MathHelper.floor_double(cameraY) >> 4;
        this.originZ = MathHelper.floor_double(cameraZ) >> 4;
        this.frame++;

        final DoubleBufferedQueue<RenderChunk> queues = this.queue;
        queues.reset();

        this.init(visitor, queues.write(), renderDistance, useOcclusionCulling);

        while (queues.flip()) {
            this.processQueue(visitor, searchDistance, useOcclusionCulling, queues.read(), queues.write());
        }
    }

    private void processQueue(Visitor visitor,
                              float searchDistance,
                              boolean useOcclusionCulling,
                              ReadQueue<RenderChunk> readQueue,
                              WriteQueue<RenderChunk> writeQueue)
    {
        RenderChunk section;

        while ((section = readQueue.dequeue()) != null) {
            if (!this.isSectionVisible(section, searchDistance)) {
                continue;
            }

            visitor.visit(section);

            int connections;

            if (useOcclusionCulling) {
                connections = VisibilityEncoding.getConnections(section.getCompiledChunk().visibilityData, section.incomingDirections);
            } else {
                connections = GraphDirectionSet.ALL;
            }

            connections &= this.getOutwardDirections(section);

            this.visitNeighbors(writeQueue, section, connections);
        }
    }

    private boolean isSectionVisible(RenderChunk section, float maxDistance) {
        return this.isWithinRenderDistance(section, maxDistance) && this.isWithinFrustum(section);
    }

    private void visitNeighbors(final WriteQueue<RenderChunk> queue, RenderChunk section, int outgoing) {
        if (outgoing == GraphDirectionSet.NONE) {
            return;
        }

        queue.ensureCapacity(6);

        int x = section.getPosition().getX() >> 4;
        int y = section.getPosition().getY() >> 4;
        int z = section.getPosition().getZ() >> 4;

        if (GraphDirectionSet.contains(outgoing, GraphDirection.DOWN)) {
            this.visitNode(queue, this.getRenderSection(x, y - 1, z), GraphDirectionSet.of(GraphDirection.UP));
        }

        if (GraphDirectionSet.contains(outgoing, GraphDirection.UP)) {
            this.visitNode(queue, this.getRenderSection(x, y + 1, z), GraphDirectionSet.of(GraphDirection.DOWN));
        }

        if (GraphDirectionSet.contains(outgoing, GraphDirection.NORTH)) {
            this.visitNode(queue, this.getRenderSection(x, y, z - 1), GraphDirectionSet.of(GraphDirection.SOUTH));
        }

        if (GraphDirectionSet.contains(outgoing, GraphDirection.SOUTH)) {
            this.visitNode(queue, this.getRenderSection(x, y, z + 1), GraphDirectionSet.of(GraphDirection.NORTH));
        }

        if (GraphDirectionSet.contains(outgoing, GraphDirection.WEST)) {
            this.visitNode(queue, this.getRenderSection(x - 1, y, z), GraphDirectionSet.of(GraphDirection.EAST));
        }

        if (GraphDirectionSet.contains(outgoing, GraphDirection.EAST)) {
            this.visitNode(queue, this.getRenderSection(x + 1, y, z), GraphDirectionSet.of(GraphDirection.WEST));
        }
    }

    private void visitNode(final WriteQueue<RenderChunk> queue, RenderChunk render, int incoming) {
        if (render == null) {
            return;
        }

        if (render.lastVisibleFrame != this.frame) {
            render.lastVisibleFrame = this.frame;
            render.incomingDirections = GraphDirectionSet.NONE;

            queue.enqueue(render);
        }

        render.incomingDirections |= incoming;
    }

    private int getOutwardDirections(RenderChunk section) {
        int x = section.getPosition().getX() >> 4;
        int y = section.getPosition().getY() >> 4;
        int z = section.getPosition().getZ() >> 4;
        int planes = 0;

        planes |= x <= this.originX ? 1 << GraphDirection.WEST  : 0;
        planes |= x >= this.originX ? 1 << GraphDirection.EAST  : 0;

        planes |= y <= this.originY ? 1 << GraphDirection.DOWN  : 0;
        planes |= y >= this.originY ? 1 << GraphDirection.UP    : 0;

        planes |= z <= this.originZ ? 1 << GraphDirection.NORTH : 0;
        planes |= z >= this.originZ ? 1 << GraphDirection.SOUTH : 0;

        return planes;
    }

    private boolean isWithinRenderDistance(RenderChunk section, float maxDistance) {
        double ox = section.getPosition().getX() - this.cameraX;
        double oy = section.getPosition().getY() - this.cameraY;
        double oz = section.getPosition().getZ() - this.cameraZ;

        double dx = nearestToZero(ox, ox + 16);
        double dy = nearestToZero(oy, oy + 16);
        double dz = nearestToZero(oz, oz + 16);

        return (((dx * dx) + (dz * dz)) < (maxDistance * maxDistance)) && (Math.abs(dy) < maxDistance);
    }

    private static double nearestToZero(double min, double max) {
        double clamped = 0;
        if (min > 0) { clamped = min; }
        if (max < 0) { clamped = max; }
        return clamped;
    }

    private boolean isWithinFrustum(RenderChunk section) {
        return this.camera.isBoundingBoxInFrustum(section.boundingBox);
    }

    private void init(Visitor visitor, WriteQueue<RenderChunk> queue, int renderDistance, boolean useOcclusionCulling) {
        if (this.originY < 0) {
            this.initOutsideWorldHeight(queue, renderDistance, 0, GraphDirection.DOWN);
        } else if (this.originY >= 16) {
            this.initOutsideWorldHeight(queue, renderDistance, 15, GraphDirection.UP);
        } else {
            this.initWithinWorld(visitor, queue, useOcclusionCulling);
        }
    }

    private void initWithinWorld(Visitor visitor, WriteQueue<RenderChunk> queue, boolean useOcclusionCulling) {
        RenderChunk section = this.getRenderSection(this.originX, this.originY, this.originZ);

        if (section == null) {
            return;
        }

        section.lastVisibleFrame = this.frame;
        section.incomingDirections = GraphDirectionSet.NONE;

        visitor.visit(section);

        int outgoing;

        if (useOcclusionCulling) {
            outgoing = VisibilityEncoding.getConnections(section.getCompiledChunk().visibilityData);
        } else {
            outgoing = GraphDirectionSet.ALL;
        }

        this.visitNeighbors(queue, section, outgoing);
    }

    private void initOutsideWorldHeight(WriteQueue<RenderChunk> queue, int radius, int height, int direction) {
        this.tryVisitNode(queue, this.originX, height, this.originZ, direction);

        for (int layer = 1; layer <= radius; layer++) {
            for (int z = -layer; z < layer; z++) {
                int x = Math.abs(z) - layer;
                this.tryVisitNode(queue, this.originX + x, height, this.originZ + z, direction);
            }

            for (int z = layer; z > -layer; z--) {
                int x = layer - Math.abs(z);
                this.tryVisitNode(queue, this.originX + x, height, this.originZ + z, direction);
            }
        }

        for (int layer = radius + 1; layer <= 2 * radius; layer++) {
            int l = layer - radius;

            for (int z = -radius; z <= -l; z++) {
                int x = -z - layer;
                this.tryVisitNode(queue, this.originX + x, height, this.originZ + z, direction);
            }

            for (int z = l; z <= radius; z++) {
                int x = z - layer;
                this.tryVisitNode(queue, this.originX + x, height, this.originZ + z, direction);
            }

            for (int z = radius; z >= l; z--) {
                int x = layer - z;
                this.tryVisitNode(queue, this.originX + x, height, this.originZ + z, direction);
            }

            for (int z = -l; z >= -radius; z--) {
                int x = layer + z;
                this.tryVisitNode(queue, this.originX + x, height, this.originZ + z, direction);
            }
        }
    }

    private void tryVisitNode(WriteQueue<RenderChunk> queue, int x, int y, int z, int direction) {
        RenderChunk section = this.getRenderSection(x, y, z);

        if (section == null || !this.isWithinFrustum(section)) {
            return;
        }

        queue.ensureCapacity(1);
        this.visitNode(queue, section, GraphDirectionSet.of(direction));
    }

    private RenderChunk getRenderSection(int x, int y, int z) {
        return this.sections.getRenderSection(x, y, z);
    }

    public interface Visitor {
        void visit(RenderChunk section);
    }
}
