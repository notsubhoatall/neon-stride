package com.antigravity.neonrunner;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.antigravity.neonrunner.GameEntities.Obstacle;

/**
 * Renders all standard and world-signature obstacles, falling boulder warnings,
 * phasing ghost blocks, glitch RGB offsets, and the level Finish Portal.
 */
public final class ObstacleRenderer {

    private static final DashPathEffect GHOST_DASH = new DashPathEffect(new float[]{10f, 8f}, 0f);

    private ObstacleRenderer() {
    }

    public static void drawObstacle(
            Canvas canvas,
            Obstacle o,
            float groundY,
            float stateTimer,
            WorldTheme theme,
            boolean glitchPulseActive,
            Paint paint,
            Paint strokePaint,
            Paint textPaint,
            Path tempPath,
            RectF tempRect
    ) {
        int accent = theme.accentColor;

        switch (o.kind) {
            case GameEntities.OBS_SPIKE:
            case GameEntities.OBS_ROCK_SPIKE:
            case GameEntities.OBS_CORAL_SPIKE:
            case GameEntities.OBS_TOMBSTONE: {
                drawPointedHazard(canvas, o, accent, paint, strokePaint, tempPath, tempRect);
                break;
            }
            case GameEntities.OBS_TALL_BARRIER: {
                tempRect.set(o.x, o.y, o.x + o.width, o.y + o.height);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF1F0D2B);
                canvas.drawRoundRect(tempRect, 8f, 8f, paint);
                strokePaint.setStrokeWidth(3f);
                strokePaint.setColor(0xFFFF3864);
                canvas.drawRoundRect(tempRect, 8f, 8f, strokePaint);
                paint.setColor(0x88FF3864);
                for (float by = o.y + 16f; by < o.y + o.height - 14f; by += 22f) {
                    canvas.drawRect(o.x + 6f, by, o.x + o.width - 6f, by + 8f, paint);
                }
                paint.setColor(0xFFFFFFFF);
                canvas.drawCircle(o.x + o.width * 0.5f, o.y + 8f, 4f, paint);
                break;
            }
            case GameEntities.OBS_HOVER_DRONE: {
                float cx = o.x + o.width * 0.5f;
                float cy = o.y + o.height * 0.5f;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x28FF2E63);
                canvas.drawRect(o.x + 8f, o.y + o.height, o.x + o.width - 8f, o.y + o.height + 12f, paint);
                tempRect.set(o.x, o.y + 6f, o.x + o.width, o.y + o.height - 4f);
                paint.setColor(0xFF1A102E);
                canvas.drawRoundRect(tempRect, 14f, 14f, paint);
                strokePaint.setStrokeWidth(3f);
                strokePaint.setColor(0xFFFF2E63);
                canvas.drawRoundRect(tempRect, 14f, 14f, strokePaint);
                float eyePulse = 5f + 2f * (float) Math.sin(stateTimer * 12f);
                paint.setColor(0xFFFF88AA);
                canvas.drawCircle(cx - o.width * 0.18f, cy + 1f, eyePulse, paint);
                paint.setColor(0xFFFFFFFF);
                canvas.drawCircle(cx - o.width * 0.18f, cy + 1f, 3f, paint);
                break;
            }
            case GameEntities.OBS_PLATFORM: {
                tempRect.set(o.x, o.y, o.x + o.width, o.y + o.height);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF0F203D);
                canvas.drawRoundRect(tempRect, 7f, 7f, paint);
                strokePaint.setStrokeWidth(2.5f);
                strokePaint.setColor(accent);
                canvas.drawRoundRect(tempRect, 7f, 7f, strokePaint);
                paint.setColor(0xFFFFFFFF);
                canvas.drawRect(o.x + 6f, o.y + 2f, o.x + o.width - 6f, o.y + 5f, paint);
                paint.setColor(ParallaxRenderer.withAlpha(accent, 42));
                canvas.drawRect(o.x + 14f, o.y + o.height, o.x + 20f, groundY, paint);
                canvas.drawRect(o.x + o.width - 20f, o.y + o.height, o.x + o.width - 14f, groundY, paint);
                break;
            }
            case GameEntities.OBS_PULSE_ORB: {
                float cx = o.x + o.width * 0.5f;
                float cy = o.y + o.height * 0.5f;
                float r = o.width * 0.5f;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x44FF2E63);
                canvas.drawCircle(cx, cy, r * 1.35f, paint);
                paint.setColor(0xFF2B0B2A);
                canvas.drawCircle(cx, cy, r, paint);
                strokePaint.setStrokeWidth(3f);
                strokePaint.setColor(0xFFFF2E63);
                canvas.drawCircle(cx, cy, r, strokePaint);
                paint.setColor(0xFFFFFFFF);
                canvas.drawCircle(cx, cy, r * 0.35f, paint);
                break;
            }
            case GameEntities.OBS_HANGING_VINE: {
                // Jungle hanging vine from top canopy down to slide-clearance height
                float cx = o.x + o.width * 0.5f;
                float bot = o.y + o.height;
                strokePaint.setStrokeWidth(10f);
                strokePaint.setColor(0xFF1D5E2A);
                canvas.drawLine(cx, o.y, cx, bot - 8f, strokePaint);
                strokePaint.setStrokeWidth(4f);
                strokePaint.setColor(0xFF4BFF7A);
                canvas.drawLine(cx, o.y, cx, bot - 8f, strokePaint);

                paint.setStyle(Paint.Style.FILL);
                for (float ly = o.y + 45f; ly < bot - 20f; ly += 48f) {
                    paint.setColor(0xFF28823B);
                    canvas.drawOval(cx - 22f, ly - 8f, cx - 2f, ly + 8f, paint);
                    canvas.drawOval(cx + 2f, ly + 8f, cx + 22f, ly + 24f, paint);
                }
                // Danger thorns tip at bottom so clearance line is super obvious
                paint.setColor(0xFF9BFF3F);
                canvas.drawCircle(cx, bot - 10f, 12f, paint);
                strokePaint.setStrokeWidth(2.5f);
                strokePaint.setColor(0xFFFF4D6D);
                canvas.drawCircle(cx, bot - 10f, 14f, strokePaint);
                break;
            }
            case GameEntities.OBS_ROLLING_LOG: {
                float cx = o.x + o.width * 0.5f;
                float cy = o.y + o.height * 0.5f;
                float r = o.width * 0.5f;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF4E2A14);
                canvas.drawCircle(cx, cy, r, paint);
                strokePaint.setStrokeWidth(3.5f);
                strokePaint.setColor(0xFF9C5E32);
                canvas.drawCircle(cx, cy, r, strokePaint);
                // Inner rotating bark rings
                canvas.save();
                canvas.rotate((float) Math.toDegrees(-o.phase), cx, cy);
                strokePaint.setStrokeWidth(2.5f);
                strokePaint.setColor(0xFFD69A64);
                canvas.drawLine(cx - r * 0.65f, cy, cx + r * 0.65f, cy, strokePaint);
                canvas.drawLine(cx, cy - r * 0.65f, cx, cy + r * 0.65f, strokePaint);
                paint.setColor(0xFF39FF6F);
                canvas.drawCircle(cx, cy - r * 0.72f, 4.5f, paint);
                canvas.restore();
                break;
            }
            case GameEntities.OBS_CACTUS: {
                float cx = o.x + o.width * 0.5f;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF1D7A39);
                tempRect.set(cx - 10f, o.y, cx + 10f, o.y + o.height);
                canvas.drawRoundRect(tempRect, 9f, 9f, paint);
                // Left & right cactus arms
                tempRect.set(o.x, o.y + 22f, cx - 8f, o.y + 44f);
                canvas.drawRoundRect(tempRect, 6f, 6f, paint);
                tempRect.set(cx + 8f, o.y + 14f, o.x + o.width, o.y + 38f);
                canvas.drawRoundRect(tempRect, 6f, 6f, paint);
                strokePaint.setStrokeWidth(2.2f);
                strokePaint.setColor(0xFF6AFF8B);
                canvas.drawRoundRect(cx - 10f, o.y, cx + 10f, o.y + o.height, 9f, 9f, strokePaint);
                break;
            }
            case GameEntities.OBS_QUICKSAND: {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF7D4918);
                tempRect.set(o.x, o.y, o.x + o.width, o.y + o.height);
                canvas.drawRoundRect(tempRect, 10f, 10f, paint);
                strokePaint.setStrokeWidth(2.2f);
                strokePaint.setColor(0xFFFFC14D);
                canvas.drawRoundRect(tempRect, 10f, 10f, strokePaint);
                // Swirling ripples
                float shift = (stateTimer * 40f) % 32f;
                paint.setColor(0xAAFFAE38);
                for (float rx = o.x + 14f + shift * 0.4f; rx < o.x + o.width - 26f; rx += 32f) {
                    canvas.drawOval(rx, o.y + 4f, rx + 20f, o.y + 12f, paint);
                }
                break;
            }
            case GameEntities.OBS_FALLING_BOULDER: {
                float cx = o.x + o.width * 0.5f;
                if (o.timer > 0f) {
                    // Steady low-frequency warning indicator at top of screen above drop X
                    float pulse = 0.5f + 0.5f * (float) Math.sin(stateTimer * 6f);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(ParallaxRenderer.withAlpha(0xFFD93838, (int) (185 + 45 * pulse)));
                    canvas.drawCircle(cx, 44f, 18f, paint);
                    strokePaint.setStrokeWidth(2f);
                    strokePaint.setColor(0x33FF4444);
                    canvas.drawLine(cx, 66f, cx, groundY, strokePaint);
                    textPaint.setTextAlign(Paint.Align.CENTER);
                    textPaint.setColor(0xFFFFFFFF);
                    textPaint.setTextSize(22f);
                    canvas.drawText("!", cx, 52f, textPaint);
                }
                float cy = o.y + o.height * 0.5f;
                float r = o.width * 0.5f;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF475366);
                canvas.drawCircle(cx, cy, r, paint);
                strokePaint.setStrokeWidth(3f);
                strokePaint.setColor(0xFFA6C8FF);
                canvas.drawCircle(cx, cy, r, strokePaint);
                paint.setColor(0xFF6B7B94);
                canvas.drawCircle(cx - 7f, cy - 6f, r * 0.35f, paint);
                break;
            }
            case GameEntities.OBS_ICE_PATCH: {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xCC99EEFF);
                tempRect.set(o.x, o.y, o.x + o.width, o.y + o.height);
                canvas.drawRoundRect(tempRect, 8f, 8f, paint);
                strokePaint.setStrokeWidth(2.2f);
                strokePaint.setColor(0xFFFFFFFF);
                canvas.drawRoundRect(tempRect, 8f, 8f, strokePaint);
                paint.setColor(0xAAFFFFFF);
                canvas.drawRect(o.x + 18f, o.y + 3f, o.x + o.width * 0.45f, o.y + 6f, paint);
                canvas.drawRect(o.x + o.width * 0.58f, o.y + 5f, o.x + o.width - 18f, o.y + 8f, paint);
                break;
            }
            case GameEntities.OBS_SNOWBALL: {
                float cx = o.x + o.width * 0.5f;
                float cy = o.y + o.height * 0.5f;
                float r = o.width * 0.5f;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFE6FAFF);
                canvas.drawCircle(cx, cy, r, paint);
                strokePaint.setStrokeWidth(3f);
                strokePaint.setColor(0xFF72D6FF);
                canvas.drawCircle(cx, cy, r, strokePaint);
                canvas.save();
                canvas.rotate((float) Math.toDegrees(-o.phase), cx, cy);
                paint.setColor(0xFFAEEBFF);
                canvas.drawCircle(cx - 9f, cy - 7f, 6f, paint);
                canvas.drawCircle(cx + 10f, cy + 8f, 5f, paint);
                canvas.restore();
                break;
            }
            case GameEntities.OBS_LEAPING_SHARK: {
                float cx = o.x + o.width * 0.5f;
                float cy = o.y + o.height * 0.5f;
                canvas.save();
                float tilt = Math.max(-35f, Math.min(35f, o.vy * 0.04f));
                canvas.rotate(tilt, cx, cy);
                // Shark body
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF1A5A7A);
                tempRect.set(o.x, o.y + 8f, o.x + o.width, o.y + o.height - 4f);
                canvas.drawOval(tempRect, paint);
                // Dorsal fin
                tempPath.reset();
                tempPath.moveTo(cx - 6f, o.y + 10f);
                tempPath.lineTo(cx + 6f, o.y - 10f);
                tempPath.lineTo(cx + 14f, o.y + 10f);
                tempPath.close();
                canvas.drawPath(tempPath, paint);
                strokePaint.setStrokeWidth(2.5f);
                strokePaint.setColor(0xFF52FFEE);
                canvas.drawOval(tempRect, strokePaint);
                // Glowing eye
                paint.setColor(0xFFFF3864);
                canvas.drawCircle(o.x + 16f, cy, 4f, paint);
                canvas.restore();
                break;
            }
            case GameEntities.OBS_HOVER_CAR: {
                // Sleek driving cyberpunk hover-car (roof is landable!)
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x3300F5FF);
                canvas.drawRect(o.x + 12f, o.y + o.height, o.x + o.width - 12f, groundY, paint);
                tempRect.set(o.x, o.y + 12f, o.x + o.width, o.y + o.height);
                paint.setColor(0xFF161D3B);
                canvas.drawRoundRect(tempRect, 14f, 14f, paint);
                // Cabin canopy
                tempRect.set(o.x + 24f, o.y, o.x + o.width - 24f, o.y + 24f);
                paint.setColor(0xFF203A6E);
                canvas.drawRoundRect(tempRect, 10f, 10f, paint);
                strokePaint.setStrokeWidth(2.8f);
                strokePaint.setColor(0xFF00F5FF);
                canvas.drawRoundRect(o.x, o.y + 12f, o.x + o.width, o.y + o.height, 14f, 14f, strokePaint);
                // Roof neon landing strip
                paint.setColor(0xFFFFFFFF);
                canvas.drawRect(o.x + 30f, o.y + 1f, o.x + o.width - 30f, o.y + 5f, paint);
                // Front headlight + rear thruster
                paint.setColor(0xFFFFE047);
                canvas.drawCircle(o.x + 10f, o.y + 34f, 6f, paint);
                paint.setColor(0xFFFF2E93);
                canvas.drawCircle(o.x + o.width - 6f, o.y + 34f, 7f, paint);
                break;
            }
            case GameEntities.OBS_TUMBLEWEED: {
                float cx = o.x + o.width * 0.5f;
                float cy = o.y + o.height * 0.5f;
                float r = o.width * 0.5f;
                canvas.save();
                canvas.rotate((float) Math.toDegrees(-o.phase * 1.4f), cx, cy);
                strokePaint.setStrokeWidth(3f);
                strokePaint.setColor(0xFFB5783A);
                canvas.drawCircle(cx, cy, r - 2f, strokePaint);
                canvas.drawCircle(cx, cy, r * 0.55f, strokePaint);
                canvas.drawLine(cx - r, cy, cx + r, cy, strokePaint);
                canvas.drawLine(cx, cy - r, cx, cy + r, strokePaint);
                canvas.restore();
                break;
            }
            case GameEntities.OBS_TRAIN_CAR: {
                // Long Wild West train car (roof is landable!)
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF4D1E14);
                tempRect.set(o.x, o.y, o.x + o.width, o.y + o.height - 16f);
                canvas.drawRoundRect(tempRect, 8f, 8f, paint);
                strokePaint.setStrokeWidth(3f);
                strokePaint.setColor(0xFFFFAE42);
                canvas.drawRoundRect(tempRect, 8f, 8f, strokePaint);
                // Roof highlight rail
                paint.setColor(0xFFFFD166);
                canvas.drawRect(o.x + 6f, o.y + 2f, o.x + o.width - 6f, o.y + 7f, paint);
                // Wooden vertical ribs
                paint.setColor(0x44FFAE42);
                for (float rx = o.x + 28f; rx < o.x + o.width - 24f; rx += 42f) {
                    canvas.drawRect(rx, o.y + 12f, rx + 5f, o.y + o.height - 20f, paint);
                }
                // Iron wheels
                paint.setColor(0xFF1A1A22);
                float wy = o.y + o.height - 12f;
                canvas.drawCircle(o.x + 36f, wy, 12f, paint);
                canvas.drawCircle(o.x + 76f, wy, 12f, paint);
                canvas.drawCircle(o.x + o.width - 76f, wy, 12f, paint);
                canvas.drawCircle(o.x + o.width - 36f, wy, 12f, paint);
                strokePaint.setStrokeWidth(2f);
                strokePaint.setColor(0xFF99A3B5);
                canvas.drawCircle(o.x + 36f, wy, 12f, strokePaint);
                canvas.drawCircle(o.x + o.width - 36f, wy, 12f, strokePaint);
                break;
            }
            case GameEntities.OBS_GHOST_BLOCK: {
                float cx = o.x + o.width * 0.5f;
                float cy = o.y + o.height * 0.5f;
                boolean solid = o.solid;
                float wave = 0.5f + 0.5f * (float) Math.sin(o.phase);
                tempRect.set(o.x, o.y, o.x + o.width, o.y + o.height);
                if (solid) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(ParallaxRenderer.withAlpha(0xFF3B186E, (int) (130 + 85 * wave)));
                    canvas.drawRoundRect(tempRect, 14f, 14f, paint);
                    strokePaint.setStrokeWidth(3.2f);
                    strokePaint.setColor(ParallaxRenderer.withAlpha(0xFFC794FF, (int) (170 + 75 * wave)));
                    canvas.drawRoundRect(tempRect, 14f, 14f, strokePaint);
                    paint.setColor(0xFFEBD9FF);
                    canvas.drawCircle(cx - 10f, cy - 6f, 4.5f, paint);
                    canvas.drawCircle(cx + 10f, cy - 6f, 4.5f, paint);
                } else {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(0x22A96BFF);
                    canvas.drawRoundRect(tempRect, 14f, 14f, paint);
                    strokePaint.setPathEffect(GHOST_DASH);
                    strokePaint.setStrokeWidth(2.2f);
                    strokePaint.setColor(0x77A96BFF);
                    canvas.drawRoundRect(tempRect, 14f, 14f, strokePaint);
                    strokePaint.setPathEffect(null);
                }
                break;
            }
            case GameEntities.OBS_GLITCH_BLOCK: {
                // Localized RGB chromatic-aberration offset on the Glitch Block only
                float rgbShift = glitchPulseActive ? 7.5f : 4.5f;
                float yShift = glitchPulseActive ? 3.5f : 2.0f;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x55FF0055);
                canvas.drawRect(o.x - rgbShift, o.y + yShift, o.x + o.width - rgbShift, o.y + o.height + yShift, paint);
                paint.setColor(0x5500FFFF);
                canvas.drawRect(o.x + rgbShift, o.y - yShift, o.x + o.width + rgbShift, o.y + o.height - yShift, paint);
                paint.setColor(0xFF041A0C);
                canvas.drawRect(o.x, o.y, o.x + o.width, o.y + o.height, paint);
                strokePaint.setStrokeWidth(2.8f);
                strokePaint.setColor(0xFF00FF66);
                canvas.drawRect(o.x, o.y, o.x + o.width, o.y + o.height, strokePaint);
                paint.setColor(0xFF00FF66);
                canvas.drawRect(o.x + 8f, o.y + 14f, o.x + o.width - 8f, o.y + 22f, paint);
                canvas.drawRect(o.x + 12f, o.y + 34f, o.x + o.width - 12f, o.y + 42f, paint);
                break;
            }
            case GameEntities.OBS_LAVA_GEYSER: {
                // Pulsing lava crater + erupting molten pillar
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xAAFF3800);
                tempRect.set(o.x, o.y, o.x + o.width, groundY);
                canvas.drawRoundRect(tempRect, 14f, 14f, paint);
                paint.setColor(0xEEFFD000);
                tempRect.set(o.x + 10f, o.y + 8f, o.x + o.width - 10f, groundY);
                canvas.drawRoundRect(tempRect, 8f, 8f, paint);
                // Crater base
                paint.setColor(0xFF330804);
                canvas.drawRoundRect(o.x - 6f, groundY - 14f, o.x + o.width + 6f, groundY + 4f, 6f, 6f, paint);
                break;
            }
            case GameEntities.OBS_FIREBALL: {
                float cx = o.x + o.width * 0.38f;
                float cy = o.y + o.height * 0.5f;
                paint.setStyle(Paint.Style.FILL);
                // Flame tail
                tempPath.reset();
                tempPath.moveTo(cx, o.y);
                tempPath.lineTo(o.x + o.width + 24f, cy);
                tempPath.lineTo(cx, o.y + o.height);
                tempPath.close();
                paint.setColor(0xBBFF4800);
                canvas.drawPath(tempPath, paint);
                paint.setColor(0xFFFF7A00);
                canvas.drawCircle(cx, cy, o.height * 0.5f, paint);
                paint.setColor(0xFFFFEE58);
                canvas.drawCircle(cx - 3f, cy, o.height * 0.28f, paint);
                break;
            }
            case GameEntities.OBS_FINISH_PORTAL: {
                float cx = o.x + o.width * 0.5f;
                float cy = o.y + o.height * 0.5f;
                float pulse = 1f + 0.08f * (float) Math.sin(stateTimer * 8f);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x4400F5FF);
                canvas.drawOval(cx - 46f * pulse, o.y - 12f, cx + 46f * pulse, o.y + o.height + 8f, paint);
                paint.setColor(0xCC0A1C3E);
                canvas.drawOval(cx - 28f, o.y + 6f, cx + 28f, o.y + o.height - 6f, paint);
                strokePaint.setStrokeWidth(4.5f);
                strokePaint.setColor(0xFF00F5FF);
                canvas.drawOval(cx - 32f, o.y + 4f, cx + 32f, o.y + o.height - 4f, strokePaint);
                strokePaint.setStrokeWidth(2.5f);
                strokePaint.setColor(0xFFFFFFFF);
                canvas.drawOval(cx - 20f, o.y + 18f, cx + 20f, o.y + o.height - 18f, strokePaint);
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setColor(0xFFFFD100);
                textPaint.setTextSize(18f);
                canvas.drawText("FINISH", cx, o.y - 16f, textPaint);
                break;
            }
            default:
                break;
        }
    }

    private static void drawPointedHazard(
            Canvas canvas, Obstacle o, int accent,
            Paint paint, Paint strokePaint, Path tempPath, RectF tempRect
    ) {
        if (o.kind == GameEntities.OBS_TOMBSTONE) {
            tempRect.set(o.x, o.y, o.x + o.width, o.y + o.height);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF1D172E);
            canvas.drawRoundRect(tempRect, 20f, 20f, paint);
            strokePaint.setStrokeWidth(2.8f);
            strokePaint.setColor(0xFFA96BFF);
            canvas.drawRoundRect(tempRect, 20f, 20f, strokePaint);
            paint.setColor(0xFF9155E8);
            float cx = o.x + o.width * 0.5f;
            canvas.drawRect(cx - 3f, o.y + 14f, cx + 3f, o.y + 38f, paint);
            canvas.drawRect(cx - 10f, o.y + 21f, cx + 10f, o.y + 27f, paint);
            return;
        }

        int fillCol = (o.kind == GameEntities.OBS_ROCK_SPIKE) ? 0xFF333F52
                : (o.kind == GameEntities.OBS_CORAL_SPIKE ? 0xFF14424D : 0xFF280B22);
        int edgeCol = (o.kind == GameEntities.OBS_ROCK_SPIKE) ? 0xFF9AC8E8
                : (o.kind == GameEntities.OBS_CORAL_SPIKE ? 0xFFFF5E88 : 0xFFFF2E63);
        int coreCol = (o.kind == GameEntities.OBS_ROCK_SPIKE) ? 0xFF5D728F
                : (o.kind == GameEntities.OBS_CORAL_SPIKE ? 0xFF00F0D4 : 0xFFFF7A9E);

        float cx = o.x + o.width * 0.5f;
        tempPath.reset();
        tempPath.moveTo(o.x, o.y + o.height);
        tempPath.lineTo(cx, o.y);
        tempPath.lineTo(o.x + o.width, o.y + o.height);
        tempPath.close();

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fillCol);
        canvas.drawPath(tempPath, paint);
        strokePaint.setStrokeWidth(3.2f);
        strokePaint.setColor(edgeCol);
        canvas.drawPath(tempPath, strokePaint);

        tempPath.reset();
        tempPath.moveTo(o.x + 11f, o.y + o.height - 3f);
        tempPath.lineTo(cx, o.y + 14f);
        tempPath.lineTo(o.x + o.width - 11f, o.y + o.height - 3f);
        tempPath.close();
        paint.setColor(coreCol);
        canvas.drawPath(tempPath, paint);
    }
}
