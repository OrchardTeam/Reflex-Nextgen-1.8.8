package me.wesley1808.servercore.common.dynamic;

public class Setting {
    private final DynamicSetting dynamicSetting;
    private final int max;
    private final int min;
    private final int increment;
    private final int interval;

    public Setting(DynamicSetting dynamicSetting, int max, int min, int increment, int interval) {
        this.dynamicSetting = dynamicSetting;
        this.max = max;
        this.min = min;
        this.increment = increment;
        this.interval = interval;
    }

    public DynamicSetting dynamicSetting() {
        return this.dynamicSetting;
    }

    public int max() {
        return Math.min(this.max, this.dynamicSetting.getUpperBound());
    }

    public int min() {
        return Math.max(this.min, this.dynamicSetting.getLowerBound());
    }

    public int increment() {
        return this.increment;
    }

    public int interval() {
        return this.interval;
    }
}
