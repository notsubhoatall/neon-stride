package com.antigravity.neonrunner;

/**
 * Data-driven progression configuration for Level 0 (Tutorial) and Levels 1-100.
 */
public final class LevelConfig {

    public static final int MAX_LEVEL = 100;

    public final int level;
    public final int worldId;
    public final boolean isTutorial;
    public final float targetDistanceMeters;
    public final float baseSpeed;
    public final float speedScale;
    public final float gapScale;
    public final int starDiamondTarget;

    private LevelConfig(
            int level,
            int worldId,
            boolean isTutorial,
            float targetDistanceMeters,
            float baseSpeed,
            float speedScale,
            float gapScale,
            int starDiamondTarget
    ) {
        this.level = level;
        this.worldId = worldId;
        this.isTutorial = isTutorial;
        this.targetDistanceMeters = targetDistanceMeters;
        this.baseSpeed = baseSpeed;
        this.speedScale = speedScale;
        this.gapScale = gapScale;
        this.starDiamondTarget = starDiamondTarget;
    }

    public static LevelConfig forLevel(int level) {
        if (level <= 0) {
            return new LevelConfig(
                    0,
                    WorldTheme.WORLD_CYBERPUNK,
                    true,
                    300f,
                    440f,
                    0.02f,
                    1.25f,
                    5
            );
        }
        int clamped = Math.min(MAX_LEVEL, level);
        int worldId = (clamped - 1) / 10;
        float progress = (clamped - 1) / 99.0f;

        // 400m on Level 1 scaling up to 1550m on Level 100
        float targetDist = Math.round((400f + progress * 1150f) / 10f) * 10f;
        float startSpeed = 485f + progress * 345f; // 485 -> 830
        float accel = 0.14f + progress * 0.14f;
        float gap = 1.10f - progress * 0.42f;      // 1.10 -> 0.68
        int diamondGoal = 5 + (clamped / 8);

        return new LevelConfig(
                clamped,
                worldId,
                false,
                targetDist,
                startSpeed,
                accel,
                gap,
                diamondGoal
        );
    }

    public static LevelConfig forEndless(int worldId) {
        int clampedWorld = Math.max(0, Math.min(WorldTheme.WORLD_COUNT - 1, worldId));
        float startSpeed = 510f + clampedWorld * 14f;
        return new LevelConfig(
                -1,
                clampedWorld,
                false,
                Float.MAX_VALUE,
                startSpeed,
                0.26f,
                Math.max(0.78f, 1.0f - clampedWorld * 0.022f),
                10
        );
    }
}
