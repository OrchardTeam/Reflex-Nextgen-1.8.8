package reflex.client.feature.module.impl.fire;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;

public class FireHeightModule extends Module {
    private static FireHeightModule instance;

    private final Setting heightSetting;
    private final Setting scaleSetting;

    public FireHeightModule() {
        super("Fire Height");
        instance = this;

        heightSetting = (Setting) addSetting(new Setting("Height", "Low", "Lower", "Default", "High"));
        heightSetting.index = 1; // "lower"

        scaleSetting = (Setting) addSetting(new Setting("Scale", "Compact", "Normal", "Tall"));
        scaleSetting.index = 0; // "compact"
    }

    public static FireHeightModule getInstance() {
        return instance;
    }

    public float getYOffset() {
        switch (heightSetting.get()) {
            case "Low":
                return -0.35F;
            case "Lower":
                return -0.22F;
            case "High":
                return 0.12F;
            case "Default":
            default:
                return 0.0F;
        }
    }

    public float getScaleY() {
        switch (scaleSetting.get()) {
            case "Compact":
                return 0.65F;
            case "Tall":
                return 1.25F;
            case "Normal":
            default:
                return 1.0F;
        }
    }
}