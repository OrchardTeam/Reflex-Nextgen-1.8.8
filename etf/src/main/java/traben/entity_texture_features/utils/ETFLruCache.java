package traben.entity_texture_features.utils;

import java.util.LinkedHashMap;
import java.util.Map;

import net.lax1dude.eaglercraft.v1_8.EaglercraftUUID;

public class ETFLruCache {

    private static final int DEFAULT_SIZE = 500;

    public static class EaglercraftUUIDInteger {
        private final Inner<EaglercraftUUID, Integer> map;

        public EaglercraftUUIDInteger() {
            this(DEFAULT_SIZE);
        }

        public EaglercraftUUIDInteger(int size) {
            map = new Inner<>(size);
        }

        public boolean containsKey(EaglercraftUUID key) {
            return map.containsKey(key);
        }

        public int get(EaglercraftUUID key) {
            Integer value = map.get(key);
            return value == null ? -1 : value;
        }

        public void put(EaglercraftUUID key, int value) {
            map.put(key, value);
        }

        public void remove(EaglercraftUUID key) {
            map.remove(key);
        }

        public void clear() {
            map.clear();
        }

        public int size() {
            return map.size();
        }
    }

    public static class EaglercraftUUIDBoolean {
        private final Inner<EaglercraftUUID, Boolean> map;

        public EaglercraftUUIDBoolean() {
            this(DEFAULT_SIZE);
        }

        public EaglercraftUUIDBoolean(int size) {
            map = new Inner<>(size);
        }

        public boolean containsKey(EaglercraftUUID key) {
            return map.containsKey(key);
        }

        public boolean get(EaglercraftUUID key) {
            Boolean value = map.get(key);
            return value != null && value;
        }

        public void put(EaglercraftUUID key, boolean value) {
            map.put(key, value);
        }

        public void clear() {
            map.clear();
        }

        public int size() {
            return map.size();
        }
    }

    @SuppressWarnings("serial")
    private static class Inner<K, V> extends LinkedHashMap<K, V> {
        private final int maxSize;

        Inner(int maxSize) {
            super(16, 0.75f, true);
            this.maxSize = Math.max(1, maxSize);
        }

        @Override
        protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
            return size() > maxSize;
        }
    }
}
