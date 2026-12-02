package com.antigravity.neonrunner;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

/**
 * Renders distinct procedural backgrounds, celestial layers, parallax silhouettes,
 * ambient weather particles, and ground deck styles for all 10 WorldThemes.
 */
public class ParallaxRenderer {

    private static final int AMBIENT_COUNT = 52;
    private static final int FAR_COUNT = 16;
    private static final int NEAR_COUNT = 14;

    private final float[] ambX = new float[AMBIENT_COUNT];
    private final float[] ambY = new float[AMBIENT_COUNT];
    private final float[] ambSize = new float[AMBIENT_COUNT];
    private final float[] ambSpeed = new float[AMBIENT_COUNT];

    private final float[] farW = new float[FAR_COUNT];
    private final float[] farH = new float[FAR_COUNT];

    private final float[] nearW = new float[NEAR_COUNT];
    private final float[] nearH = new float[NEAR_COUNT];
    private final int[] nearStyle = new int[NEAR_COUNT];

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private LinearGradient skyShader;
    private float cachedSkyH = -1f;
    private int cachedTopColor = 0;
    private int cachedBotColor = 0;

    private float farScroll = 0f;
    private float nearScroll = 0f;
    private float gridScroll = 0f;
    private float time = 0f;

    public ParallaxRenderer() {
        int seed = 424242;
        for (int i = 0; i < AMBIENT_COUNT; i++) {
            seed = nextRand(seed);
            ambX[i] = (seed & 0xFFFF) / 65535f;
            seed = nextRand(seed);
            ambY[i] = ((seed & 0xFFFF) / 65535f);
            seed = nextRand(seed);
            ambSize[i] = 1.6f + ((seed & 0xFF) / 255f) * 3.0f;
            ambSpeed[i] = 0.04f + ((seed >> 8) & 0xFF) / 255f * 0.14f;
        }
        for (int i = 0; i < FAR_COUNT; i++) {
            seed = nextRand(seed);
            farW[i] = 95f + (seed & 0x3F) * 2.1f;
            seed = nextRand(seed);
            farH[i] = 115f + (seed & 0xFF) * 0.90f;
        }
        for (int i = 0; i < NEAR_COUNT; i++) {
            seed = nextRand(seed);
            nearW[i] = 90f + (seed & 0x3F) * 1.7f;
            seed = nextRand(seed);
            nearH[i] = 75f + (seed & 0xFF) * 0.72f;
            nearStyle[i] = i % 4;
        }
    }

    public void update(float dt, float speed) {
        time += dt;
        farScroll += speed * 0.14f * dt;
        nearScroll += speed * 0.30f * dt;
        gridScroll = (gridScroll + speed * dt) % 90f;

        for (int i = 0; i < AMBIENT_COUNT; i++) {
            ambX[i] -= ambSpeed[i] * dt * (speed / 520f);
            if (ambX[i] < 0f) {
                ambX[i] += 1f;
            }
        }
    }

    public void draw(
            Canvas canvas,
            float vw,
            float vh,
            float groundY,
            WorldTheme theme,
            boolean boostActive,
            boolean slowMoActive,
            boolean glitchPulseActive
    ) {
        int topCol = theme.skyTop;
        int botCol = theme.skyBottom;
        int accent = theme.accentColor;
        int farFill = theme.farFill;
        int nearFill = theme.nearFill;
        int deckFill = theme.deckFill;
        int rimCol = theme.rimColor;

        if (skyShader == null || Math.abs(cachedSkyH - groundY) > 1f
                || topCol != cachedTopColor || botCol != cachedBotColor) {
            cachedSkyH = groundY;
            cachedTopColor = topCol;
            cachedBotColor = botCol;
            skyShader = new LinearGradient(0f, 0f, 0f, groundY, topCol, botCol, Shader.TileMode.CLAMP);
        }

        // Sky gradient
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(skyShader);
        canvas.drawRect(0f, 0f, vw, groundY, paint);
        paint.setShader(null);

        // Celestial / sky special elements per world
        drawSkyBackdrop(canvas, vw, groundY, theme, botCol, accent);

        // Far parallax layer
        drawFarLayer(canvas, vw, groundY, theme, farFill, accent);

        // Near parallax layer
        drawNearLayer(canvas, vw, groundY, theme, nearFill, accent);

        // Ambient weather / particle atmosphere in sky
        drawAmbientParticles(canvas, vw, groundY, theme, accent);

        // World-specific top or mid-air atmospheric detail
        if (theme.id == WorldTheme.WORLD_JUNGLE) {
            drawJungleCanopy(canvas, vw, nearFill, accent);
        } else if (theme.id == WorldTheme.WORLD_GHOST) {
            drawHauntedFog(canvas, vw, groundY, accent);
        } else if (theme.id == WorldTheme.WORLD_GLITCH) {
            drawGlitchScanlines(canvas, vw, groundY, accent, glitchPulseActive);
        }

        // Ground deck
        drawGroundDeck(canvas, vw, vh, groundY, theme, deckFill, accent, rimCol, boostActive);

        // Ice-blue edge tint during Slow-Mo
        if (slowMoActive) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(14f);
            paint.setColor(0x555CE1E6);
            canvas.drawRect(0f, 0f, vw, vh, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private void drawSkyBackdrop(
            Canvas canvas, float vw, float groundY, WorldTheme theme, int botCol, int accent
    ) {
        int id = theme.id;
        if (id == WorldTheme.WORLD_DESERT || id == WorldTheme.WORLD_COWBOY) {
            // Blazing sunset sun on horizon
            float sunX = vw * 0.72f;
            float sunY = groundY - 72f;
            float sunR = (id == WorldTheme.WORLD_COWBOY) ? 132f : 112f;
            paint.setColor(withAlpha(0xFFFFD166, 48));
            canvas.drawCircle(sunX, sunY, sunR * 1.45f, paint);
            paint.setColor(id == WorldTheme.WORLD_COWBOY ? 0xDDFF5A36 : 0xDDFFAE34);
            canvas.drawCircle(sunX, sunY, sunR, paint);
            if (id == WorldTheme.WORLD_COWBOY) {
                paint.setColor(botCol);
                for (int s = 0; s < 4; s++) {
                    float sy = sunY + 18f + s * 22f;
                    canvas.drawRect(sunX - sunR, sy, sunX + sunR, sy + 5f + s * 1.5f, paint);
                }
            }
        } else if (id == WorldTheme.WORLD_SNOW) {
            // Aurora Borealis ribbons
            paint.setStyle(Paint.Style.STROKE);
            for (int r = 0; r < 3; r++) {
                path.reset();
                float baseY = groundY * (0.20f + r * 0.08f);
                path.moveTo(0f, baseY);
                for (float x = 0f; x <= vw + 80f; x += 90f) {
                    float wave = (float) Math.sin(x * 0.008f + time * 1.1f + r) * 28f;
                    path.lineTo(x, baseY + wave);
                }
                paint.setStrokeWidth(22f - r * 4f);
                paint.setColor(withAlpha(r == 1 ? 0xFF47FFB8 : 0xFF7AE8FF, 38));
                canvas.drawPath(path, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        } else if (id == WorldTheme.WORLD_SEA) {
            // Underwater light shafts from ocean surface
            for (int i = 0; i < 5; i++) {
                float rx = ((i * 290f - (farScroll * 0.4f)) % (vw + 300f));
                if (rx < -160f) {
                    rx += vw + 300f;
                }
                path.reset();
                path.moveTo(rx, 0f);
                path.lineTo(rx + 65f, 0f);
                path.lineTo(rx + 150f, groundY);
                path.lineTo(rx + 35f, groundY);
                path.close();
                paint.setColor(0x1852FFEE);
                canvas.drawPath(path, paint);
            }
        } else if (id == WorldTheme.WORLD_GHOST) {
            // Eerie haunted full moon
            float mx = vw * 0.76f;
            float my = groundY * 0.28f;
            paint.setColor(0x28D4B8FF);
            canvas.drawCircle(mx, my, 96f, paint);
            paint.setColor(0xCCE8DCFF);
            canvas.drawCircle(mx, my, 58f, paint);
            paint.setColor(0x44A088C8);
            canvas.drawCircle(mx - 16f, my - 10f, 12f, paint);
            canvas.drawCircle(mx + 14f, my + 16f, 16f, paint);
        } else if (id == WorldTheme.WORLD_CYBERPUNK) {
            // Stars + cyber horizon glow
            for (int i = 0; i < 36; i++) {
                float tw = 0.45f + 0.55f * (float) Math.sin(time * 2.5f + i * 1.7f);
                paint.setColor(withAlpha(0xFFE8F7FF, (int) (tw * 195)));
                canvas.drawCircle(ambX[i] * vw, (ambY[i] * 0.55f) * groundY, 1.8f, paint);
            }
            float sunX = vw * 0.70f;
            float sunY = groundY - 68f;
            paint.setColor(withAlpha(accent, 42));
            canvas.drawCircle(sunX, sunY, 130f, paint);
            paint.setColor(withAlpha(accent, 75));
            canvas.drawCircle(sunX, sunY, 92f, paint);
            paint.setColor(botCol);
            for (int s = 0; s < 5; s++) {
                float sy = sunY + 10f + s * 17f;
                canvas.drawRect(sunX - 96f, sy, sunX + 96f, sy + 4f + s * 1.4f, paint);
            }
        } else if (id == WorldTheme.WORLD_HELL) {
            // Hellfire horizon glow
            paint.setColor(0x33FF3814);
            canvas.drawCircle(vw * 0.65f, groundY + 10f, 230f, paint);
        }
    }

    private void drawFarLayer(
            Canvas canvas, float vw, float groundY, WorldTheme theme, int fillColor, int accent
    ) {
        float totalW = 0f;
        for (float w : farW) {
            totalW += w + 10f;
        }
        float offset = farScroll % totalW;
        float x = -offset;
        int idx = 0;
        int id = theme.id;

        while (x < vw + totalW * 0.25f) {
            int bi = idx % FAR_COUNT;
            float bw = farW[bi];
            float bh = farH[bi];
            if (x + bw > -40f && x < vw + 40f) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(fillColor);
                if (id == WorldTheme.WORLD_DESERT) {
                    // Great Pyramids
                    path.reset();
                    path.moveTo(x - 10f, groundY);
                    path.lineTo(x + bw * 0.5f, groundY - bh * 0.95f);
                    path.lineTo(x + bw + 10f, groundY);
                    path.close();
                    canvas.drawPath(path, paint);
                } else if (id == WorldTheme.WORLD_MOUNTAIN || id == WorldTheme.WORLD_SNOW
                        || id == WorldTheme.WORLD_HELL) {
                    // Jagged peaks / volcanoes
                    float peakY = groundY - bh * 1.15f;
                    path.reset();
                    path.moveTo(x - 18f, groundY);
                    path.lineTo(x + bw * 0.48f, peakY);
                    path.lineTo(x + bw + 18f, groundY);
                    path.close();
                    canvas.drawPath(path, paint);
                    if (id == WorldTheme.WORLD_MOUNTAIN || id == WorldTheme.WORLD_SNOW) {
                        path.reset();
                        path.moveTo(x + bw * 0.48f, peakY);
                        path.lineTo(x + bw * 0.30f, peakY + bh * 0.32f);
                        path.lineTo(x + bw * 0.48f, peakY + bh * 0.24f);
                        path.lineTo(x + bw * 0.66f, peakY + bh * 0.32f);
                        path.close();
                        paint.setColor(withAlpha(0xFFEAF7FF, id == WorldTheme.WORLD_SNOW ? 175 : 115));
                        canvas.drawPath(path, paint);
                    } else {
                        // Volcano rim magma glow
                        paint.setColor(withAlpha(accent, 95));
                        canvas.drawRect(x + bw * 0.40f, peakY, x + bw * 0.56f, peakY + 7f, paint);
                    }
                } else if (id == WorldTheme.WORLD_COWBOY) {
                    // Flat-top desert mesas
                    path.reset();
                    path.moveTo(x - 14f, groundY);
                    path.lineTo(x + 14f, groundY - bh * 0.85f);
                    path.lineTo(x + bw - 14f, groundY - bh * 0.85f);
                    path.lineTo(x + bw + 14f, groundY);
                    path.close();
                    canvas.drawPath(path, paint);
                } else if (id == WorldTheme.WORLD_JUNGLE || id == WorldTheme.WORLD_SEA) {
                    // Rounded lush hills / coral reefs
                    canvas.drawCircle(x + bw * 0.5f, groundY - bh * 0.2f, bw * 0.65f, paint);
                } else {
                    // City / server monolith silhouettes
                    float top = groundY - bh;
                    canvas.drawRect(x, top, x + bw, groundY, paint);
                    paint.setColor(withAlpha(accent, 45));
                    canvas.drawRect(x, top, x + bw, top + 2.5f, paint);
                }
            }
            x += bw + 10f;
            idx++;
        }
    }

    private void drawNearLayer(
            Canvas canvas, float vw, float groundY, WorldTheme theme, int fillColor, int accent
    ) {
        float totalW = 0f;
        for (float w : nearW) {
            totalW += w + 22f;
        }
        float offset = nearScroll % totalW;
        float x = -offset;
        int idx = 0;
        int id = theme.id;

        while (x < vw + totalW * 0.25f) {
            int bi = idx % NEAR_COUNT;
            float bw = nearW[bi];
            float bh = nearH[bi];
            int style = nearStyle[bi];
            if (x + bw > -30f && x < vw + 30f) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(fillColor);

                if (id == WorldTheme.WORLD_JUNGLE) {
                    // Tropical tree trunks + wide leafy crowns
                    float trunkX = x + bw * 0.44f;
                    canvas.drawRect(trunkX, groundY - bh, trunkX + 14f, groundY, paint);
                    canvas.drawCircle(trunkX + 7f, groundY - bh, 36f, paint);
                    canvas.drawCircle(trunkX - 18f, groundY - bh + 10f, 24f, paint);
                    canvas.drawCircle(trunkX + 30f, groundY - bh + 10f, 24f, paint);
                } else if (id == WorldTheme.WORLD_DESERT) {
                    // Rolling sand dunes
                    canvas.drawCircle(x + bw * 0.5f, groundY + 12f, bw * 0.68f, paint);
                } else if (id == WorldTheme.WORLD_SNOW) {
                    // Pine trees
                    float cx = x + bw * 0.5f;
                    for (int t = 0; t < 3; t++) {
                        float base = groundY - t * 24f;
                        float halfW = 34f - t * 6f;
                        path.reset();
                        path.moveTo(cx - halfW, base);
                        path.lineTo(cx, base - 46f);
                        path.lineTo(cx + halfW, base);
                        path.close();
                        canvas.drawPath(path, paint);
                    }
                } else if (id == WorldTheme.WORLD_SEA) {
                    // Tall swaying kelp stalks + coral mounds
                    float kx = x + bw * 0.45f;
                    float sway = (float) Math.sin(time * 2.2f + bi) * 8f;
                    path.reset();
                    path.moveTo(kx - 5f, groundY);
                    path.quadTo(kx + sway, groundY - bh * 0.5f, kx + 4f - sway, groundY - bh);
                    path.lineTo(kx + 11f - sway, groundY - bh);
                    path.quadTo(kx + 7f + sway, groundY - bh * 0.5f, kx + 5f, groundY);
                    path.close();
                    canvas.drawPath(path, paint);
                } else if (id == WorldTheme.WORLD_COWBOY) {
                    // Frontier saloon / water tower silhouettes
                    if (style == 0) {
                        // Saloon facade
                        float top = groundY - 96f;
                        canvas.drawRect(x, top, x + bw, groundY, paint);
                        canvas.drawRect(x + 12f, top - 18f, x + bw - 12f, top, paint);
                        paint.setColor(withAlpha(accent, 90));
                        canvas.drawRect(x + 14f, groundY - 56f, x + 32f, groundY - 34f, paint);
                        canvas.drawRect(x + bw - 32f, groundY - 56f, x + bw - 14f, groundY - 34f, paint);
                    } else if (style == 2) {
                        // Water tower
                        canvas.drawRect(x + 20f, groundY - 78f, x + 26f, groundY, paint);
                        canvas.drawRect(x + 54f, groundY - 78f, x + 60f, groundY, paint);
                        canvas.drawRect(x + 14f, groundY - 120f, x + 66f, groundY - 78f, paint);
                    }
                } else if (id == WorldTheme.WORLD_GHOST) {
                    // Dead twisted trees & wrought-iron fence posts
                    float tx = x + bw * 0.4f;
                    canvas.drawRect(tx, groundY - bh * 0.9f, tx + 9f, groundY, paint);
                    canvas.drawRect(tx - 22f, groundY - bh * 0.65f, tx + 4f, groundY - bh * 0.60f, paint);
                    canvas.drawRect(tx + 5f, groundY - bh * 0.78f, tx + 28f, groundY - bh * 0.73f, paint);
                    paint.setColor(withAlpha(accent, 55));
                    canvas.drawRect(x, groundY - 22f, x + bw, groundY - 19f, paint);
                } else {
                    // Cyberpunk / Glitch / Hell / Mountain near towers
                    float top = groundY - bh;
                    canvas.drawRect(x, top, x + bw, groundY, paint);
                    paint.setColor(withAlpha(accent, 100));
                    canvas.drawRect(x, top, x + bw, top + 2.5f, paint);
                    if (style == 0) {
                        float sx = x + bw * 0.5f;
                        canvas.drawRect(sx - 2f, top - 24f, sx + 2f, top, paint);
                    }
                    // Lit cyber/glitch windows
                    if (id == WorldTheme.WORLD_CYBERPUNK || id == WorldTheme.WORLD_GLITCH) {
                        float wy = top + 14f;
                        while (wy < groundY - 16f) {
                            for (float wx = x + 10f; wx < x + bw - 12f; wx += 18f) {
                                if (((int) (wx + wy + bi) & 3) != 0) {
                                    canvas.drawRect(wx, wy, wx + 8f, wy + 5f, paint);
                                }
                            }
                            wy += 18f;
                        }
                    }
                }
            }
            x += bw + 22f;
            idx++;
        }
    }

    private void drawAmbientParticles(Canvas canvas, float vw, float groundY, WorldTheme theme, int accent) {
        int type = theme.ambientType;
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < AMBIENT_COUNT; i++) {
            float px = ambX[i] * vw;
            float py;
            if (type == WorldTheme.AMBIENT_SNOW || type == WorldTheme.AMBIENT_MATRIX) {
                float fall = (ambY[i] + time * ambSpeed[i] * 1.4f) % 1f;
                py = fall * groundY;
            } else if (type == WorldTheme.AMBIENT_BUBBLES || type == WorldTheme.AMBIENT_EMBERS) {
                float rise = (ambY[i] - time * ambSpeed[i] * 1.3f) % 1f;
                if (rise < 0f) {
                    rise += 1f;
                }
                py = rise * groundY;
            } else {
                py = ambY[i] * groundY + (float) Math.sin(time * 2.2f + i) * 10f;
            }

            if (type == WorldTheme.AMBIENT_SNOW) {
                paint.setColor(0xBBEAF8FF);
                canvas.drawCircle(px, py, ambSize[i] * 1.15f, paint);
            } else if (type == WorldTheme.AMBIENT_BUBBLES) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f);
                paint.setColor(0x99A6FFF2);
                canvas.drawCircle(px, py, ambSize[i] * 1.4f, paint);
                paint.setStyle(Paint.Style.FILL);
            } else if (type == WorldTheme.AMBIENT_MATRIX) {
                paint.setColor(withAlpha(accent, (i % 3 == 0) ? 185 : 95));
                canvas.drawRect(px, py, px + 3.5f, py + 11f, paint);
            } else if (type == WorldTheme.AMBIENT_EMBERS) {
                paint.setColor(i % 2 == 0 ? 0xCCFF6A00 : 0xCCFFD100);
                canvas.drawCircle(px, py, ambSize[i], paint);
            } else if (type == WorldTheme.AMBIENT_FIREFLIES) {
                float glow = 0.4f + 0.6f * (float) Math.sin(time * 4f + i);
                paint.setColor(withAlpha(0xFF9BFF57, (int) (glow * 210)));
                canvas.drawCircle(px, py, ambSize[i], paint);
            } else if (type == WorldTheme.AMBIENT_WISPS) {
                paint.setColor(withAlpha(0xFFC59BFF, 115));
                canvas.drawCircle(px, py, ambSize[i] * 1.6f, paint);
            } else {
                paint.setColor(withAlpha(accent, 95));
                canvas.drawRect(px, py, px + ambSize[i] * 2.2f, py + 1.8f, paint);
            }
        }
    }

    private void drawJungleCanopy(Canvas canvas, float vw, int canopyCol, int accent) {
        paint.setColor(canopyCol);
        float offset = nearScroll % 140f;
        for (float x = -offset - 70f; x < vw + 140f; x += 140f) {
            canvas.drawCircle(x, 10f, 54f, paint);
            canvas.drawCircle(x + 70f, 4f, 44f, paint);
        }
        paint.setColor(withAlpha(accent, 40));
        canvas.drawRect(0f, 0f, vw, 10f, paint);
    }

    private void drawHauntedFog(Canvas canvas, float vw, float groundY, int accent) {
        paint.setColor(withAlpha(accent, 26));
        float offset = (farScroll * 0.8f) % 240f;
        for (float x = -offset - 120f; x < vw + 240f; x += 240f) {
            canvas.drawCircle(x, groundY - 6f, 95f, paint);
        }
    }

    private void drawGlitchScanlines(Canvas canvas, float vw, float groundY, int accent, boolean glitchPulseActive) {
        paint.setColor(withAlpha(accent, 18));
        for (float y = 18f; y < groundY; y += 26f) {
            canvas.drawRect(0f, y, vw, y + 2f, paint);
        }
        if (glitchPulseActive) {
            // Eye-safe dark-mode horizontal scanline tears (<=15% alpha, dark cyan/magenta)
            float tShift = ((int) (time * 12f) % 4) * 0.08f;
            paint.setColor(0x24004E5C);
            canvas.drawRect(0f, groundY * (0.18f + tShift), vw, groundY * (0.21f + tShift), paint);
            paint.setColor(0x224F003E);
            canvas.drawRect(0f, groundY * (0.54f - tShift * 0.5f), vw, groundY * (0.57f - tShift * 0.5f), paint);
            paint.setColor(0x1E00424A);
            canvas.drawRect(0f, groundY * 0.76f, vw, groundY * 0.785f, paint);
        }
    }

    private void drawGroundDeck(
            Canvas canvas,
            float vw,
            float vh,
            float groundY,
            WorldTheme theme,
            int deckFill,
            int accent,
            int rimCol,
            boolean boostActive
    ) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(deckFill);
        canvas.drawRect(0f, groundY, vw, vh, paint);

        int id = theme.id;
        if (id == WorldTheme.WORLD_CYBERPUNK || id == WorldTheme.WORLD_GLITCH) {
            // Perspective cyber grid
            paint.setStrokeWidth(2f);
            paint.setColor(withAlpha(accent, boostActive ? 155 : 85));
            float cx = vw * 0.35f;
            for (int i = -10; i <= 14; i++) {
                float topX = cx + i * 110f - (gridScroll / 90f) * 110f;
                float botX = cx + (topX - cx) * 2.2f;
                canvas.drawLine(topX, groundY, botX, vh, paint);
            }
            float floorH = vh - groundY;
            float[] depths = {0.14f, 0.33f, 0.58f, 0.86f};
            for (float d : depths) {
                float ly = groundY + floorH * d;
                paint.setColor(withAlpha(accent, (int) (45 + d * 75)));
                canvas.drawLine(0f, ly, vw, ly, paint);
            }
        } else if (id == WorldTheme.WORLD_HELL) {
            // Molten lava river under cracked basalt crust
            paint.setColor(0xCCFF3D00);
            canvas.drawRect(0f, groundY + 34f, vw, vh, paint);
            paint.setColor(0xAAFFAE00);
            float offset = gridScroll % 90f;
            for (float x = -offset; x < vw + 90f; x += 90f) {
                canvas.drawOval(x + 12f, groundY + 46f, x + 64f, groundY + 62f, paint);
            }
        } else if (id == WorldTheme.WORLD_COWBOY) {
            // Dusty canyon floor + railroad ties
            paint.setColor(0xFF33140A);
            float offset = gridScroll % 90f;
            for (float x = -offset; x < vw + 90f; x += 45f) {
                canvas.drawRect(x, groundY + 8f, x + 22f, groundY + 24f, paint);
            }
        } else if (id == WorldTheme.WORLD_SNOW) {
            // Crisp snow blanket top strip
            paint.setColor(0xFFDDF7FF);
            canvas.drawRect(0f, groundY, vw, groundY + 14f, paint);
        } else {
            // Subtle scrolling ground strata marks
            paint.setColor(withAlpha(accent, 42));
            float offset = gridScroll % 90f;
            for (float x = -offset; x < vw + 90f; x += 90f) {
                canvas.drawRect(x + 10f, groundY + 18f, x + 54f, groundY + 24f, paint);
            }
        }

        // Top ground rail edge
        paint.setStrokeWidth(6f);
        paint.setColor(withAlpha(accent, 105));
        canvas.drawLine(0f, groundY + 2f, vw, groundY + 2f, paint);
        paint.setStrokeWidth(2.8f);
        paint.setColor(rimCol);
        canvas.drawLine(0f, groundY, vw, groundY, paint);
    }

    private static int nextRand(int s) {
        s ^= (s << 13);
        s ^= (s >>> 17);
        s ^= (s << 5);
        return s;
    }

    public static int withAlpha(int color, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0x00FFFFFF);
    }

    public static int lerpColor(int c0, int c1, float t) {
        if (t <= 0f) {
            return c0;
        }
        if (t >= 1f) {
            return c1;
        }
        int a = (int) (Color.alpha(c0) + (Color.alpha(c1) - Color.alpha(c0)) * t);
        int r = (int) (Color.red(c0) + (Color.red(c1) - Color.red(c0)) * t);
        int g = (int) (Color.green(c0) + (Color.green(c1) - Color.green(c0)) * t);
        int b = (int) (Color.blue(c0) + (Color.blue(c1) - Color.blue(c0)) * t);
        return Color.argb(a, r, g, b);
    }
}
