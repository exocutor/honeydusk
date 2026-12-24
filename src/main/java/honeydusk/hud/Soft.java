package honeydusk.hud;

import honeydusk.Clock;

// a number that goes where it is sent softly and comes to rest there without swinging
final class Soft {
    float at;
    private float speed;

    Soft(float at) { this.at = at; }

    // a greater quickness gets there sooner, about four over it seconds
    float toward(float goal, float seconds, float quick) {
        if (seconds <= 0.0f) return at;
        float off = at - goal, push = (speed + quick * off) * seconds, left = (float) Math.exp(-quick * seconds);
        at = goal + (off + push) * left;
        speed = (speed - quick * push) * left;
        if (Math.abs(at - goal) < 0.002f && Math.abs(speed) < 0.02f) set(goal);
        return at;
    }

    void set(float value) {
        at = value;
        speed = 0.0f;
    }

    static float hold(float value, float least, float most) { return Math.max(least, Math.min(most, value)); }

    // from nought to one with a small overshoot, for things that come in
    static float land(float share) {
        float t = hold(share, 0.0f, 1.0f) - 1.0f;
        return 1.0f + 2.4f * t * t * t + 1.4f * t * t;
    }

    static float ease(float share) {
        float t = hold(share, 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    // tells how many seconds went by since it was last asked, a long pause counting as a short one
    static final class Beat {
        private long last;

        float seconds() {
            long now = Clock.nanos();
            float passed = last == 0L ? 0.0f : Math.max(0.0f, Math.min(0.1f, (now - last) / 1.0e9f));
            last = now;
            return passed;
        }
    }

    // how far something has come in, in time that runs evenly one way or the other
    static final class Presence {
        private final float in, out;
        float at;

        Presence(float in, float out) {
            this.in = in;
            this.out = out;
        }

        float step(boolean wanted, float seconds) {
            at = hold(at + (wanted ? seconds / in : -seconds / out), 0.0f, 1.0f);
            return at;
        }
    }
}
