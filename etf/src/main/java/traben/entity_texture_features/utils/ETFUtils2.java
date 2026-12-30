package traben.entity_texture_features.utils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import net.lax1dude.eaglercraft.v1_8.log4j.LogManager;
import net.lax1dude.eaglercraft.v1_8.log4j.Logger;
import net.lax1dude.eaglercraft.v1_8.opengl.ImageData;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.util.ResourceLocation;

public class ETFUtils2 {

    private static final Logger LOGGER = LogManager.getLogger("ETF");

    public static void logMessage(String message) {
        LOGGER.info(message);
    }

    public static void logWarn(String warning) {
        LOGGER.warn(warning);
    }

    public static void logError(String error) {
        LOGGER.error(error);
    }

    public static ResourceLocation res(String path) {
        return new ResourceLocation(path);
    }

    public static ResourceLocation res(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }

    public static int optifineHashing(int x) {
        x ^= 0x3D ^ x >> 16;
        x += x << 3;
        x ^= x >> 4;
        x *= 668265261;
        x ^= x >> 15;
        return x;
    }

    public static boolean resourceExists(ResourceLocation location) {
        try {
            IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(location);
            return resource != null;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    public static Properties readPropertiesElseNull(ResourceLocation propertiesLocation) {
        if (propertiesLocation == null || !resourceExists(propertiesLocation)) {
            return null;
        }
        try {
            IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(propertiesLocation);
            try (InputStream in = resource.getInputStream()) {
                if (in == null) {
                    return null;
                }
                Properties props = new Properties();
                props.load(in);
                return props;
            }
        } catch (IOException | RuntimeException e) {
            logWarn("failed to read properties file " + propertiesLocation + " " + e);
            return null;
        }
    }

    public static String getTopPackNameElseNull(ResourceLocation location) {
        if (location == null) {
            return null;
        }
        try {
            List<IResource> all = Minecraft.getMinecraft().getResourceManager().getAllResources(location);
            if (all == null || all.isEmpty()) {
                return null;
            }

            IResource top = all.get(all.size() - 1);
            return top instanceof net.minecraft.client.resources.SimpleResource
                    ? ((net.minecraft.client.resources.SimpleResource) top).getPackName()
                    : "unknown";
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static List<String> packOrder = null;

    public static List<String> getPackOrder() {
        if (packOrder != null) {
            return packOrder;
        }
        List<String> order = new ArrayList<>();
        try {

            String vanilla = getTopPackNameElseNull(res("minecraft", "textures/blocks/destroy_stage_0.png"));
            if (vanilla != null) {
                order.add(vanilla);
            }
            ResourcePackRepository repository = Minecraft.getMinecraft().getResourcePackRepository();
            if (repository != null) {
                for (ResourcePackRepository.Entry entry : repository.getRepositoryEntries()) {
                    order.add(entry.getResourcePackName());
                }
                if (repository.getResourcePackInstance() != null) {
                    order.add(repository.getResourcePackInstance().getPackName());
                }
            }
        } catch (RuntimeException e) {
            logWarn("could not enumerate resource pack order: " + e);
        }
        packOrder = order;
        return order;
    }

    public static void clearPackOrderCache() {
        packOrder = null;
    }

    public static boolean isFromEqualOrHigherPack(ResourceLocation a, ResourceLocation b) {
        String packA = getTopPackNameElseNull(a);
        String packB = getTopPackNameElseNull(b);
        if (packA == null || packB == null) {
            return false;
        }
        return packA.equals(packB) || isHigherPack(packA, packB);
    }

    public static boolean isHigherPack(String packA, String packB) {
        if (packA == null) {
            return false;
        }
        if (packB == null) {
            return true;
        }
        if (packA.equals(packB)) {
            return false;
        }
        List<String> order = getPackOrder();
        int indexA = order.lastIndexOf(packA);
        int indexB = order.lastIndexOf(packB);
        if (indexA == -1 || indexB == -1) {
            return false;
        }
        return indexA > indexB;
    }

    public static ResourceLocation replaceIdentifier(ResourceLocation id, String from, String to) {
        if (id == null) {
            return null;
        }
        return res(id.getResourceDomain(), id.getResourcePath().replace(from, to));
    }

    public static ResourceLocation addVariantNumberSuffix(ResourceLocation identifier, int variant) {
        if (identifier == null || variant < 2) {
            return null;
        }
        String path = identifier.getResourcePath();
        if (!path.endsWith(".png")) {
            return null;
        }
        String base = path.substring(0, path.length() - 4);

        int strip = 0;
        while (strip < base.length() && isDigit(base.charAt(base.length() - 1 - strip))) {
            strip++;
        }
        if (strip > 0) {
            base = base.substring(0, base.length() - strip);
        }
        return res(identifier.getResourceDomain(), base + variant + ".png");
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    public static ImageData getImageElseNull(ResourceLocation location) {
        if (location == null || !resourceExists(location)) {
            return null;
        }
        try {
            IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(location);
            try (InputStream in = resource.getInputStream()) {
                if (in == null) {
                    return null;
                }
                return ImageData.loadImageFile(toByteArray(in));
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static byte[] toByteArray(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    public static boolean registerImageToIdentifier(ImageData image, ResourceLocation location) {
        if (image == null || location == null) {
            return false;
        }
        try {
            Minecraft.getMinecraft().getTextureManager().loadTexture(location, new DynamicTexture(image));
            return true;
        } catch (RuntimeException e) {
            logWarn("could not register texture " + location + " " + e);
            return false;
        }
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static String stripFormatting(String text) {
        return net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(text);
    }
}
