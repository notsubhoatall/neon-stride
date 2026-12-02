package com.antigravity.neonrunner;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.Locale;

/**
 * Manages unlockable skins, 6 power-up duration upgrades, SharedPreferences persistence,
 * and rendering/touch interaction for the in-game Shop modal.
 */
public class ShopManager {

    public static final int SKIN_CYBER_CYAN = 0;
    public static final int SKIN_CRIMSON_SHADOW = 1;
    public static final int SKIN_SOLAR_GOLD = 2;
    public static final int SKIN_VOID_MATRIX = 3;
    public static final int SKIN_COUNT = 4;

    public static final int TAB_SKINS = 0;
    public static final int TAB_UPGRADES = 1;
    public static final int UPGRADE_COUNT = 6;
    public static final int MAX_LEVEL = 5;

    private static final String KEY_EQUIPPED_SKIN = "equipped_skin";
    private static final String KEY_UNLOCKED_SKINS = "unlocked_skins";
    private static final String[] UPGRADE_KEYS = {
            "upg_shield_lvl",
            "upg_magnet_lvl",
            "upg_overdrive_lvl",
            "upg_slowmo_lvl",
            "upg_jetpack_lvl",
            "upg_doublejump_lvl"
    };

    public static final String[] SKIN_NAMES = {
            "Cyber Cyan",
            "Crimson Shadow",
            "Solar Gold",
            "Void Matrix"
    };

    public static final String[] SKIN_TRAIL_DESC = {
            "Neon Ribbon Trail",
            "Lightning Trail",
            "Fire Particle Trail",
            "Glitch Trail"
    };

    public static final int[] SKIN_COSTS = {0, 100, 250, 500};

    public static final int[] SKIN_ACCENT = {
            0xFF00F5FF,
            0xFFFF2A4B,
            0xFFFFC800,
            0xFF00FF66
    };

    public static final int[] SKIN_BODY = {
            0xFF131B36,
            0xFF1A0810,
            0xFF261A06,
            0xFF06160C
    };

    public static final int[] SKIN_HEAD = {
            0xFF1B274D,
            0xFF2A0C18,
            0xFF3A2709,
            0xFF0A2414
    };

    public static final int[] SKIN_TRAIL_COLOR = {
            0xFFFF2E93,
            0xFFFF3A5E,
            0xFFFF7A00,
            0xFF00FF66
    };

    private static final String[] UPGRADE_NAMES = {
            "Shield",
            "Magnet",
            "2x Overdrive",
            "Slow-Mo",
            "Jetpack Dash",
            "Double Jump"
    };

    private static final String[] UPGRADE_BADGES = {"S", "M", "2X", "SL", "JP", "2J"};

    private static final int[] UPGRADE_COLORS = {
            0xFF00F5FF, // Shield: Cyan
            0xFFFFD100, // Magnet: Gold
            0xFFFF38B8, // 2x Overdrive: Magenta
            0xFF5CE1E6, // Slow-Mo: Ice Blue
            0xFFFF6A00, // Jetpack: Flame Orange
            0xFF39FF14  // Double Jump: Neon Green
    };

    private static final float[] BASE_DURATIONS = {12.0f, 8.0f, 8.0f, 6.0f, 4.0f, 10.0f};
    private static final float[] STEP_DURATIONS = {4.0f, 2.5f, 2.5f, 2.0f, 1.25f, 2.5f};
    private static final int[] UPGRADE_COSTS = {75, 150, 275, 450};

    private final SharedPreferences prefs;
    private int equippedSkin;
    private int unlockedMask;
    private final int[] upgradeLevels = new int[UPGRADE_COUNT];

    private int activeTab = TAB_SKINS;
    private String feedbackMsg = "";
    private int feedbackColor = 0xFF00F5FF;
    private float feedbackTimer = 0f;

    private final RectF panelRect = new RectF();
    private final RectF closeBtnRect = new RectF();
    private final RectF tabSkinsRect = new RectF();
    private final RectF tabUpgradesRect = new RectF();
    private final RectF[] skinCardRects = new RectF[SKIN_COUNT];
    private final RectF[] upgradeCardRects = new RectF[UPGRADE_COUNT];
    private final RectF tempRect = new RectF();
    private final Path tempPath = new Path();

    public ShopManager(SharedPreferences prefs) {
        this.prefs = prefs;
        for (int i = 0; i < SKIN_COUNT; i++) {
            skinCardRects[i] = new RectF();
        }
        for (int i = 0; i < UPGRADE_COUNT; i++) {
            upgradeCardRects[i] = new RectF();
            upgradeLevels[i] = clampLevel(prefs.getInt(UPGRADE_KEYS[i], 1));
        }

        unlockedMask = prefs.getInt(KEY_UNLOCKED_SKINS, 1) | 1;
        equippedSkin = prefs.getInt(KEY_EQUIPPED_SKIN, SKIN_CYBER_CYAN);
        if (equippedSkin < 0 || equippedSkin >= SKIN_COUNT || !isSkinUnlocked(equippedSkin)) {
            equippedSkin = SKIN_CYBER_CYAN;
        }
    }

    private static int clampLevel(int lvl) {
        return Math.max(1, Math.min(MAX_LEVEL, lvl));
    }

    public int getEquippedSkin() {
        return equippedSkin;
    }

    public boolean isSkinUnlocked(int idx) {
        return idx >= 0 && idx < SKIN_COUNT && ((unlockedMask & (1 << idx)) != 0);
    }

    public float getShieldDuration() {
        return getDuration(0);
    }

    public float getMagnetDuration() {
        return getDuration(1);
    }

    public float getOverdriveDuration() {
        return getDuration(2);
    }

    public float getSlowMoDuration() {
        return getDuration(3);
    }

    public float getJetpackDuration() {
        return getDuration(4);
    }

    public float getDoubleJumpDuration() {
        return getDuration(5);
    }

    private float getDuration(int idx) {
        return BASE_DURATIONS[idx] + (upgradeLevels[idx] - 1) * STEP_DURATIONS[idx];
    }

    public void update(float dt) {
        if (feedbackTimer > 0f) {
            feedbackTimer = Math.max(0f, feedbackTimer - dt);
        }
    }

    public void layout(float vw, float vh) {
        float pw = Math.min(vw - 44f, 880f);
        float ph = Math.min(vh - 36f, 560f);
        float left = (vw - pw) * 0.5f;
        float top = (vh - ph) * 0.5f;
        panelRect.set(left, top, left + pw, top + ph);

        closeBtnRect.set(panelRect.right - 108f, panelRect.top + 18f, panelRect.right - 20f, panelRect.top + 62f);

        float tabW = 190f;
        float tabY = panelRect.top + 76f;
        tabSkinsRect.set(panelRect.left + 26f, tabY, panelRect.left + 26f + tabW, tabY + 42f);
        tabUpgradesRect.set(tabSkinsRect.right + 14f, tabY, tabSkinsRect.right + 14f + tabW, tabY + 42f);

        float contentTop = tabY + 56f;
        float contentBot = panelRect.bottom - 44f;
        float gridW = pw - 52f;
        float gridH = contentBot - contentTop;
        float gap = 14f;

        // 2x2 grid for Skins
        float sW = (gridW - gap) * 0.5f;
        float sH = (gridH - gap) * 0.5f;
        for (int i = 0; i < SKIN_COUNT; i++) {
            int col = i % 2;
            int row = i / 2;
            float cl = panelRect.left + 26f + col * (sW + gap);
            float ct = contentTop + row * (sH + gap);
            skinCardRects[i].set(cl, ct, cl + sW, ct + sH);
        }

        // 2x3 grid for 6 Power-Up Upgrades
        float uW = (gridW - gap) * 0.5f;
        float uH = (gridH - gap * 2f) / 3f;
        for (int i = 0; i < UPGRADE_COUNT; i++) {
            int col = i % 2;
            int row = i / 2;
            float ul = panelRect.left + 26f + col * (uW + gap);
            float ut = contentTop + row * (uH + gap);
            upgradeCardRects[i].set(ul, ut, ul + uW, ut + uH);
        }
    }

    /**
     * Handles touch inside the Shop modal.
     * Returns: 0 = consumed, 1 = close requested, 2 = purchase/equip sound cue.
     */
    public int handleTouch(float vx, float vy, int[] diamondBankRef) {
        if (!panelRect.contains(vx, vy) || closeBtnRect.contains(vx, vy)) {
            return 1;
        }
        if (tabSkinsRect.contains(vx, vy)) {
            activeTab = TAB_SKINS;
            return 0;
        }
        if (tabUpgradesRect.contains(vx, vy)) {
            activeTab = TAB_UPGRADES;
            return 0;
        }

        if (activeTab == TAB_SKINS) {
            for (int i = 0; i < SKIN_COUNT; i++) {
                if (skinCardRects[i].contains(vx, vy)) {
                    return handleSkinTap(i, diamondBankRef);
                }
            }
        } else {
            for (int i = 0; i < UPGRADE_COUNT; i++) {
                if (upgradeCardRects[i].contains(vx, vy)) {
                    return handleUpgradeTap(i, diamondBankRef);
                }
            }
        }
        return 0;
    }

    private int handleSkinTap(int idx, int[] diamondBankRef) {
        if (isSkinUnlocked(idx)) {
            equippedSkin = idx;
            prefs.edit().putInt(KEY_EQUIPPED_SKIN, equippedSkin).apply();
            setFeedback("Equipped " + SKIN_NAMES[idx], SKIN_ACCENT[idx]);
            return 2;
        }
        int cost = SKIN_COSTS[idx];
        if (diamondBankRef[0] >= cost) {
            diamondBankRef[0] -= cost;
            unlockedMask |= (1 << idx);
            equippedSkin = idx;
            prefs.edit()
                    .putInt("total_shards", diamondBankRef[0])
                    .putInt(KEY_UNLOCKED_SKINS, unlockedMask)
                    .putInt(KEY_EQUIPPED_SKIN, equippedSkin)
                    .apply();
            setFeedback("Unlocked " + SKIN_NAMES[idx] + "!", SKIN_ACCENT[idx]);
            return 2;
        }
        setFeedback("Need " + (cost - diamondBankRef[0]) + " more diamonds!", 0xFFFF4466);
        return 0;
    }

    private int handleUpgradeTap(int idx, int[] diamondBankRef) {
        int curLvl = upgradeLevels[idx];
        if (curLvl >= MAX_LEVEL) {
            setFeedback(UPGRADE_NAMES[idx] + " is already MAX!", 0xFFFFD100);
            return 0;
        }
        int cost = UPGRADE_COSTS[curLvl - 1];
        if (diamondBankRef[0] < cost) {
            setFeedback("Need " + (cost - diamondBankRef[0]) + " more diamonds!", 0xFFFF4466);
            return 0;
        }
        diamondBankRef[0] -= cost;
        upgradeLevels[idx] = curLvl + 1;
        prefs.edit()
                .putInt(UPGRADE_KEYS[idx], upgradeLevels[idx])
                .putInt("total_shards", diamondBankRef[0])
                .apply();
        setFeedback(UPGRADE_NAMES[idx] + " upgraded to Lv " + upgradeLevels[idx] + "!", UPGRADE_COLORS[idx]);
        return 2;
    }

    private void setFeedback(String msg, int color) {
        feedbackMsg = msg;
        feedbackColor = color;
        feedbackTimer = 2.0f;
    }

    public void draw(Canvas canvas, float vw, float vh, int diamondBank, Paint paint, Paint strokePaint, Paint textPaint) {
        layout(vw, vh);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xCC040712);
        canvas.drawRect(0f, 0f, vw, vh, paint);

        paint.setColor(0xEE0B1226);
        canvas.drawRoundRect(panelRect, 22f, 22f, paint);
        strokePaint.setStrokeWidth(3f);
        strokePaint.setColor(0xFF00F5FF);
        canvas.drawRoundRect(panelRect, 22f, 22f, strokePaint);

        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(30f);
        canvas.drawText("NEON SHOP", panelRect.left + 26f, panelRect.top + 50f, textPaint);

        float bankRight = closeBtnRect.left - 16f;
        tempRect.set(bankRight - 170f, panelRect.top + 18f, bankRight, panelRect.top + 62f);
        paint.setColor(0xFF131D3B);
        canvas.drawRoundRect(tempRect, 14f, 14f, paint);
        strokePaint.setStrokeWidth(2f);
        strokePaint.setColor(0xFFFFD100);
        canvas.drawRoundRect(tempRect, 14f, 14f, strokePaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(0xFFFFD100);
        textPaint.setTextSize(22f);
        canvas.drawText("◆ " + diamondBank, tempRect.centerX(), tempRect.centerY() + 8f, textPaint);

        paint.setColor(0xFF261124);
        canvas.drawRoundRect(closeBtnRect, 14f, 14f, paint);
        strokePaint.setColor(0xFFFF3864);
        canvas.drawRoundRect(closeBtnRect, 14f, 14f, strokePaint);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(20f);
        canvas.drawText("CLOSE", closeBtnRect.centerX(), closeBtnRect.centerY() + 7f, textPaint);

        drawTabButton(canvas, tabSkinsRect, "SKINS", activeTab == TAB_SKINS, 0xFF00F5FF, paint, strokePaint, textPaint);
        drawTabButton(canvas, tabUpgradesRect, "UPGRADES (6)", activeTab == TAB_UPGRADES, 0xFFFFD100, paint, strokePaint, textPaint);

        if (activeTab == TAB_SKINS) {
            drawSkinsTab(canvas, diamondBank, paint, strokePaint, textPaint);
        } else {
            drawUpgradesTab(canvas, diamondBank, paint, strokePaint, textPaint);
        }

        textPaint.setTextAlign(Paint.Align.CENTER);
        if (feedbackTimer > 0f) {
            textPaint.setColor(ParallaxRenderer.withAlpha(feedbackColor, (int) Math.min(255, feedbackTimer * 255)));
            textPaint.setTextSize(19f);
            canvas.drawText(feedbackMsg, panelRect.centerX(), panelRect.bottom - 14f, textPaint);
        } else {
            textPaint.setColor(0xFF8FA7CC);
            textPaint.setTextSize(15f);
            canvas.drawText("Tap any card to equip/unlock skins or upgrade power-up durations",
                    panelRect.centerX(), panelRect.bottom - 14f, textPaint);
        }
    }

    private void drawTabButton(
            Canvas canvas, RectF rect, String label, boolean active, int col,
            Paint paint, Paint strokePaint, Paint textPaint
    ) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(active ? ParallaxRenderer.withAlpha(col, 55) : 0xFF0F1830);
        canvas.drawRoundRect(rect, 12f, 12f, paint);
        strokePaint.setStrokeWidth(active ? 2.8f : 1.5f);
        strokePaint.setColor(active ? col : 0x557788AA);
        canvas.drawRoundRect(rect, 12f, 12f, strokePaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(active ? 0xFFFFFFFF : 0xFFA2B6D8);
        textPaint.setTextSize(18f);
        canvas.drawText(label, rect.centerX(), rect.centerY() + 6f, textPaint);
    }

    private void drawSkinsTab(Canvas canvas, int diamondBank, Paint paint, Paint strokePaint, Paint textPaint) {
        for (int i = 0; i < SKIN_COUNT; i++) {
            RectF r = skinCardRects[i];
            boolean unlocked = isSkinUnlocked(i);
            boolean equipped = (equippedSkin == i);
            int accent = SKIN_ACCENT[i];

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(equipped ? ParallaxRenderer.withAlpha(accent, 34) : 0xFF101933);
            canvas.drawRoundRect(r, 16f, 16f, paint);

            strokePaint.setStrokeWidth(equipped ? 3f : 1.8f);
            strokePaint.setColor(equipped ? accent : (unlocked ? 0x88FFFFFF : 0x557788AA));
            canvas.drawRoundRect(r, 16f, 16f, strokePaint);

            float cx = r.left + 44f;
            float cy = r.centerY();
            paint.setColor(SKIN_BODY[i]);
            canvas.drawCircle(cx, cy, 26f, paint);
            strokePaint.setStrokeWidth(2.5f);
            strokePaint.setColor(accent);
            canvas.drawCircle(cx, cy, 26f, strokePaint);

            drawMiniTrailPreview(canvas, i, cx - 22f, cy + 4f, strokePaint, paint);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFFFFF);
            canvas.drawRoundRect(cx - 2f, cy - 10f, cx + 16f, cy - 2f, 3f, 3f, paint);

            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setColor(0xFFFFFFFF);
            textPaint.setTextSize(21f);
            canvas.drawText(SKIN_NAMES[i], r.left + 84f, r.centerY() - 6f, textPaint);

            textPaint.setColor(SKIN_TRAIL_COLOR[i]);
            textPaint.setTextSize(15f);
            canvas.drawText(SKIN_TRAIL_DESC[i], r.left + 84f, r.centerY() + 18f, textPaint);

            tempRect.set(r.right - 118f, r.centerY() - 18f, r.right - 14f, r.centerY() + 18f);
            if (equipped) {
                paint.setColor(ParallaxRenderer.withAlpha(accent, 65));
                canvas.drawRoundRect(tempRect, 12f, 12f, paint);
                strokePaint.setStrokeWidth(2f);
                strokePaint.setColor(accent);
                canvas.drawRoundRect(tempRect, 12f, 12f, strokePaint);
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setColor(0xFFFFFFFF);
                textPaint.setTextSize(15f);
                canvas.drawText("EQUIPPED", tempRect.centerX(), tempRect.centerY() + 5f, textPaint);
            } else if (unlocked) {
                paint.setColor(0xFF19274D);
                canvas.drawRoundRect(tempRect, 12f, 12f, paint);
                strokePaint.setStrokeWidth(1.8f);
                strokePaint.setColor(0xAAFFFFFF);
                canvas.drawRoundRect(tempRect, 12f, 12f, strokePaint);
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setColor(0xFFFFFFFF);
                textPaint.setTextSize(15f);
                canvas.drawText("EQUIP", tempRect.centerX(), tempRect.centerY() + 5f, textPaint);
            } else {
                int cost = SKIN_COSTS[i];
                boolean afford = diamondBank >= cost;
                paint.setColor(afford ? 0xFF28200D : 0xFF251018);
                canvas.drawRoundRect(tempRect, 12f, 12f, paint);
                strokePaint.setStrokeWidth(1.8f);
                strokePaint.setColor(afford ? 0xFFFFD100 : 0x88FF4466);
                canvas.drawRoundRect(tempRect, 12f, 12f, strokePaint);
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setColor(afford ? 0xFFFFD100 : 0xFFFF7788);
                textPaint.setTextSize(16f);
                canvas.drawText("◆ " + cost, tempRect.centerX(), tempRect.centerY() + 6f, textPaint);
            }
        }
    }

    private void drawMiniTrailPreview(Canvas canvas, int skinIdx, float x, float y, Paint strokePaint, Paint paint) {
        strokePaint.setStrokeWidth(3f);
        strokePaint.setColor(SKIN_TRAIL_COLOR[skinIdx]);
        if (skinIdx == SKIN_CRIMSON_SHADOW) {
            tempPath.reset();
            tempPath.moveTo(x - 16f, y + 4f);
            tempPath.lineTo(x - 8f, y - 5f);
            tempPath.lineTo(x - 2f, y + 6f);
            tempPath.lineTo(x + 8f, y);
            canvas.drawPath(tempPath, strokePaint);
        } else if (skinIdx == SKIN_SOLAR_GOLD) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFF7A00);
            canvas.drawCircle(x - 12f, y + 2f, 5f, paint);
            paint.setColor(0xFFFFD100);
            canvas.drawCircle(x - 3f, y - 2f, 6f, paint);
        } else if (skinIdx == SKIN_VOID_MATRIX) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF00FF66);
            canvas.drawRect(x - 16f, y - 4f, x - 6f, y + 1f, paint);
            canvas.drawRect(x - 10f, y + 3f, x + 2f, y + 8f, paint);
        } else {
            canvas.drawLine(x - 16f, y + 3f, x + 6f, y, strokePaint);
        }
    }

    private void drawUpgradesTab(Canvas canvas, int diamondBank, Paint paint, Paint strokePaint, Paint textPaint) {
        for (int i = 0; i < UPGRADE_COUNT; i++) {
            RectF r = upgradeCardRects[i];
            int col = UPGRADE_COLORS[i];
            int lvl = upgradeLevels[i];
            float dur = getDuration(i);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF101933);
            canvas.drawRoundRect(r, 14f, 14f, paint);
            strokePaint.setStrokeWidth(2f);
            strokePaint.setColor(ParallaxRenderer.withAlpha(col, 145));
            canvas.drawRoundRect(r, 14f, 14f, strokePaint);

            float ox = r.left + 36f;
            float oy = r.centerY();
            paint.setColor(ParallaxRenderer.withAlpha(col, 45));
            canvas.drawCircle(ox, oy, 23f, paint);
            paint.setColor(0xFF0B1226);
            canvas.drawCircle(ox, oy, 18f, paint);
            strokePaint.setStrokeWidth(2.5f);
            strokePaint.setColor(col);
            canvas.drawCircle(ox, oy, 18f, strokePaint);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(0xFFFFFFFF);
            textPaint.setTextSize(15f);
            canvas.drawText(UPGRADE_BADGES[i], ox, oy + 5f, textPaint);

            String durLabel = (lvl >= MAX_LEVEL)
                    ? String.format(Locale.US, "Lv %d  •  %.1fs", lvl, dur)
                    : String.format(Locale.US, "Lv %d  •  %.1fs → %.1fs", lvl, dur, dur + STEP_DURATIONS[i]);

            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setColor(0xFFFFFFFF);
            textPaint.setTextSize(18f);
            canvas.drawText(UPGRADE_NAMES[i], r.left + 68f, oy - 11f, textPaint);

            textPaint.setColor(col);
            textPaint.setTextSize(14f);
            canvas.drawText(durLabel, r.left + 68f, oy + 8f, textPaint);

            // 5 level pips
            float pipX = r.left + 68f;
            float pipY = oy + 17f;
            for (int p = 0; p < MAX_LEVEL; p++) {
                paint.setColor(p < lvl ? col : 0xFF243152);
                canvas.drawRoundRect(pipX + p * 26f, pipY, pipX + p * 26f + 20f, pipY + 6f, 2.5f, 2.5f, paint);
            }

            // Upgrade cost pill on right
            tempRect.set(r.right - 104f, oy - 19f, r.right - 12f, oy + 19f);
            if (lvl >= MAX_LEVEL) {
                paint.setColor(0xFF1A2544);
                canvas.drawRoundRect(tempRect, 11f, 11f, paint);
                strokePaint.setStrokeWidth(1.8f);
                strokePaint.setColor(col);
                canvas.drawRoundRect(tempRect, 11f, 11f, strokePaint);
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setColor(col);
                textPaint.setTextSize(14f);
                canvas.drawText("MAX", tempRect.centerX(), tempRect.centerY() + 5f, textPaint);
            } else {
                int cost = UPGRADE_COSTS[lvl - 1];
                boolean afford = diamondBank >= cost;
                paint.setColor(afford ? 0xFF28200D : 0xFF251018);
                canvas.drawRoundRect(tempRect, 11f, 11f, paint);
                strokePaint.setStrokeWidth(1.8f);
                strokePaint.setColor(afford ? 0xFFFFD100 : 0x88FF4466);
                canvas.drawRoundRect(tempRect, 11f, 11f, strokePaint);
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setColor(afford ? 0xFFFFD100 : 0xFFFF7788);
                textPaint.setTextSize(15f);
                canvas.drawText("◆ " + cost, tempRect.centerX(), tempRect.centerY() + 5f, textPaint);
            }
        }
    }
}
