/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.pack;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.Filesystem;
import net.lax1dude.eaglercraft.v1_8.internal.IEaglerFilesystem;
import net.lax1dude.eaglercraft.v1_8.internal.vfs2.VFile2;

import reflex.shader.render.Shaders;

public class PackStore {
    private static IEaglerFilesystem filesystem;

    private static VFile2 file(String name) {
        if (filesystem == null) {
            filesystem = Filesystem.getHandleFor("shaderpacks");
        }
        return VFile2.create(filesystem, name);
    }

    public static List<String> list() {
        List<String> names = new ArrayList<>();
        String text = file("list.txt").getAllChars();
        if (text != null) {
            for (String line : text.split("\n")) {
                if (!line.trim().isEmpty()) {
                    names.add(line.trim());
                }
            }
        }
        return names;
    }

    private static void list(List<String> names) {
        file("list.txt").setAllChars(String.join("\n", names));
    }

    public static String add(String name, byte[] data) {
        String plain = name.toLowerCase().endsWith(".zip") ? name.substring(0, name.length() - 4) : name;
        plain = plain.replaceAll("[^A-Za-z0-9\\-_ \\(\\)\\.\\+]", "_");
        try {
            if (read(data).isEmpty()) {
                return null;
            }
        } catch (IOException e) {
            return null;
        }
        file(plain + ".zip").setAllBytes(data);
        List<String> names = list();
        names.remove(plain);
        names.add(plain);
        list(names);
        return plain;
    }

    public static void remove(String name) {
        file(name + ".zip").delete();
        file(name + ".txt").delete();
        List<String> names = list();
        names.remove(name);
        list(names);
    }

    private static Map<String, byte[]> read(byte[] data) throws IOException {
        Map<String, byte[]> files = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry entry;
            byte[] part = new byte[8192];
            while ((entry = zip.getNextEntry()) != null) {
                String path = entry.getName().replace('\\', '/');
                int from = path.startsWith("shaders/") ? 0 : path.indexOf("/shaders/") + 1;
                if (entry.isDirectory() || !path.startsWith("shaders/", from)) {
                    continue;
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                int count;
                while ((count = zip.read(part)) > 0) {
                    out.write(part, 0, count);
                }
                files.put(path.substring(from + 8), out.toByteArray());
            }
        }
        return files;
    }

    public static ShaderPack open(String name) {
        byte[] data = file(name + ".zip").getAllBytes();
        if (data == null) {
            return null;
        }
        try {
            ShaderPack pack = new ShaderPack(name, read(data), Shaders.macros());
            String saved = file(name + ".txt").getAllChars();
            if (saved != null) {
                for (String line : saved.split("\n")) {
                    int split = line.indexOf('=');
                    Option option = split < 0 ? null : pack.options.get(line.substring(0, split));
                    if (option != null && option.values.contains(line.substring(split + 1))) {
                        option.value = line.substring(split + 1);
                    }
                }
                pack.apply();
            }
            return pack;
        } catch (IOException | RuntimeException e) {
            EagRuntime.debugPrintStackTrace(e);
            return null;
        }
    }

    public static void save(ShaderPack pack) {
        StringBuilder text = new StringBuilder();
        for (Option option : pack.options.values()) {
            if (!option.value.equals(option.first)) {
                text.append(option.name).append('=').append(option.value).append('\n');
            }
        }
        file(pack.name + ".txt").setAllChars(text.toString());
    }

    public static void choose(String name) {
        file("chosen.txt").setAllChars(name == null ? "" : name);
        Shaders.use(name == null ? null : open(name));
    }

    public static void restore() {
        try {
            String name = file("chosen.txt").getAllChars();
            if (name != null && !name.trim().isEmpty() && list().contains(name.trim())) {
                Shaders.use(open(name.trim()));
            }
        } catch (RuntimeException e) {
            EagRuntime.debugPrintStackTrace(e);
        }
    }
}
