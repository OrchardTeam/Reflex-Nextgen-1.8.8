/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module;

import reflex.client.feature.module.impl.blur.VignetteModule;
import reflex.client.feature.module.impl.fire.FireHeightModule;
import reflex.client.feature.module.impl.glint.GlintColorizerMod;
import reflex.client.feature.module.impl.mobs.EntityTexturesModule;
import reflex.client.feature.module.impl.mobs.MobModelsModule;
import reflex.client.feature.hud.impl.armor.ArmorModule;
import reflex.client.feature.hud.impl.bossbar.BossBarModule;
import reflex.client.feature.hud.impl.combo.ComboModule;
import reflex.client.feature.hud.impl.coords.CoordsModule;
import reflex.client.feature.hud.impl.cps.CpsModule;
import reflex.client.feature.hud.impl.keystrokes.KeystrokesModule;
import reflex.client.feature.hud.impl.music.MusicModule;
import reflex.client.feature.hud.impl.potion.PotionModule;
import reflex.client.feature.hud.impl.scoreboard.ScoreboardModule;
import reflex.client.feature.hud.impl.toggle.ToggleHudModule;
import reflex.client.feature.module.impl.*;
import reflex.client.feature.module.impl.animations.AnimationsModule;
import reflex.client.feature.module.impl.debug.DebugCacheModule;
import reflex.client.feature.module.impl.immediatelyfast.ImmediatelyFastModule;
import reflex.client.feature.module.impl.modernfix.ModernFixModule;
import reflex.client.feature.module.impl.particlecore.ParticleCoreModule;
import reflex.client.feature.module.impl.servercore.ServerCoreModule;
import reflex.client.feature.module.impl.sodium.SodiumModule;
import reflex.client.feature.module.impl.batching.BatchedChunksModule;
import reflex.client.feature.module.impl.blur.MenuBlurModule;
import reflex.client.feature.module.impl.blur.MotionBlurModule;
import reflex.client.feature.module.impl.chat.AutoGgModule;
import reflex.client.feature.module.impl.chat.ChatExtrasModule;
import reflex.client.feature.module.impl.chat.SmoothChatModule;
import reflex.client.feature.module.impl.culling.EntityCullingModule;
import reflex.client.feature.module.impl.hit.HitColorModule;
import reflex.client.feature.module.impl.hotbar.SmoothHotbarModule;
import reflex.client.feature.module.impl.items.ItemPhysicsModule;
import reflex.client.feature.module.impl.light.FullbrightModule;
import reflex.client.feature.module.impl.litematica.LitematicaModule;
import reflex.client.feature.module.impl.look.FreelookModule;
import reflex.client.feature.module.impl.look.SnaplookModule;
import reflex.client.feature.module.impl.nametags.NametagsModule;
import reflex.client.feature.module.impl.network.ProtocolModule;
import reflex.client.feature.module.impl.network.WispcraftModule;
import reflex.client.feature.module.impl.overlay.BlockOverlayModule;
import reflex.client.feature.module.impl.pacing.FramePacingModule;
import reflex.client.feature.module.impl.particles.ParticlesModule;
import reflex.client.feature.module.impl.scale.RenderScaleModule;
import reflex.client.feature.module.impl.sneak.SmoothSneak;
import reflex.client.feature.module.impl.tab.TabSlideModule;
import reflex.client.feature.module.impl.threads.ThreadedChunksModule;
import reflex.client.feature.module.impl.tnt.TNTTimerModule;
import reflex.client.feature.module.impl.toggle.ToggleSneakModule;
import reflex.client.feature.module.impl.toggle.ToggleSprintModule;
import reflex.client.feature.module.impl.world.TimeModule;
import reflex.client.feature.module.impl.world.WeatherModule;
import reflex.client.feature.module.impl.zoom.SmoothZoomModule;
import velour.base.svg.Svg;

import java.util.ArrayList;
import java.util.List;

/**
 * List of every module in Reflex so the game
 * and client has one place to find them
 */
public class ModuleManager {
    // All the modules
    public final List<Module> modules = new ArrayList<Module>();
    public final MusicModule music = new MusicModule();

    // lets other places load mods
    public void loadMods() {
        register(new FpsModule(), "HUD", "chart-no-axes-column");
        register(new CoordsModule(), "HUD", "map-pin");
        register(new CpsModule(), "HUD", "mouse-pointer-click");
        register(new KeystrokesModule(), "HUD", "keyboard");
        register(music, "HUD", "sixteenth-notes");
        register(new BossBarModule(), "HUD", "skull");
        register(new ArmorModule(), "HUD", "shield");
        register(new ToggleHudModule(), "HUD", "toggle-right");
        register(new PotionModule(), "HUD", "flask-conical");
        register(new ScoreboardModule(), "HUD", "list-ordered");
        register(new ComboModule(), "HUD", "flame");
        register(new ToggleSprintModule(), "Movement", "footprints");
        register(new ToggleSneakModule(), "Movement", "arrow-down-to-line");
        register(new TabSlideModule(), "Smooth", "list");
        register(new SmoothChatModule(), "Smooth", "message-square");
        register(new MotionBlurModule(), "Visual", "wind");
        register(new SmoothSneak(), "Smooth", "chevrons-down");
        register(new MenuBlurModule(), "Visual", "app-window");
        register(new FullbrightModule(), "Visual", "sun");
        register(new HitColorModule(), "Visual", "swords");
        register(new FreelookModule(), "Visual", "rotate-3d");
        register(new SnaplookModule(), "Visual", "camera");
        register(new LitematicaModule(), "Visual", "layers");
        register(new AnimationsModule(), "Visual", "sword");
        register(new BlockOverlayModule(), "Visual", "box");
        register(new ItemPhysicsModule(), "Visual", "package");
        register(new ParticlesModule(), "Visual", "sparkles");
        register(new NametagsModule(), "Visual", "tag");
        register(new MobModelsModule(), "Visual", "box");
        register(new EntityTexturesModule(), "Visual", "boxes");
        register(new TimeModule(), "Visual", "clock");
        register(new WeatherModule(), "Visual", "cloud-rain");
        register(new ChatExtrasModule(), "Visual", "messages-square");
        register(new AutoGgModule(), "Network", "trophy");
        register(new SmoothZoomModule(), "Smooth", "zoom-in");
        register(new SmoothHotbarModule(), "Smooth", "rectangle-ellipsis");
        //Remaking all of these soon in reflex.perf2
        register(new FramePacingModule(), "FPS", "gauge");
        register(new EntityCullingModule(), "FPS", "eye-off");
        register(new ThreadedChunksModule(), "FPS", "cpu");
        register(new BatchedChunksModule(), "FPS", "boxes");
        register(new RenderScaleModule(), "FPS", "scaling");
        register(new SodiumModule(), "FPS", "layers");
        register(new ImmediatelyFastModule(), "FPS", "type");
        register(new ParticleCoreModule(), "FPS", "sparkles");
        register(new DebugCacheModule(), "FPS", "list");
        register(new ModernFixModule(), "FPS", "package");
        register(new ServerCoreModule(), "FPS", "server");
        register(new WispcraftModule(), "Network", "globe");
        register(new ProtocolModule(), "Network", "arrow-left-right");
        // register(new ChunkSlideModule()); This is too buggy i'll fix this later
        register(new GlintColorizerMod(), "Visual", "sparkles");
        register(new FireHeightModule(), "Visual", "flame");
        register(new TNTTimerModule(), "Visual", "dynamite");
        register(new VignetteModule(), "Visual", "circle-dot");
    }//yes I am so fucking lazy im not making a category and manually typing it and im using icons i found off lucide

    public Module find(String name) {
        for (Module module : modules) {
            if (module.name.equals(name)) {
                return module;
            }
        }
        return null;
    }

    // adds a module to the list
    public void register(Module module, String category, String icon) {
        module.category = category;
        module.icon = new Svg(icon, false);
        module.setHome();
        modules.add(module);
    }
}