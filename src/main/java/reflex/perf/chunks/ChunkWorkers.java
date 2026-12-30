/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf.chunks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.PlatformChunkWorker;
import net.lax1dude.eaglercraft.v1_8.log4j.LogManager;
import net.lax1dude.eaglercraft.v1_8.log4j.Logger;
import net.lax1dude.eaglercraft.v1_8.minecraft.ChunkUpdateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.ext.deferred.DeferredStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import net.optifine.Config;
import reflex.client.feature.module.impl.threads.ThreadedChunksModule;

public class ChunkWorkers {
    public static final int SENT = 0;
    public static final int BUSY = 1;
    public static final int HERE = 2;

    private static final Logger LOGGER = LogManager.getLogger("ChunkWorkers");
    private static final int EACH = 3;

    private static final Map<Integer, Job> jobs = new HashMap<>();
    private static int last;
    private static int count;
    private static int[] waiting;
    private static boolean[] ready;
    private static int flags;
    private static boolean outdated;
    private static boolean broken;

    private static class Job {
        final RenderChunk chunk;
        final int worker;
        final List<BlockPos> tiles;

        Job(RenderChunk chunk, int worker, List<BlockPos> tiles) {
            this.chunk = chunk;
            this.worker = worker;
            this.tiles = tiles;
        }
    }

    public static int next() {
        return ++last;
    }

    public static void modelsChanged() {
        outdated = true;
    }

    public static boolean running() {
        return count > 0;
    }

    public static void update() {
        int want = ThreadedChunksModule.workers();
        if (want == 0) {
            broken = false;
        }
        if (broken || DeferredStateManager.isDeferredRenderer() || Config.isBetterGrass()
                || Minecraft.getMinecraft().gameSettings.anaglyph) {
            want = 0;
        }
        if (want != count) {
            stop();
            if (want > 0) {
                start(want);
            }
        }
        if (count == 0) {
            return;
        }
        if (PlatformChunkWorker.failed()) {
            quit("worker crashed");
            return;
        }
        int now = flags();
        if (outdated || now != flags) {
            flags = now;
            outdated = false;
            SectionCopy.learn();
            int[] models = ModelCopy.write(flags);
            for (int i = 0; i < count; i++) {
                int[] copy = models.clone();
                copy[1] = flags | i << 8;
                PlatformChunkWorker.send(i, copy);
            }
        }
    }

    private static int flags() {
        GameSettings settings = Minecraft.getMinecraft().gameSettings;
        return (Minecraft.isAmbientOcclusionEnabled() ? ModelCopy.SMOOTH : 0) | (settings.fancyGraphics ? ModelCopy.FANCY : 0)
                | (settings.allowBlockAlternatives ? ModelCopy.MIXED : 0) | settings.connectedTexturesOF << 3
                | (Config.isTreesSmart() ? 32 : 0);
    }

    private static void start(int want) {
        if (!PlatformChunkWorker.start(want)) {
            broken = true;
            return;
        }
        count = want;
        waiting = new int[want];
        ready = new boolean[want];
        outdated = true;
    }

    private static void quit(String why) {
        LOGGER.error("Going back to one thread: {}", why);
        stop();
        broken = true;
    }

    private static void stop() {
        if (count == 0) {
            return;
        }
        count = 0;
        PlatformChunkWorker.stop();
        for (Map.Entry<Integer, Job> job : jobs.entrySet()) {
            if (job.getKey() > job.getValue().chunk.job) {
                job.getValue().chunk.setNeedsUpdate(true);
            }
        }
        jobs.clear();
    }

    public static int send(World world, RenderChunk chunk, Entity eye) {
        int worker = -1;
        boolean any = false;
        for (int i = 0; i < count; i++) {
            any |= ready[i];
            if (ready[i] && waiting[i] < EACH && (worker == -1 || waiting[i] < waiting[worker])) {
                worker = i;
            }
        }
        if (worker == -1) {
            return any ? BUSY : HERE;
        }
        List<BlockPos> tiles = new ArrayList<>();
        int[] job = SectionCopy.take(world, chunk.getPosition(), tiles);
        if (job == null) {
            return HERE;
        }
        int id = next();
        job[1] = id;
        job[5] = Float.floatToRawIntBits((float) eye.posX);
        job[6] = Float.floatToRawIntBits((float) eye.posY + eye.getEyeHeight());
        job[7] = Float.floatToRawIntBits((float) eye.posZ);
        jobs.put(id, new Job(chunk, worker, tiles));
        waiting[worker]++;
        PlatformChunkWorker.send(worker, job);
        return SENT;
    }

    public static boolean receive(ChunkUpdateManager chunks, long timeout) {
        boolean changed = false;
        while (count > 0) {
            int[] mesh = PlatformChunkWorker.receive();
            if (mesh == null) {
                break;
            }
            if (mesh[0] == ChunkMesher.READY) {
                ready[mesh[1]] = true;
                continue;
            }
            Job job = jobs.remove(mesh[0]);
            if (job == null) {
                continue;
            }
            waiting[job.worker]--;
            if (mesh[0] <= job.chunk.job) {
                continue;
            }
            if (mesh.length < ChunkMesher.VERTICES) {
                job.chunk.setNeedsUpdate(true);
                quit("couldnt build a chunk");
                break;
            }
            job.chunk.job = mesh[0];
            chunks.finish(job.chunk, mesh, job.tiles);
            changed = true;
            if (timeout < EagRuntime.nanoTime()) {
                break;
            }
        }
        return changed;
    }
}
