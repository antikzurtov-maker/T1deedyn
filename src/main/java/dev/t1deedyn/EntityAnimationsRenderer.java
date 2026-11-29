package dev.t1deedyn;

/**
 * Deterministic additive animation curves. The model mixin reuses these values
 * after vanilla has prepared its pose; no per-frame collections or objects.
 */
public final class EntityAnimationsRenderer {
    private static final String[] MODE_NAMES = {"Плавный", "Классический", "Динамичный"};

    private EntityAnimationsRenderer() {}

    public static String modeName() {
        return MODE_NAMES[Math.max(0, Math.min(2, ModConfig.entityAnimationMode))];
    }

    public static float intensity() {
        return (float) Math.max(0.0, Math.min(1.0, ModConfig.entityAnimationIntensity));
    }

    public static float idleSway(float age) {
        int mode = mode();
        float frequency = mode == 1 ? 0.055f : mode == 2 ? 0.105f : 0.075f;
        float amplitude = mode == 1 ? 0.012f : mode == 2 ? 0.038f : 0.025f;
        return (float) Math.sin(age * frequency) * amplitude * intensity();
    }

    public static float bodyRoll(float age, float limbDistance, boolean sneaking, boolean sprinting) {
        int mode = mode();
        float amount = intensity();
        float walk = clamp(limbDistance);
        float speed = mode == 1 ? 0.16f : mode == 2 ? 0.25f : 0.19f;
        float idleAmplitude = mode == 1 ? 0.010f : mode == 2 ? 0.030f : 0.018f;
        float strideAmplitude = mode == 1 ? 0.040f : mode == 2 ? 0.092f : 0.052f;
        float idle = (float) Math.sin(age * (mode == 2 ? 0.11f : 0.075f)) * idleAmplitude;
        float stride = (float) Math.sin(age * speed) * (sprinting ? strideAmplitude * 1.35f : strideAmplitude) * walk;
        return (idle + stride) * amount * (sneaking ? 0.5f : 1.0f);
    }

    public static float armRoll(float age, float limbDistance, boolean right, boolean sprinting) {
        int mode = mode();
        float walk = clamp(limbDistance);
        float direction = right ? 1.0f : -1.0f;
        float speed = mode == 1 ? 0.16f : mode == 2 ? 0.25f : 0.20f;
        float swingAmplitude = mode == 1 ? 0.060f : mode == 2 ? 0.145f : 0.075f;
        float idleAmplitude = mode == 1 ? 0.010f : mode == 2 ? 0.026f : 0.018f;
        float walking = (float) Math.cos(age * speed) * (sprinting ? swingAmplitude * 1.35f : swingAmplitude) * walk;
        float idle = (float) Math.sin(age * (mode == 2 ? 0.12f : 0.07f) + (right ? 0.0f : 1.2f)) * idleAmplitude;
        return direction * (walking + idle) * intensity();
    }

    public static float headRoll(float age, float limbDistance) {
        int mode = mode();
        float walk = clamp(limbDistance);
        float idleAmplitude = mode == 1 ? 0.007f : mode == 2 ? 0.020f : 0.012f;
        float walkAmplitude = mode == 1 ? 0.004f : mode == 2 ? 0.014f : 0.008f;
        return ((float) Math.sin(age * 0.06f) * idleAmplitude
                + (float) Math.sin(age * (mode == 2 ? 0.24f : 0.18f)) * walkAmplitude * walk) * intensity();
    }

    public static float legRoll(float age, float limbDistance, boolean right) {
        int mode = mode();
        if (mode == 1) return 0.0f;
        float walk = clamp(limbDistance);
        float amplitude = mode == 2 ? 0.035f : 0.012f;
        float phase = right ? 0.0f : (float) Math.PI;
        return (float) Math.sin(age * (mode == 2 ? 0.25f : 0.19f) + phase) * amplitude * walk * intensity();
    }

    /** Positive vertical velocity is the ascending part of a jump; falling is not jump lift. */
    public static float jumpAmount(double velocityY, boolean onGround) {
        if (onGround || velocityY <= 0.0) return 0.0f;
        return (float) Math.max(0.0, Math.min(1.0, velocityY * 1.7));
    }

    private static int mode() {
        return Math.max(0, Math.min(2, ModConfig.entityAnimationMode));
    }

    public static float swingAmount(float swingProgress) {
        return (float) Math.sin(Math.max(0.0f, Math.min(1.0f, swingProgress)) * Math.PI);
    }

    private static float clamp(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }
}
