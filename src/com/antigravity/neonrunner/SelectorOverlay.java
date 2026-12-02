package com.antigravity.neonrunner;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * Handles Campaign Level (0-100) and Endless Map (10 worlds) selection,
 * star & unlock persistence, and the "Unlock All Maps (Preview)" toggle.
 */
public class SelectorOverlay {

    private static final String KEY_HIGHEST_LEVEL = "highest_unlocked_level";
    private static final String KEY_UNLOCK_ALL = "unlock_all_maps";
    private static final String KEY_STARS_PREFIX = "level_stars_";

    public static final int ACTION_NONE = 0;
    public static final int ACTION_CLOSE = 1;
    public static final int ACTION_START_LEVEL = 2;
    public static final int ACTION_START_ENDLESS = 3;

    private final SharedPreferences prefs;
    private int highestUnlockedLevel;
    private boolean unlockAllMaps;
    private final int[] levelStars = new int[LevelConfig.MAX_LEVEL + 1];

    private boolean campaignMode = true;
    private int selectedWorldId = 0;
    private int chosenLevel = 1;
    private int chosenWorld = 0;

    private final RectF panelRect = new RectF();
    private final RectF closeBtnRect = new RectF();
    private final RectF unlockAllBtnRect = new RectF();
    private final RectF tutorialBtnRect = new RectF();
    private final RectF[] worldBtnRects = new RectF[WorldTheme.WORLD_COUNT];
    private final RectF[] levelBtnRects = new RectF[10];
    private final RectF tempRect = new RectF();

    public SelectorOverlay(SharedPreferences prefs) {
        this.prefs = prefs;
        highestUnlockedLevel = Math.max(1, Math.min(LevelConfig.MAX_LEVEL, prefs.getInt(KEY_HIGHEST_LEVEL, 1)));
        unlockAllMaps = prefs.getBoolean(KEY_UNLOCK_ALL, false);
        for (int i = 0; i <= LevelConfig.MAX_LEVEL; i++) {
            levelStars[i] = Math.max(0, Math.min(3, prefs.getInt(KEY_STARS_PREFIX + i, 0)));
        }
        selectedWorldId = Math.min(WorldTheme.WORLD_COUNT - 1, (highestUnlockedLevel - 1) / 10);

        for (int i = 0; i < WorldTheme.WORLD_COUNT; i++) {
            worldBtnRects[i] = new RectF();
        }
        for (int i = 0; i < 10; i++) {
            levelBtnRects[i] = new RectF();
        }
    }

    public boolean isUnlockAllMaps() {
        return unlockAllMaps;
    }

    public void toggleUnlockAllMaps() {
        unlockAllMaps = !unlockAllMaps;
        prefs.edit().putBoolean(KEY_UNLOCK_ALL, unlockAllMaps).apply();
    }

    public int getHighestUnlockedLevel() {
        return highestUnlockedLevel;
    }

    public boolean isLevelUnlocked(int level) {
        return level <= 0 || unlockAllMaps || level <= highestUnlockedLevel;
    }

    public boolean isWorldUnlocked(int worldId) {
        if (unlockAllMaps || worldId <= 0) {
            return true;
        }
        int requiredLevel = worldId * 10 + 1;
        return highestUnlockedLevel >= requiredLevel;
    }

    public int getLevelStars(int level) {
        if (level < 0 || level > LevelConfig.MAX_LEVEL) {
            return 0;
        }
        return levelStars[level];
    }

    public int getTotalStars() {
        int sum = 0;
        for (int i = 1; i <= LevelConfig.MAX_LEVEL; i++) {
            sum += levelStars[i];
        }
        return sum;
    }

    public void recordLevelCompletion(int level, int stars) {
        if (level < 0 || level > LevelConfig.MAX_LEVEL) {
            return;
        }
        SharedPreferences.Editor ed = prefs.edit();
        if (stars > levelStars[level]) {
            levelStars[level] = stars;
            ed.putInt(KEY_STARS_PREFIX + level, stars);
        }
        if (level >= 1 && level >= highestUnlockedLevel && highestUnlockedLevel < LevelConfig.MAX_LEVEL) {
            highestUnlockedLevel = level + 1;
            ed.putInt(KEY_HIGHEST_LEVEL, highestUnlockedLevel);
        }
        ed.apply();
    }

    public void openCampaign() {
        campaignMode = true;
        if (!isWorldUnlocked(selectedWorldId)) {
            selectedWorldId = 0;
        }
    }

    public void openEndless() {
        campaignMode = false;
    }

    public int getChosenLevel() {
        return chosenLevel;
    }

    public int getChosenWorld() {
        return chosenWorld;
    }

    public void layout(float vw, float vh) {
        float pw = Math.min(vw - 36f, 1020f);
        float ph = Math.min(vh - 28f, 620f);
        float left = (vw - pw) * 0.5f;
        float top = (vh - ph) * 0.5f;
        panelRect.set(left, top, left + pw, top + ph);

        closeBtnRect.set(panelRect.right - 104f, panelRect.top + 16f, panelRect.right - 18f, panelRect.top + 58f);
        unlockAllBtnRect.set(closeBtnRect.left - 246f, panelRect.top + 16f, closeBtnRect.left - 12f, panelRect.top + 58f);

        float pad = 20f;
        float innerW = pw - pad * 2f;

        if (campaignMode) {
            // Top bar: Level 0 Tutorial pill + 10 World tabs (5x2)
            float tutW = 190f;
            float topRowY = panelRect.top + 74f;
            tutorialBtnRect.set(panelRect.left + pad, topRowY, panelRect.left + pad + tutW, topRowY + 94f);

            float worldGridLeft = tutorialBtnRect.right + 12f;
            float worldGridW = panelRect.right - pad - worldGridLeft;
            float wGap = 8f;
            float wColW = (worldGridW - wGap * 4f) / 5f;
            float wRowH = 43f;
            for (int i = 0; i < WorldTheme.WORLD_COUNT; i++) {
                int c = i % 5;
                int r = i / 5;
                float wl = worldGridLeft + c * (wColW + wGap);
                float wt = topRowY + r * (wRowH + wGap);
                worldBtnRects[i].set(wl, wt, wl + wColW, wt + wRowH);
            }

            // Bottom area: 10 Levels (5x2 grid)
            float lvlTop = topRowY + 114f;
            float lvlBot = panelRect.bottom - 22f;
            float lGap = 12f;
            float lW = (innerW - lGap * 4f) / 5f;
            float lH = (lvlBot - lvlTop - lGap) * 0.5f;
            for (int i = 0; i < 10; i++) {
                int c = i % 5;
                int r = i / 5;
                float ll = panelRect.left + pad + c * (lW + lGap);
                float lt = lvlTop + r * (lH + lGap);
                levelBtnRects[i].set(ll, lt, ll + lW, lt + lH);
            }
        } else {
            // Endless Mode: 10 World cards in a 5x2 grid
            float topY = panelRect.top + 82f;
            float botY = panelRect.bottom - 26f;
            float gap = 12f;
            float wW = (innerW - gap * 4f) / 5f;
            float wH = (botY - topY - gap) * 0.5f;
            for (int i = 0; i < WorldTheme.WORLD_COUNT; i++) {
                int c = i % 5;
                int r = i / 5;
                float wl = panelRect.left + pad + c * (wW + gap);
                float wt = topY + r * (wH + gap);
                worldBtnRects[i].set(wl, wt, wl + wW, wt + wH);
            }
        }
    }

    public int handleTouch(float vx, float vy) {
        if (!panelRect.contains(vx, vy) || closeBtnRect.contains(vx, vy)) {
            return ACTION_CLOSE;
        }
        if (unlockAllBtnRect.contains(vx, vy)) {
            toggleUnlockAllMaps();
            return ACTION_NONE;
        }

        if (campaignMode) {
            if (tutorialBtnRect.contains(vx, vy)) {
                chosenLevel = 0;
                return ACTION_START_LEVEL;
            }
            for (int i = 0; i < WorldTheme.WORLD_COUNT; i++) {
                if (worldBtnRects[i].contains(vx, vy)) {
                    selectedWorldId = i;
                    return ACTION_NONE;
                }
            }
            for (int i = 0; i < 10; i++) {
                if (levelBtnRects[i].contains(vx, vy)) {
                    int lvl = selectedWorldId * 10 + i + 1;
                    if (isLevelUnlocked(lvl)) {
                        chosenLevel = lvl;
                        return ACTION_START_LEVEL;
                    }
                    return ACTION_NONE;
                }
            }
        } else {
            for (int i = 0; i < WorldTheme.WORLD_COUNT; i++) {
                if (worldBtnRects[i].contains(vx, vy)) {
                    if (isWorldUnlocked(i)) {
                        chosenWorld = i;
                        return ACTION_START_ENDLESS;
                    }
                    return ACTION_NONE;
                }
            }
        }
        return ACTION_NONE;
    }

    public void draw(Canvas canvas, float vw, float vh, Paint paint, Paint strokePaint, Paint textPaint) {
        layout(vw, vh);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xD2040712);
        canvas.drawRect(0f, 0f, vw, vh, paint);

        paint.setColor(0xEE0A1124);
        canvas.drawRoundRect(panelRect, 22f, 22f, paint);
        strokePaint.setStrokeWidth(3f);
        strokePaint.setColor(campaignMode ? 0xFF00F5FF : 0xFFFF38B8);
        canvas.drawRoundRect(panelRect, 22f, 22f, strokePaint);

        // Title
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(26f);
        String title = campaignMode
                ? "CAMPAIGN (★ " + getTotalStars() + "/300)"
                : "ENDLESS MODE • SELECT WORLD";
        canvas.drawText(title, panelRect.left + 22f, panelRect.top + 46f, textPaint);

        // Unlock All Maps (Preview) toggle
        paint.setColor(unlockAllMaps ? 0xFF143D28 : 0xFF18223C);
        canvas.drawRoundRect(unlockAllBtnRect, 12f, 12f, paint);
        strokePaint.setStrokeWidth(2f);
        strokePaint.setColor(unlockAllMaps ? 0xFF39FF14 : 0x88FFAE42);
        canvas.drawRoundRect(unlockAllBtnRect, 12f, 12f, strokePaint);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(unlockAllMaps ? 0xFF8CFF78 : 0xFFFFD166);
        textPaint.setTextSize(14f);
        canvas.drawText(unlockAllMaps ? "UNLOCK ALL MAPS: ON" : "UNLOCK ALL MAPS: OFF",
                unlockAllBtnRect.centerX(), unlockAllBtnRect.centerY() + 5f, textPaint);

        // Close button
        paint.setColor(0xFF261124);
        canvas.drawRoundRect(closeBtnRect, 12f, 12f, paint);
        strokePaint.setColor(0xFFFF3864);
        canvas.drawRoundRect(closeBtnRect, 12f, 12f, strokePaint);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(18f);
        canvas.drawText("CLOSE", closeBtnRect.centerX(), closeBtnRect.centerY() + 6f, textPaint);

        if (campaignMode) {
            drawCampaignView(canvas, paint, strokePaint, textPaint);
        } else {
            drawEndlessView(canvas, paint, strokePaint, textPaint);
        }
    }

    private void drawCampaignView(Canvas canvas, Paint paint, Paint strokePaint, Paint textPaint) {
        // Level 0 Tutorial card
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF10243D);
        canvas.drawRoundRect(tutorialBtnRect, 14f, 14f, paint);
        strokePaint.setStrokeWidth(2.4f);
        strokePaint.setColor(0xFF00F5FF);
        canvas.drawRoundRect(tutorialBtnRect, 14f, 14f, strokePaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(0xFF00F5FF);
        textPaint.setTextSize(15f);
        canvas.drawText("LEVEL 0", tutorialBtnRect.centerX(), tutorialBtnRect.top + 26f, textPaint);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(20f);
        canvas.drawText("TUTORIAL", tutorialBtnRect.centerX(), tutorialBtnRect.top + 52f, textPaint);
        textPaint.setColor(0xFFFFD100);
        textPaint.setTextSize(16f);
        canvas.drawText(formatStars(levelStars[0]), tutorialBtnRect.centerX(), tutorialBtnRect.top + 78f, textPaint);

        // 10 World selector pills
        for (int i = 0; i < WorldTheme.WORLD_COUNT; i++) {
            WorldTheme wt = WorldTheme.THEMES[i];
            RectF r = worldBtnRects[i];
            boolean selected = (i == selectedWorldId);
            boolean unlocked = isWorldUnlocked(i);

            paint.setColor(selected ? ParallaxRenderer.withAlpha(wt.accentColor, 65)
                    : (unlocked ? 0xFF111B33 : 0xFF0D1120));
            canvas.drawRoundRect(r, 10f, 10f, paint);
            strokePaint.setStrokeWidth(selected ? 2.5f : 1.4f);
            strokePaint.setColor(selected ? wt.accentColor : (unlocked ? 0x66FFFFFF : 0x44667788));
            canvas.drawRoundRect(r, 10f, 10f, strokePaint);

            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(unlocked ? 0xFFFFFFFF : 0xFF6B7B99);
            textPaint.setTextSize(11.5f);
            canvas.drawText(wt.name, r.centerX(), r.centerY() + 1f, textPaint);

            textPaint.setColor(ParallaxRenderer.withAlpha(wt.accentColor, unlocked ? 220 : 100));
            textPaint.setTextSize(10.5f);
            canvas.drawText((unlocked ? "LV " : "LOCKED ") + wt.levelRange, r.centerX(), r.bottom - 5f, textPaint);
        }

        // Selected world levels (10 buttons)
        WorldTheme curTheme = WorldTheme.forWorldId(selectedWorldId);
        for (int i = 0; i < 10; i++) {
            int lvl = selectedWorldId * 10 + i + 1;
            RectF r = levelBtnRects[i];
            boolean unlocked = isLevelUnlocked(lvl);
            int stars = levelStars[lvl];
            LevelConfig cfg = LevelConfig.forLevel(lvl);

            paint.setColor(unlocked ? 0xFF111C38 : 0xFF0B1020);
            canvas.drawRoundRect(r, 16f, 16f, paint);
            strokePaint.setStrokeWidth(unlocked ? 2.2f : 1.4f);
            strokePaint.setColor(unlocked ? curTheme.accentColor : 0x44556688);
            canvas.drawRoundRect(r, 16f, 16f, strokePaint);

            // Top color strip
            if (unlocked) {
                paint.setColor(ParallaxRenderer.withAlpha(curTheme.accentColor, 180));
                tempRect.set(r.left + 12f, r.top + 4f, r.right - 12f, r.top + 8f);
                canvas.drawRoundRect(tempRect, 2f, 2f, paint);
            }

            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(unlocked ? 0xFFFFFFFF : 0xFF5D6B85);
            textPaint.setTextSize(26f);
            canvas.drawText("LV " + lvl, r.centerX(), r.centerY() - 8f, textPaint);

            textPaint.setColor(unlocked ? 0xFFAEC4E8 : 0xFF4D5870);
            textPaint.setTextSize(14f);
            canvas.drawText((int) cfg.targetDistanceMeters + "m", r.centerX(), r.centerY() + 18f, textPaint);

            if (unlocked) {
                textPaint.setColor(stars > 0 ? 0xFFFFD100 : 0xFF3E4D6E);
                textPaint.setTextSize(20f);
                canvas.drawText(formatStars(stars), r.centerX(), r.bottom - 18f, textPaint);
            } else {
                textPaint.setColor(0xFF6B7B99);
                textPaint.setTextSize(16f);
                canvas.drawText("LOCKED", r.centerX(), r.bottom - 18f, textPaint);
            }
        }
    }

    private void drawEndlessView(Canvas canvas, Paint paint, Paint strokePaint, Paint textPaint) {
        for (int i = 0; i < WorldTheme.WORLD_COUNT; i++) {
            WorldTheme wt = WorldTheme.THEMES[i];
            RectF r = worldBtnRects[i];
            boolean unlocked = isWorldUnlocked(i);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(unlocked ? wt.skyBottom : 0xFF0C101E);
            canvas.drawRoundRect(r, 16f, 16f, paint);
            strokePaint.setStrokeWidth(unlocked ? 2.5f : 1.5f);
            strokePaint.setColor(unlocked ? wt.accentColor : 0x44667788);
            canvas.drawRoundRect(r, 16f, 16f, strokePaint);

            // Accent horizon strip
            paint.setColor(ParallaxRenderer.withAlpha(wt.accentColor, unlocked ? 90 : 25));
            tempRect.set(r.left + 8f, r.top + 8f, r.right - 8f, r.top + 40f);
            canvas.drawRoundRect(tempRect, 10f, 10f, paint);

            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(unlocked ? 0xFFFFFFFF : 0xFF6C7A96);
            textPaint.setTextSize(17f);
            canvas.drawText(wt.name, r.centerX(), r.top + 31f, textPaint);

            textPaint.setColor(unlocked ? 0xFFE2EEFF : 0xFF55627A);
            textPaint.setTextSize(13f);
            canvas.drawText("Levels " + wt.levelRange, r.centerX(), r.centerY() + 6f, textPaint);

            textPaint.setColor(ParallaxRenderer.withAlpha(wt.accentColor, unlocked ? 235 : 90));
            textPaint.setTextSize(12.5f);
            canvas.drawText(wt.hazardNote, r.centerX(), r.centerY() + 28f, textPaint);

            tempRect.set(r.left + 16f, r.bottom - 42f, r.right - 16f, r.bottom - 12f);
            paint.setColor(unlocked ? 0xBB091124 : 0xFF141928);
            canvas.drawRoundRect(tempRect, 10f, 10f, paint);
            strokePaint.setStrokeWidth(1.5f);
            strokePaint.setColor(unlocked ? wt.accentColor : 0x44667788);
            canvas.drawRoundRect(tempRect, 10f, 10f, strokePaint);

            textPaint.setColor(unlocked ? 0xFFFFFFFF : 0xFF6B7B99);
            textPaint.setTextSize(13.5f);
            canvas.drawText(unlocked ? "RUN ENDLESS" : "UNLOCK LV " + (i * 10 + 1),
                    tempRect.centerX(), tempRect.centerY() + 5f, textPaint);
        }
    }

    private static String formatStars(int count) {
        if (count >= 3) {
            return "★★★";
        }
        if (count == 2) {
            return "★★☆";
        }
        if (count == 1) {
            return "★☆☆";
        }
        return "☆☆☆";
    }
}
