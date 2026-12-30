package traben.entity_model_features.models.animation.math;

public class MathConstant implements MathComponent {
    private final float value;

    public MathConstant(float value) {
        this.value = value;
    }

    @Override
    public float getResult() {
        return value;
    }
}
