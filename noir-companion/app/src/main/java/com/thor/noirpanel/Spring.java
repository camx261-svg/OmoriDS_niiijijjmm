package com.thor.noirpanel;

/** A value that goes to its target with some bounce. */
final class Spring {
    float value, target;
    private float speed;
    private final float stiffness, damping;

    /** @param bounce 0 for none, towards 1 for more */
    Spring(float start, float stiffness, float bounce) {
        value = target = start;
        this.stiffness = stiffness;
        damping = 2 * (float) Math.sqrt(stiffness) * (1 - bounce);
    }

    void kick(float speed) { this.speed += speed; }

    /** @return whether it is still moving */
    boolean step(float seconds) {
        // Small steps keep it stable when a frame arrives late.
        for (float left = Math.min(seconds, 0.1f); left > 0; left -= 0.004f) {
            float dt = Math.min(left, 0.004f);
            speed += (stiffness * (target - value) - damping * speed) * dt;
            value += speed * dt;
        }
        if (Math.abs(target - value) > 0.001f || Math.abs(speed) > 0.01f) return true;
        value = target;
        speed = 0;
        return false;
    }

    void settle() {
        value = target;
        speed = 0;
    }
}
