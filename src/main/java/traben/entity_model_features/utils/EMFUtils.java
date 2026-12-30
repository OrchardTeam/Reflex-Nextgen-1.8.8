package traben.entity_model_features.utils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import net.lax1dude.eaglercraft.v1_8.IOUtils;
import net.lax1dude.eaglercraft.v1_8.log4j.LogManager;
import net.lax1dude.eaglercraft.v1_8.log4j.Logger;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

public class EMFUtils {
    private static final Logger LOGGER = LogManager.getLogger("EMF");

    public static void warn(String text) {
        LOGGER.warn(text);
    }

    public static ResourceLocation res(String path) {
        return new ResourceLocation(path);
    }

    public static boolean exists(ResourceLocation place) {
        try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(place).getInputStream()) {
            return in != null;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    public static String read(ResourceLocation place) {
        InputStream in;
        try {
            in = Minecraft.getMinecraft().getResourceManager().getResource(place).getInputStream();
        } catch (IOException | RuntimeException e) {
            return null;
        }
        try {
            return IOUtils.inputStreamToString(in, StandardCharsets.UTF_8);
        } catch (IOException e) {
            warn("Couldn't read " + place);
            return null;
        }
    }
}
