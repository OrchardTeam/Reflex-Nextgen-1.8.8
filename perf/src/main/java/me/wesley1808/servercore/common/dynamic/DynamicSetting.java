package me.wesley1808.servercore.common.dynamic;

public enum DynamicSetting {
    MOBCAP_PERCENTAGE(0, 1024, 100),
    CHUNK_TICK_DISTANCE(2, 256, 10);

    private final int minimumBound;
    private final int maximumBound;
    private final int defaultValue;
    private int value;

    DynamicSetting(int minimumBound, int maximumBound, int defaultValue) {
        this.minimumBound = minimumBound;
        this.maximumBound = maximumBound;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public static void resetAll() {
        for (DynamicSetting setting : values()) {
            setting.value = setting.defaultValue;
        }
    }

    public void set(int value) {
        this.value = value;
    }

    public int get() {
        return this.value;
    }

    public int getLowerBound() {
        return this.minimumBound;
    }

    public int getUpperBound() {
        return this.maximumBound;
    }
}
