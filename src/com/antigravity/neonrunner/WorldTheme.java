package com.antigravity.neonrunner;

/**
 * Data-driven definition for the 10 distinct runner worlds (Levels 1-100).
 */
public final class WorldTheme {

    public static final int WORLD_JUNGLE = 0;
    public static final int WORLD_DESERT = 1;
    public static final int WORLD_MOUNTAIN = 2;
    public static final int WORLD_SNOW = 3;
    public static final int WORLD_SEA = 4;
    public static final int WORLD_CYBERPUNK = 5;
    public static final int WORLD_COWBOY = 6;
    public static final int WORLD_GHOST = 7;
    public static final int WORLD_GLITCH = 8;
    public static final int WORLD_HELL = 9;
    public static final int WORLD_COUNT = 10;

    public static final int AMBIENT_FIREFLIES = 0;
    public static final int AMBIENT_SAND = 1;
    public static final int AMBIENT_WIND = 2;
    public static final int AMBIENT_SNOW = 3;
    public static final int AMBIENT_BUBBLES = 4;
    public static final int AMBIENT_CYBER = 5;
    public static final int AMBIENT_DUST = 6;
    public static final int AMBIENT_WISPS = 7;
    public static final int AMBIENT_MATRIX = 8;
    public static final int AMBIENT_EMBERS = 9;

    public final int id;
    public final String name;
    public final String levelRange;
    public final String hazardNote;
    public final int skyTop;
    public final int skyBottom;
    public final int accentColor;
    public final int farFill;
    public final int nearFill;
    public final int deckFill;
    public final int rimColor;
    public final int ambientType;

    private WorldTheme(
            int id,
            String name,
            String levelRange,
            String hazardNote,
            int skyTop,
            int skyBottom,
            int accentColor,
            int farFill,
            int nearFill,
            int deckFill,
            int rimColor,
            int ambientType
    ) {
        this.id = id;
        this.name = name;
        this.levelRange = levelRange;
        this.hazardNote = hazardNote;
        this.skyTop = skyTop;
        this.skyBottom = skyBottom;
        this.accentColor = accentColor;
        this.farFill = farFill;
        this.nearFill = nearFill;
        this.deckFill = deckFill;
        this.rimColor = rimColor;
        this.ambientType = ambientType;
    }

    public static final WorldTheme[] THEMES = {
            new WorldTheme(
                    WORLD_JUNGLE, "JUNGLE", "1-10", "Vines & Rolling Logs",
                    0xFF061E14, 0xFF15492E, 0xFF42FF7A,
                    0xFF0C301E, 0xFF071F13, 0xFF142D16, 0xFF56FF88,
                    AMBIENT_FIREFLIES
            ),
            new WorldTheme(
                    WORLD_DESERT, "DESERT", "11-20", "Cacti & Quicksand",
                    0xFF2D1206, 0xFFBA5D1B, 0xFFFFB830,
                    0xFF6B3210, 0xFF451E08, 0xFF7D4316, 0xFFFFD066,
                    AMBIENT_SAND
            ),
            new WorldTheme(
                    WORLD_MOUNTAIN, "MOUNTAIN", "21-30", "Cliffs & Falling Boulders",
                    0xFF0D1A2D, 0xFF395880, 0xFF7AD7FF,
                    0xFF22364F, 0xFF152336, 0xFF26303D, 0xFFA6E3FF,
                    AMBIENT_WIND
            ),
            new WorldTheme(
                    WORLD_SNOW, "SNOW", "31-40", "Ice Patches & Snowballs",
                    0xFF091B33, 0xFF4577A6, 0xFFB8F2FF,
                    0xFF214266, 0xFF162D47, 0xFF1E3B59, 0xFFE6FAFF,
                    AMBIENT_SNOW
            ),
            new WorldTheme(
                    WORLD_SEA, "SEA", "41-50", "Coral & Leaping Sharks",
                    0xFF021626, 0xFF0B4F6E, 0xFF00F0D4,
                    0xFF06324A, 0xFF042233, 0xFF05273B, 0xFF52FFEE,
                    AMBIENT_BUBBLES
            ),
            new WorldTheme(
                    WORLD_CYBERPUNK, "CYBERPUNK", "51-60", "Neon Grid & Hover-Cars",
                    0xFF050A1F, 0xFF10204A, 0xFF00F5FF,
                    0xFF0B1433, 0xFF070C1F, 0xFF050814, 0xFFFFFFFF,
                    AMBIENT_CYBER
            ),
            new WorldTheme(
                    WORLD_COWBOY, "COWBOY", "61-70", "Tumbleweeds & Train Cars",
                    0xFF2C080D, 0xFFD95829, 0xFFFFAE42,
                    0xFF5E1D17, 0xFF360E0C, 0xFF4E2012, 0xFFFFC971,
                    AMBIENT_DUST
            ),
            new WorldTheme(
                    WORLD_GHOST, "SCARY GHOST", "71-80", "Fog & Phasing Ghost Blocks",
                    0xFF070512, 0xFF20153B, 0xFFA96BFF,
                    0xFF160E2B, 0xFF0E081C, 0xFF130F21, 0xFFCFA8FF,
                    AMBIENT_WISPS
            ),
            new WorldTheme(
                    WORLD_GLITCH, "GLITCH & HACK", "81-90", "Glitch Blocks & RGB Shifts",
                    0xFF020804, 0xFF06210F, 0xFF00FF66,
                    0xFF04140A, 0xFF020B05, 0xFF030D06, 0xFF5CFF9D,
                    AMBIENT_MATRIX
            ),
            new WorldTheme(
                    WORLD_HELL, "HELL & DEVIL", "91-100", "Lava Geysers & Fireballs",
                    0xFF120102, 0xFF590807, 0xFFFF3814,
                    0xFF290405, 0xFF160203, 0xFF240502, 0xFFFF6E24,
                    AMBIENT_EMBERS
            )
    };

    public static WorldTheme forWorldId(int worldId) {
        if (worldId < 0 || worldId >= WORLD_COUNT) {
            return THEMES[0];
        }
        return THEMES[worldId];
    }

    public static WorldTheme forLevel(int level) {
        if (level <= 0) {
            return THEMES[WORLD_CYBERPUNK];
        }
        int worldId = Math.min(WORLD_COUNT - 1, (level - 1) / 10);
        return THEMES[worldId];
    }
}
