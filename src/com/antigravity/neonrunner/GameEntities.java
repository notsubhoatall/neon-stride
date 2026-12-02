package com.antigravity.neonrunner;

/**
 * Mutable game entity classes designed for low-GC pooling in the render loop.
 */
public final class GameEntities {

    private GameEntities() {
    }

    // Core & platform obstacles
    public static final int OBS_SPIKE = 1;
    public static final int OBS_TALL_BARRIER = 2;
    public static final int OBS_HOVER_DRONE = 3;
    public static final int OBS_PLATFORM = 4;
    public static final int OBS_PULSE_ORB = 5;

    // World signature obstacles
    public static final int OBS_HANGING_VINE = 6;
    public static final int OBS_ROLLING_LOG = 7;
    public static final int OBS_CACTUS = 8;
    public static final int OBS_QUICKSAND = 9;
    public static final int OBS_ROCK_SPIKE = 10;
    public static final int OBS_FALLING_BOULDER = 11;
    public static final int OBS_ICE_PATCH = 12;
    public static final int OBS_SNOWBALL = 13;
    public static final int OBS_CORAL_SPIKE = 14;
    public static final int OBS_LEAPING_SHARK = 15;
    public static final int OBS_HOVER_CAR = 16;
    public static final int OBS_TUMBLEWEED = 17;
    public static final int OBS_TRAIN_CAR = 18;
    public static final int OBS_TOMBSTONE = 19;
    public static final int OBS_GHOST_BLOCK = 20;
    public static final int OBS_GLITCH_BLOCK = 21;
    public static final int OBS_LAVA_GEYSER = 22;
    public static final int OBS_FIREBALL = 23;
    public static final int OBS_FINISH_PORTAL = 24;

    // 6 collectible power-ups
    public static final int POWER_SHIELD = 1;
    public static final int POWER_MAGNET = 2;
    public static final int POWER_BOOST = 3;
    public static final int POWER_SLOWMO = 4;
    public static final int POWER_JETPACK = 5;
    public static final int POWER_DOUBLE_JUMP = 6;

    public static final class Obstacle {
        public int kind;
        public float x;
        public float y;
        public float baseX;
        public float baseY;
        public float width;
        public float height;
        public float vx;
        public float vy;
        public float phase;
        public float amp;
        public float timer;
        public boolean solid;
        public boolean bonusClaimed;
        public boolean passed;

        public void set(int kind, float x, float y, float w, float h, float amp) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.baseX = x;
            this.baseY = y;
            this.width = w;
            this.height = h;
            this.vx = 0f;
            this.vy = 0f;
            this.phase = 0f;
            this.amp = amp;
            this.timer = 0f;
            this.solid = true;
            this.bonusClaimed = false;
            this.passed = false;
        }
    }

    public static final class Shard {
        public float x;
        public float y;
        public float baseY;
        public float phase;
        public boolean collected;

        public void set(float x, float y, float phase) {
            this.x = x;
            this.y = y;
            this.baseY = y;
            this.phase = phase;
            this.collected = false;
        }
    }

    public static final class PowerUp {
        public int kind;
        public float x;
        public float y;
        public float baseY;
        public float phase;
        public boolean collected;

        public void set(int kind, float x, float y) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.baseY = y;
            this.phase = 0f;
            this.collected = false;
        }
    }

    public static final class Particle {
        public boolean active;
        public float x;
        public float y;
        public float vx;
        public float vy;
        public float life;
        public float maxLife;
        public float size;
        public int color;
        public boolean ring;
        public boolean square;
    }

    public static final class FloatingText {
        public boolean active;
        public String text;
        public float x;
        public float y;
        public float vy;
        public float life;
        public float maxLife;
        public int color;
    }
}
