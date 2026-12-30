/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.render;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;

public class Ids {
    private final short[] blocks = new short[4096];
    private final Map<String, Integer> entities = new HashMap<>();
    private final Map<Integer, Integer> items = new HashMap<>();

    public Ids() {
        for (int i = 0; i < blocks.length; i++) {
            blocks[i] = (short) (i >> 4);
        }
    }

    public int block(int packed) {
        return blocks[packed];
    }

    public int item(int id) {
        Integer found = items.get(id);
        return found == null ? id : found;
    }

    public int entity(String name, int id) {
        Integer found = name == null ? null : entities.get(plain(name));
        return found == null ? id : found;
    }

    private static String plain(String name) {
        return name.toLowerCase().replace("minecraft:", "").replace("_", "");
    }

    public void entities(int id, String names) {
        for (String name : names.split("\\s+")) {
            entities.put(plain(name), id);
        }
    }

    public void items(int id, String names) {
        for (String name : names.split("\\s+")) {
            try {
                Item item = Item.getByNameOrId(name);
                if (item != null) {
                    items.put(Item.getIdFromItem(item), id);
                }
            } catch (RuntimeException e) {
                continue;
            }
        }
    }

    public void blocks(int id, String names) {
        for (String name : names.split("\\s+")) {
            if (!name.isEmpty()) {
                block(id, name);
            }
        }
    }

    private void block(int id, String name) {
        String[] parts = name.split(":");
        int at = 0;
        if (parts.length > 1 && !number(parts[0]) && !parts[1].contains("=") && !number(parts[1].split(",")[0])) {
            if (!parts[0].equals("minecraft")) {
                return;
            }
            at = 1;
        }
        Block block;
        if (number(parts[at])) {
            block = Block.getBlockById(Integer.parseInt(parts[at]));
        } else {
            ResourceLocation place = new ResourceLocation(parts[at]);
            block = Block.blockRegistry.containsKey(place) ? Block.blockRegistry.getObject(place) : null;
        }
        if (block == null) {
            return;
        }
        int base = Block.getIdFromBlock(block) << 4;
        if (base >= 4096) {
            return;
        }
        if (at + 1 < parts.length && number(parts[at + 1].split(",")[0].split("-")[0])) {
            for (String part : parts[at + 1].split(",")) {
                String[] ends = part.split("-");
                int from = Integer.parseInt(ends[0]);
                int to = Integer.parseInt(ends[ends.length - 1]);
                for (int meta = from; meta <= to && meta < 16; meta++) {
                    blocks[base | meta] = (short) id;
                }
            }
            return;
        }
        for (IBlockState state : block.getBlockState().getValidStates()) {
            boolean fits = true;
            for (int i = at + 1; i < parts.length && fits; i++) {
                fits = fits(state, parts[i]);
            }
            if (fits) {
                blocks[base | block.getMetaFromState(state)] = (short) id;
            }
        }
        if (at + 1 == parts.length) {
            for (int meta = 0; meta < 16; meta++) {
                blocks[base | meta] = (short) id;
            }
        }
    }

    private static boolean fits(IBlockState state, String test) {
        int split = test.indexOf('=');
        if (split < 0) {
            return false;
        }
        for (Map.Entry<IProperty, Comparable> entry : state.getProperties().entrySet()) {
            if (entry.getKey().getName().equals(test.substring(0, split))) {
                for (String value : test.substring(split + 1).split(",")) {
                    if (entry.getKey().getName(entry.getValue()).equals(value)) {
                        return true;
                    }
                }
                return false;
            }
        }
        return false;
    }

    private static boolean number(String text) {
        return !text.isEmpty() && Character.isDigit(text.charAt(0));
    }
}
