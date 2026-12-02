package com.antigravity.neonrunner;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import com.antigravity.neonrunner.GameEntities.FloatingText;
import com.antigravity.neonrunner.GameEntities.Obstacle;
import com.antigravity.neonrunner.GameEntities.Particle;
import com.antigravity.neonrunner.GameEntities.PowerUp;
import com.antigravity.neonrunner.GameEntities.Shard;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

/**
 * Main SurfaceView driving the 10-world / 100-level campaign, interactive tutorial,
 * endless mode, 6 power-ups, custom skins, BGM/SFX, and Shop/Map selectors.
 */
public class GameView extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    private static final String PREFS_NAME = "neon_stride_prefs";
    private static final String KEY_BEST_SCORE = "best_score";
    private static final String KEY_TOTAL_SHARDS = "total_shards";
    private static final String KEY_MUTED = "muted";
    private static final String KEY_BGM_TRACK = "bgm_track";

    private static final int STATE_TITLE = 0;
    private static final int STATE_PLAYING = 1;
    private static final int STATE_PAUSED = 2;
    private static final int STATE_GAME_OVER = 3;
    private static final int STATE_LEVEL_COMPLETE = 4;

    private static final float GRAVITY = 2900f;
    private static final float JUMP_VEL = -1030f;
    private static final float DOUBLE_JUMP_VEL = -920f;
    private static final float FAST_FALL_VEL = 1440f;
    private static final float SLIDE_DURATION = 0.62f;
    private static final float COYOTE_TIME = 0.10f;
    private static final float JUMP_BUFFER_TIME = 0.12f;

    private static final int MAX_PARTICLES = 180;
    private static final int MAX_TEXTS = 18;
    private static final int SCARF_NODES = 8;

    private final SurfaceHolder holder;
    private final SharedPreferences prefs;
    private final SoundEngine sound;
    private final ParallaxRenderer parallax;
    private final ShopManager shop;
    private final SelectorOverlay selector;
    private final Random rng = new Random();

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tempPath = new Path();
    private final RectF tempRect = new RectF();

    // Hit rectangles in virtual coordinates
    private final RectF pauseBtnRect = new RectF();
    private final RectF muteBtnRect = new RectF();
    private final RectF bgmBtnRect = new RectF();
    private final RectF slideBtnRect = new RectF();

    private final RectF titleCampaignBtnRect = new RectF();
    private final RectF titleEndlessBtnRect = new RectF();
    private final RectF titleShopBtnRect = new RectF();
    private final RectF titleUnlockBtnRect = new RectF();

    private final RectF resumeBtnRect = new RectF();
    private final RectF restartBtnRect = new RectF();
    private final RectF pauseMapBtnRect = new RectF();

    private final RectF retryBtnRect = new RectF();
    private final RectF gameOverShopBtnRect = new RectF();
    private final RectF gameOverMapBtnRect = new RectF();

    private final RectF nextLevelBtnRect = new RectF();
    private final RectF replayLevelBtnRect = new RectF();
    private final RectF clearMapBtnRect = new RectF();

    private Thread gameThread;
    private volatile boolean threadRunning = false;
    private volatile boolean surfaceReady = false;
    private volatile boolean activityResumed = false;

    private int viewWidth = 1280;
    private int viewHeight = 720;
    private float scale = 1f;
    private float vw = 1280f;
    private float vh = 720f;
    private float groundY = 576f;

    private volatile int state = STATE_TITLE;
    private boolean shopOpen = false;
    private boolean selectorOpen = false;
    private float stateTimer = 0f;

    // Active run mode & theme
    private boolean isEndlessMode = false;
    private LevelConfig activeConfig = LevelConfig.forLevel(1);
    private WorldTheme activeTheme = WorldTheme.forWorldId(WorldTheme.WORLD_CYBERPUNK);
    private boolean portalSpawned = false;
    private int earnedStars = 0;
    private int damageTakenCount = 0;

    // Tutorial interactive progression (Level 0)
    private int tutorialStage = 0;
    private int tutorialProgress = 0;

    // Player physics & animation state
    private float playerX = 240f;
    private float playerY = 576f;
    private float prevPlayerY = 576f;
    private float playerVy = 0f;
    private boolean onGround = true;
    private int jumpsLeft = 1;
    private float coyoteTimer = 0f;
    private float jumpBufferTimer = 0f;
    private float slideTimer = 0f;
    private boolean holdingSlideBtn = false;
    private boolean fastFalling = false;
    private float runAnim = 0f;
    private float spinAngle = 0f;
    private float squashX = 1f;
    private float squashY = 1f;
    private float invulnTimer = 0f;

    // Scarf trail nodes
    private final float[] scarfX = new float[SCARF_NODES];
    private final float[] scarfY = new float[SCARF_NODES];
    private float trailParticleAccum = 0f;

    // 6 Power-Ups + terrain status effects
    private float shieldTimer = 0f;
    private float shieldMaxDur = 12f;
    private float magnetTimer = 0f;
    private float magnetMaxDur = 8f;
    private float overdriveTimer = 0f;
    private float overdriveMaxDur = 8f;
    private float slowMoTimer = 0f;
    private float slowMoMaxDur = 6f;
    private float jetpackTimer = 0f;
    private float jetpackMaxDur = 4f;
    private float doubleJumpTimer = 0f;
    private float doubleJumpMaxDur = 10f;

    private float quicksandSlowTimer = 0f;
    private float iceSurgeTimer = 0f;
    private float glitchPulseTimer = 0f;

    private float baseSpeed = 520f;
    private float speed = 520f;
    private float distanceMeters = 0f;
    private float distanceScore = 0f;
    private int runShards = 0;
    private int bonusScore = 0;
    private int totalScore = 0;
    private int bestScore = 0;
    private int totalShardsBank = 0;
    private boolean runBanked = false;
    private boolean newBestAchieved = false;

    private int comboCount = 0;
    private float comboTimer = 0f;
    private int multiplier = 1;

    private String bannerText = "";
    private int bannerColor = 0xFF00F5FF;
    private float bannerTimer = 0f;
    private float bannerMaxTimer = 3.0f;

    private float shakeTimer = 0f;
    private float shakeStrength = 0f;

    // Touch gesture tracking
    private int activeJumpPointerId = -1;
    private float touchStartY = 0f;
    private boolean swipeTriggered = false;
    private boolean holdingJump = false;

    // Entities & pools
    private final ArrayList<Obstacle> obstacles = new ArrayList<>();
    private final ArrayList<Shard> shards = new ArrayList<>();
    private final ArrayList<PowerUp> powerUps = new ArrayList<>();
    private final Particle[] particles = new Particle[MAX_PARTICLES];
    private final FloatingText[] floatingTexts = new FloatingText[MAX_TEXTS];

    private float nextSpawnX = 1400f;
    private int waveCounter = 0;
    private float stepDustAccum = 0f;

    public GameView(Context context) {
        super(context);
        holder = getHolder();
        holder.addCallback(this);
        setFocusable(true);
        setFocusableInTouchMode(true);

        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        bestScore = prefs.getInt(KEY_BEST_SCORE, 0);
        totalShardsBank = prefs.getInt(KEY_TOTAL_SHARDS, 0);

        sound = new SoundEngine();
        sound.setMuted(prefs.getBoolean(KEY_MUTED, false));
        sound.setBgmTrack(prefs.getInt(KEY_BGM_TRACK, SoundEngine.BGM_MIDNIGHT));

        parallax = new ParallaxRenderer();
        shop = new ShopManager(prefs);
        selector = new SelectorOverlay(prefs);

        // Title preview uses highest unlocked world theme
        int previewWorld = Math.min(WorldTheme.WORLD_COUNT - 1,
                (selector.getHighestUnlockedLevel() - 1) / 10);
        activeTheme = WorldTheme.forWorldId(previewWorld);

        strokePaint.setStyle(Paint.Style.STROKE);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        for (int i = 0; i < MAX_PARTICLES; i++) {
            particles[i] = new Particle();
        }
        for (int i = 0; i < MAX_TEXTS; i++) {
            floatingTexts[i] = new FloatingText();
        }
        resetPlayerPose();
    }

    public void resume() {
        activityResumed = true;
        sound.resume();
        startLoopIfReady();
    }

    public void pause() {
        activityResumed = false;
        if (state == STATE_PLAYING) {
            state = STATE_PAUSED;
        }
        sound.pause();
        stopLoop();
    }

    public void release() {
        stopLoop();
        sound.release();
    }

    @Override
    public void surfaceCreated(SurfaceHolder surfaceHolder) {
        surfaceReady = true;
        updateViewportMetrics(getWidth(), getHeight());
        startLoopIfReady();
    }

    @Override
    public void surfaceChanged(SurfaceHolder surfaceHolder, int format, int width, int height) {
        updateViewportMetrics(width, height);
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder surfaceHolder) {
        surfaceReady = false;
        stopLoop();
    }

    private void updateViewportMetrics(int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        viewWidth = w;
        viewHeight = h;
        scale = (w >= h) ? (h / 720f) : Math.min(h / 720f, w / 900f);
        vw = w / scale;
        vh = h / scale;
        groundY = vh * 0.80f;
        playerX = Math.min(260f, vw * 0.22f);

        float btnSize = 56f;
        pauseBtnRect.set(vw - 76f, 20f, vw - 20f, 20f + btnSize);
        muteBtnRect.set(vw - 146f, 20f, vw - 90f, 20f + btnSize);
        bgmBtnRect.set(vw - 230f, 20f, vw - 156f, 20f + btnSize);
        slideBtnRect.set(24f, vh - 108f, 174f, vh - 24f);

        float cx = vw * 0.5f;
        float cy = vh * 0.5f;

        // Title layout
        titleCampaignBtnRect.set(cx - 290f, vh * 0.49f, cx - 12f, vh * 0.49f + 66f);
        titleEndlessBtnRect.set(cx + 12f, vh * 0.49f, cx + 290f, vh * 0.49f + 66f);
        titleShopBtnRect.set(cx - 290f, vh * 0.62f, cx - 12f, vh * 0.62f + 56f);
        titleUnlockBtnRect.set(cx + 12f, vh * 0.62f, cx + 290f, vh * 0.62f + 56f);

        // Pause layout
        resumeBtnRect.set(cx - 170f, cy - 30f, cx + 170f, cy + 34f);
        restartBtnRect.set(cx - 170f, cy + 48f, cx + 170f, cy + 112f);
        pauseMapBtnRect.set(cx - 170f, cy + 126f, cx + 170f, cy + 190f);

        // Game over layout
        retryBtnRect.set(cx - 315f, cy + 118f, cx - 108f, cy + 184f);
        gameOverShopBtnRect.set(cx - 96f, cy + 118f, cx + 96f, cy + 184f);
        gameOverMapBtnRect.set(cx + 108f, cy + 118f, cx + 315f, cy + 184f);

        // Level complete layout
        nextLevelBtnRect.set(cx - 315f, cy + 118f, cx - 108f, cy + 184f);
        replayLevelBtnRect.set(cx - 96f, cy + 118f, cx + 96f, cy + 184f);
        clearMapBtnRect.set(cx + 108f, cy + 118f, cx + 315f, cy + 184f);

        if (state == STATE_TITLE) {
            playerY = groundY;
            prevPlayerY = groundY;
            resetScarf();
        } else if (playerY > groundY) {
            playerY = groundY;
            prevPlayerY = groundY;
        }
    }

    private synchronized void startLoopIfReady() {
        if (surfaceReady && activityResumed && !threadRunning) {
            threadRunning = true;
            gameThread = new Thread(this, "NeonRunnerLoop");
            gameThread.start();
        }
    }

    private synchronized void stopLoop() {
        threadRunning = false;
        if (gameThread != null) {
            try {
                gameThread.join(500);
            } catch (InterruptedException ignored) {
            }
            gameThread = null;
        }
    }

    @Override
    public void run() {
        long lastTime = System.nanoTime();
        while (threadRunning) {
            long now = System.nanoTime();
            float dt = (now - lastTime) * 1e-9f;
            lastTime = now;
            if (dt > 0.05f) {
                dt = 0.05f;
            }
            if (dt < 0f) {
                dt = 0f;
            }

            update(dt);
            renderFrame();
        }
    }

    private void startCampaignLevel(int level) {
        isEndlessMode = false;
        activeConfig = LevelConfig.forLevel(level);
        activeTheme = WorldTheme.forWorldId(activeConfig.worldId);
        beginRunInternal();
        if (activeConfig.isTutorial) {
            showBanner("TUTORIAL: ZERO DEATH PENALTY", 0xFF00F5FF, 3.0f);
        } else {
            showBanner("LV " + level + " • " + activeTheme.name, activeTheme.accentColor, 2.8f);
        }
    }

    private void startEndlessWorld(int worldId) {
        isEndlessMode = true;
        activeConfig = LevelConfig.forEndless(worldId);
        activeTheme = WorldTheme.forWorldId(activeConfig.worldId);
        beginRunInternal();
        showBanner("ENDLESS • " + activeTheme.name, activeTheme.accentColor, 2.8f);
    }

    private void beginRunInternal() {
        obstacles.clear();
        shards.clear();
        powerUps.clear();
        for (Particle p : particles) {
            p.active = false;
        }
        for (FloatingText ft : floatingTexts) {
            ft.active = false;
        }

        shopOpen = false;
        selectorOpen = false;
        portalSpawned = false;
        earnedStars = 0;
        damageTakenCount = 0;

        tutorialStage = 0;
        tutorialProgress = 0;

        distanceMeters = 0f;
        distanceScore = 0f;
        runShards = 0;
        bonusScore = 0;
        totalScore = 0;
        runBanked = false;
        newBestAchieved = false;
        comboCount = 0;
        comboTimer = 0f;
        multiplier = 1;

        shieldTimer = 0f;
        shieldMaxDur = shop.getShieldDuration();
        magnetTimer = 0f;
        magnetMaxDur = shop.getMagnetDuration();
        overdriveTimer = 0f;
        overdriveMaxDur = shop.getOverdriveDuration();
        slowMoTimer = 0f;
        slowMoMaxDur = shop.getSlowMoDuration();
        jetpackTimer = 0f;
        jetpackMaxDur = shop.getJetpackDuration();
        doubleJumpTimer = 0f;
        doubleJumpMaxDur = shop.getDoubleJumpDuration();

        quicksandSlowTimer = 0f;
        iceSurgeTimer = 0f;
        glitchPulseTimer = 0f;

        baseSpeed = activeConfig.baseSpeed;
        speed = baseSpeed;
        invulnTimer = 0f;
        shakeTimer = 0f;

        resetPlayerPose();
        nextSpawnX = vw + 180f;
        waveCounter = 0;
        state = STATE_PLAYING;
        stateTimer = 0f;
    }

    private void bankRunDiamonds() {
        if (!runBanked && runShards > 0) {
            runBanked = true;
            totalShardsBank += runShards;
            prefs.edit().putInt(KEY_TOTAL_SHARDS, totalShardsBank).apply();
        }
    }

    private void resetPlayerPose() {
        playerY = groundY;
        prevPlayerY = groundY;
        playerVy = 0f;
        onGround = true;
        jumpsLeft = (doubleJumpTimer > 0f) ? 2 : 1;
        coyoteTimer = 0f;
        jumpBufferTimer = 0f;
        slideTimer = 0f;
        holdingSlideBtn = false;
        fastFalling = false;
        squashX = 1f;
        squashY = 1f;
        spinAngle = 0f;
        resetScarf();
    }

    private void resetScarf() {
        for (int i = 0; i < SCARF_NODES; i++) {
            scarfX[i] = playerX - i * 11f;
            scarfY[i] = playerY - 56f;
        }
    }

    private void showBanner(String msg, int color, float duration) {
        bannerText = msg;
        bannerColor = color;
        bannerTimer = duration;
        bannerMaxTimer = duration;
    }

    private void update(float dt) {
        stateTimer += dt;
        shop.update(dt);
        sound.setBgmDucked(state == STATE_PAUSED || shopOpen || selectorOpen);

        if (bannerTimer > 0f) {
            bannerTimer = Math.max(0f, bannerTimer - dt);
        }
        if (shakeTimer > 0f) {
            shakeTimer = Math.max(0f, shakeTimer - dt);
        }
        if (glitchPulseTimer > 0f) {
            glitchPulseTimer = Math.max(0f, glitchPulseTimer - dt);
        }

        if (state == STATE_TITLE) {
            speed = 420f;
            parallax.update(dt, speed);
            runAnim += dt * 11f;
            updateScarf(dt, false);
            emitSkinTrailParticles(dt);
            updateParticles(dt);
            return;
        }

        if (state == STATE_PAUSED) {
            return;
        }

        if (state == STATE_GAME_OVER || state == STATE_LEVEL_COMPLETE) {
            parallax.update(dt, 60f);
            updateParticles(dt);
            updateFloatingTexts(dt);
            return;
        }

        // STATE_PLAYING
        if (invulnTimer > 0f) {
            invulnTimer = Math.max(0f, invulnTimer - dt);
        }
        if (shieldTimer > 0f) {
            shieldTimer = Math.max(0f, shieldTimer - dt);
        }
        if (magnetTimer > 0f) {
            magnetTimer = Math.max(0f, magnetTimer - dt);
        }
        if (overdriveTimer > 0f) {
            overdriveTimer = Math.max(0f, overdriveTimer - dt);
        }
        if (slowMoTimer > 0f) {
            slowMoTimer = Math.max(0f, slowMoTimer - dt);
        }
        if (jetpackTimer > 0f) {
            jetpackTimer = Math.max(0f, jetpackTimer - dt);
        }
        if (doubleJumpTimer > 0f) {
            doubleJumpTimer = Math.max(0f, doubleJumpTimer - dt);
        }
        if (quicksandSlowTimer > 0f) {
            quicksandSlowTimer = Math.max(0f, quicksandSlowTimer - dt);
        }
        if (iceSurgeTimer > 0f) {
            iceSurgeTimer = Math.max(0f, iceSurgeTimer - dt);
        }
        if (comboTimer > 0f) {
            comboTimer -= dt;
            if (comboTimer <= 0f) {
                comboCount = 0;
                multiplier = 1;
            }
        }

        baseSpeed = activeConfig.baseSpeed + Math.min(540f, distanceMeters * activeConfig.speedScale);
        float mult = 1.0f;
        if (jetpackTimer > 0f) {
            mult *= 1.55f;
        } else {
            if (overdriveTimer > 0f) {
                mult *= 1.15f;
            }
            if (slowMoTimer > 0f) {
                mult *= 0.60f; // 40% slower obstacle speed
            }
            if (quicksandSlowTimer > 0f) {
                mult *= 0.62f;
            } else if (iceSurgeTimer > 0f) {
                mult *= 1.38f;
            }
        }
        speed = baseSpeed * mult;

        float distStep = (speed * dt) / 36f;
        distanceMeters += distStep;
        distanceScore += distStep * (overdriveTimer > 0f ? 2f : 1f);
        totalScore = (int) distanceScore + runShards * 10 + bonusScore;

        parallax.update(dt, speed);
        updatePlayer(dt);
        updateScarf(dt, slideTimer > 0f);
        emitSkinTrailParticles(dt);
        spawnWavesIfNeeded();
        updateWorldEntities(dt);
        updateParticles(dt);
        updateFloatingTexts(dt);
    }

    private void emitSkinTrailParticles(float dt) {
        int skin = shop.getEquippedSkin();
        trailParticleAccum += dt;
        float rate = (skin == ShopManager.SKIN_SOLAR_GOLD) ? 0.025f : 0.055f;
        if (trailParticleAccum < rate) {
            return;
        }
        trailParticleAccum = 0f;

        int node = 2 + rng.nextInt(SCARF_NODES - 3);
        float tx = scarfX[node];
        float ty = scarfY[node];

        if (skin == ShopManager.SKIN_SOLAR_GOLD) {
            int flameCol = rng.nextBoolean() ? 0xFFFFD100 : 0xFFFF5500;
            spawnSpark(tx, ty + (rng.nextFloat() - 0.5f) * 6f,
                    -speed * 0.45f - rng.nextFloat() * 80f,
                    -70f - rng.nextFloat() * 110f,
                    flameCol, 5.5f + rng.nextFloat() * 3f, 0.34f, false);
        } else if (skin == ShopManager.SKIN_CRIMSON_SHADOW) {
            int boltCol = rng.nextBoolean() ? 0xFFFF2A4B : 0xFFFFFFFF;
            spawnSpark(tx, ty + (rng.nextFloat() - 0.5f) * 14f,
                    -speed * 0.35f, (rng.nextFloat() - 0.5f) * 180f,
                    boltCol, 3.8f, 0.20f, false);
        } else if (skin == ShopManager.SKIN_VOID_MATRIX) {
            int glitchCol = (rng.nextInt(4) == 0) ? 0xFF00F5FF : 0xFF00FF66;
            spawnSpark(tx + (rng.nextFloat() - 0.5f) * 8f,
                    ty + (rng.nextFloat() - 0.5f) * 16f,
                    -speed * 0.38f, 0f,
                    glitchCol, 5.5f, 0.25f, true);
        }
    }

    private void updatePlayer(float dt) {
        prevPlayerY = playerY;

        if (coyoteTimer > 0f) {
            coyoteTimer = Math.max(0f, coyoteTimer - dt);
        }
        if (jumpBufferTimer > 0f) {
            jumpBufferTimer = Math.max(0f, jumpBufferTimer - dt);
        }

        int skin = shop.getEquippedSkin();
        int skinAccent = ShopManager.SKIN_ACCENT[skin];

        if (slideTimer > 0f) {
            if (!holdingSlideBtn || slideTimer < 0.08f) {
                slideTimer -= dt;
            }
            if (onGround) {
                stepDustAccum += dt;
                if (stepDustAccum > 0.032f) {
                    stepDustAccum = 0f;
                    spawnSpark(playerX - 18f, groundY - 4f, -speed * 0.35f - rng.nextFloat() * 140f,
                            -40f - rng.nextFloat() * 90f, skinAccent, 4.5f, 0.26f, false);
                }
            }
        }

        squashX += (1f - squashX) * Math.min(1f, dt * 14f);
        squashY += (1f - squashY) * Math.min(1f, dt * 14f);

        if (spinAngle > 0f) {
            spinAngle += dt * 760f;
            if (spinAngle >= 360f) {
                spinAngle = 0f;
            }
        }

        // Jetpack flight physics overrides gravity while active
        if (jetpackTimer > 0f) {
            onGround = false;
            slideTimer = 0f;
            fastFalling = false;
            float targetHoverY = holdingJump ? (groundY - 255f) : (groundY - 128f);
            float diff = targetHoverY - playerY;
            playerVy = Math.max(-680f, Math.min(620f, diff * 6.5f));
            playerY += playerVy * dt;
            if (playerY > groundY - 4f) {
                playerY = groundY - 4f;
            }
            if (playerY < 110f) {
                playerY = 110f;
            }
            if (rng.nextFloat() < 0.85f) {
                int fCol = rng.nextBoolean() ? 0xFFFF6A00 : 0xFFFFD100;
                spawnSpark(playerX - 16f, playerY - 18f, -speed * 0.65f, 180f + rng.nextFloat() * 150f,
                        fCol, 6.5f, 0.28f, false);
            }
            return;
        }

        if (!onGround) {
            playerVy += GRAVITY * dt;
            playerY += playerVy * dt;
        } else {
            runAnim += dt * (speed / 38f);
            stepDustAccum += dt;
            if (stepDustAccum > 0.11f && slideTimer <= 0f) {
                stepDustAccum = 0f;
                spawnSpark(playerX - 12f, groundY - 2f, -speed * 0.28f, -25f - rng.nextFloat() * 45f,
                        skinAccent, 4f, 0.22f, false);
            }
        }

        // Check if runner walked off a platform, hover-car roof, or train car roof
        if (onGround && playerY < groundY - 1f) {
            boolean supported = false;
            float pLeft = playerX - 18f;
            float pRight = playerX + 18f;
            for (Obstacle obs : obstacles) {
                if (isLandableTop(obs.kind)
                        && Math.abs(playerY - obs.y) <= 6f
                        && pRight > obs.x + 6f && pLeft < obs.x + obs.width - 6f) {
                    supported = true;
                    break;
                }
            }
            if (!supported) {
                onGround = false;
                coyoteTimer = COYOTE_TIME;
            }
        }

        // Landing on landable surfaces (platforms, hover-cars, train cars)
        if (!onGround && playerVy >= 0f) {
            float pLeft = playerX - 18f;
            float pRight = playerX + 18f;
            for (Obstacle obs : obstacles) {
                if (isLandableTop(obs.kind)
                        && prevPlayerY <= obs.y + 16f
                        && playerY >= obs.y
                        && pRight > obs.x + 6f && pLeft < obs.x + obs.width - 6f) {
                    landOnSurface(obs.y);
                    if (obs.kind == GameEntities.OBS_HOVER_CAR && !obs.bonusClaimed) {
                        obs.bonusClaimed = true;
                        int pts = (overdriveTimer > 0f) ? 300 : 150;
                        bonusScore += pts;
                        spawnFloatingText("HOVER-CAR +" + pts + "!", obs.x + obs.width * 0.5f, obs.y - 24f, 0xFF00F5FF);
                        sound.playPowerUp();
                    }
                    break;
                }
            }
        }

        // Main ground landing
        if (playerY >= groundY) {
            if (!onGround) {
                landOnSurface(groundY);
            } else {
                playerY = groundY;
            }
        }

        if (jumpBufferTimer > 0f && (onGround || coyoteTimer > 0f)) {
            performJump();
        }

        if (overdriveTimer > 0f && rng.nextFloat() < 0.55f) {
            spawnSpark(playerX - 24f, playerY - 20f - rng.nextFloat() * 50f,
                    -speed * 0.8f, (rng.nextFloat() - 0.5f) * 40f,
                    0xFFFF38B8, 5f, 0.24f, false);
        }
    }

    private static boolean isLandableTop(int kind) {
        return kind == GameEntities.OBS_PLATFORM
                || kind == GameEntities.OBS_HOVER_CAR
                || kind == GameEntities.OBS_TRAIN_CAR;
    }

    private void landOnSurface(float surfaceY) {
        playerY = surfaceY;
        playerVy = 0f;
        onGround = true;
        jumpsLeft = (doubleJumpTimer > 0f) ? 2 : 1;
        spinAngle = 0f;
        coyoteTimer = 0f;

        if (fastFalling) {
            fastFalling = false;
            squashX = 1.38f;
            squashY = 0.65f;
            triggerShake(0.11f, 7f);
            sound.playSlam();
            int col = ShopManager.SKIN_ACCENT[shop.getEquippedSkin()];
            for (int i = 0; i < 10; i++) {
                float vx = (rng.nextFloat() - 0.5f) * 340f - speed * 0.15f;
                float vy = -60f - rng.nextFloat() * 190f;
                spawnSpark(playerX, surfaceY - 2f, vx, vy, col, 5.5f, 0.32f, false);
            }
            if (holdingSlideBtn) {
                slideTimer = SLIDE_DURATION;
            }
        } else {
            squashX = 1.18f;
            squashY = 0.84f;
        }
    }

    private void triggerJumpInput() {
        if (jetpackTimer > 0f) {
            return;
        }
        if (onGround || coyoteTimer > 0f) {
            performJump();
        } else if (doubleJumpTimer > 0f && jumpsLeft > 0) {
            performDoubleJump();
        } else {
            jumpBufferTimer = JUMP_BUFFER_TIME;
        }
    }

    private void performJump() {
        slideTimer = 0f;
        fastFalling = false;
        onGround = false;
        coyoteTimer = 0f;
        jumpBufferTimer = 0f;
        playerVy = JUMP_VEL;
        jumpsLeft = (doubleJumpTimer > 0f) ? 1 : 0;
        squashX = 0.78f;
        squashY = 1.24f;
        sound.playJump();
        for (int i = 0; i < 6; i++) {
            spawnSpark(playerX - 8f, playerY - 2f,
                    -speed * 0.25f + (rng.nextFloat() - 0.5f) * 140f,
                    -30f - rng.nextFloat() * 90f,
                    0xFFFFFFFF, 4.5f, 0.28f, false);
        }
    }

    private void performDoubleJump() {
        slideTimer = 0f;
        fastFalling = false;
        playerVy = DOUBLE_JUMP_VEL;
        jumpsLeft = 0;
        spinAngle = 1f;
        squashX = 0.84f;
        squashY = 1.18f;
        sound.playDoubleJump();
        spawnRing(playerX, playerY - 12f, 0xFF39FF14, 0.32f);
        for (int i = 0; i < 8; i++) {
            spawnSpark(playerX, playerY - 12f,
                    -speed * 0.2f + (rng.nextFloat() - 0.5f) * 180f,
                    80f + rng.nextFloat() * 160f,
                    0xFF39FF14, 5f, 0.30f, false);
        }
    }

    private void triggerSlideOrSlam() {
        if (jetpackTimer > 0f) {
            return;
        }
        if (onGround) {
            if (slideTimer <= 0f) {
                sound.playSlide();
            }
            slideTimer = SLIDE_DURATION;
            squashX = 1.28f;
            squashY = 0.72f;
        } else {
            fastFalling = true;
            slideTimer = SLIDE_DURATION * 0.8f;
            playerVy = Math.max(playerVy, FAST_FALL_VEL);
            sound.playSlide();
        }
    }

    private void updateScarf(float dt, boolean sliding) {
        float anchorX = playerX - 8f;
        float anchorY = sliding ? (playerY - 24f) : (playerY - 58f);
        scarfX[0] = anchorX;
        scarfY[0] = anchorY;
        float segLen = 11f;
        for (int i = 1; i < SCARF_NODES; i++) {
            float targetX = scarfX[i - 1] - segLen;
            float flutter = (float) Math.sin(runAnim * 1.4f + i * 0.9f) * (sliding ? 2.5f : 5.5f);
            float targetY = scarfY[i - 1] + flutter * 0.35f;
            float follow = Math.min(1f, dt * 24f);
            scarfX[i] += (targetX - scarfX[i]) * follow - speed * dt * 0.04f;
            scarfY[i] += (targetY - scarfY[i]) * follow;
            float dx = scarfX[i] - scarfX[i - 1];
            float dy = scarfY[i] - scarfY[i - 1];
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d > segLen * 1.3f && d > 0.001f) {
                float s = (segLen * 1.3f) / d;
                scarfX[i] = scarfX[i - 1] + dx * s;
                scarfY[i] = scarfY[i - 1] + dy * s;
            }
        }
    }

    private void spawnWavesIfNeeded() {
        if (!isEndlessMode && !portalSpawned && distanceMeters >= activeConfig.targetDistanceMeters - 28f) {
            portalSpawned = true;
            Obstacle portal = new Obstacle();
            portal.set(GameEntities.OBS_FINISH_PORTAL, Math.max(nextSpawnX, vw + 140f),
                    groundY - 150f, 64f, 150f, 0f);
            obstacles.add(portal);
            return;
        }
        if (portalSpawned) {
            return;
        }
        while (nextSpawnX < vw + 440f) {
            if (activeConfig.isTutorial) {
                spawnTutorialWave(nextSpawnX);
            } else {
                spawnWorldWave(nextSpawnX);
            }
        }
    }

    private void spawnTutorialWave(float sx) {
        waveCounter++;
        float gap = speed * 1.05f;
        float waveW = 120f;

        if (tutorialStage == 0) {
            Obstacle spike = new Obstacle();
            spike.set(GameEntities.OBS_SPIKE, sx, groundY - 52f, 44f, 52f, 0f);
            obstacles.add(spike);
            spawnCoinArc(sx + 22f, groundY - 145f, 3, 40f, 32f);
        } else if (tutorialStage == 1) {
            Obstacle vine = new Obstacle();
            vine.set(GameEntities.OBS_HANGING_VINE, sx, 0f, 44f, groundY - 50f, 0f);
            obstacles.add(vine);
            spawnCoinLine(sx - 24f, groundY - 26f, 4, 34f);
        } else if (tutorialStage == 2) {
            spawnCoinArc(sx + 80f, groundY - 135f, 5, 42f, 50f);
            spawnCoinLine(sx + 10f, groundY - 32f, 4, 42f);
            waveW = 240f;
        } else {
            int kind = (waveCounter % 2 == 0) ? GameEntities.POWER_DOUBLE_JUMP : GameEntities.POWER_MAGNET;
            PowerUp pu = new PowerUp();
            pu.set(kind, sx + 20f, groundY - 125f);
            powerUps.add(pu);
            spawnCoinLine(sx + 95f, groundY - 90f, 5, 40f);
            waveW = 280f;
            tutorialProgress++;
        }
        nextSpawnX = sx + waveW + gap;
    }

    private void spawnWorldWave(float sx) {
        waveCounter++;
        float gap = speed * (0.62f + rng.nextFloat() * 0.30f) * activeConfig.gapScale;
        gap = Math.max(speed * 0.48f, gap);

        int worldId = activeTheme.id;
        int roll = rng.nextInt(10);
        float waveW = 110f;

        // Every ~5 waves, spawn a generous diamond cluster or elevated platform route
        if (roll == 0) {
            for (int i = 0; i < 6; i++) {
                float cy = groundY - 56f - (float) Math.sin(i * 0.6f) * 58f;
                addShard(sx + i * 44f, cy, i * 0.5f);
            }
            waveW = 250f;
        } else if (roll == 1) {
            // Platform bridge with diamond line & ground hazard
            float platW = 230f;
            Obstacle plat = new Obstacle();
            plat.set(GameEntities.OBS_PLATFORM, sx, groundY - 130f, platW, 20f, 0f);
            obstacles.add(plat);
            Obstacle low = new Obstacle();
            low.set(baseHazardForWorld(worldId), sx + 92f, groundY - 52f, 44f, 52f, 0f);
            obstacles.add(low);
            spawnCoinLine(sx + 24f, groundY - 162f, 5, 44f);
            waveW = platW + 30f;
        } else {
            waveW = spawnSignatureHazard(worldId, sx, roll);
        }

        // Spawn collectible power-up orbs randomly (all 6 types!)
        if (waveCounter % 5 == 0 || (waveCounter > 2 && rng.nextFloat() < 0.16f)) {
            int kind = 1 + rng.nextInt(6);
            PowerUp pu = new PowerUp();
            pu.set(kind, sx + waveW + gap * 0.42f, groundY - (115f + rng.nextFloat() * 60f));
            powerUps.add(pu);
        }

        nextSpawnX = sx + waveW + gap;
    }

    private float spawnSignatureHazard(int worldId, float sx, int roll) {
        switch (worldId) {
            case WorldTheme.WORLD_JUNGLE: {
                if (roll % 2 == 0) {
                    Obstacle vine = new Obstacle();
                    vine.set(GameEntities.OBS_HANGING_VINE, sx, 0f, 46f, groundY - 50f, 0f);
                    obstacles.add(vine);
                    spawnCoinLine(sx - 28f, groundY - 26f, 4, 34f);
                    return 95f;
                } else {
                    Obstacle log = new Obstacle();
                    log.set(GameEntities.OBS_ROLLING_LOG, sx + 80f, groundY - 52f, 52f, 52f, 0f);
                    log.vx = -135f;
                    obstacles.add(log);
                    spawnCoinArc(sx + 20f, groundY - 150f, 4, 40f, 38f);
                    return 120f;
                }
            }
            case WorldTheme.WORLD_DESERT: {
                if (roll % 2 == 0) {
                    Obstacle cactus = new Obstacle();
                    cactus.set(GameEntities.OBS_CACTUS, sx, groundY - 88f, 44f, 88f, 0f);
                    obstacles.add(cactus);
                    spawnCoinArc(sx + 22f, groundY - 185f, 5, 40f, 48f);
                    return 95f;
                } else {
                    Obstacle sand = new Obstacle();
                    sand.set(GameEntities.OBS_QUICKSAND, sx, groundY - 6f, 165f, 20f, 0f);
                    obstacles.add(sand);
                    spawnCoinLine(sx + 25f, groundY - 115f, 4, 38f);
                    return 175f;
                }
            }
            case WorldTheme.WORLD_MOUNTAIN: {
                if (roll % 2 == 0) {
                    Obstacle rock = new Obstacle();
                    rock.set(GameEntities.OBS_ROCK_SPIKE, sx, groundY - 58f, 48f, 58f, 0f);
                    obstacles.add(rock);
                    spawnCoinArc(sx + 24f, groundY - 155f, 4, 38f, 40f);
                    return 95f;
                } else {
                    Obstacle boulder = new Obstacle();
                    boulder.set(GameEntities.OBS_FALLING_BOULDER, sx, -64f, 56f, 56f, 0f);
                    boulder.timer = 0.58f;
                    obstacles.add(boulder);
                    spawnCoinLine(sx - 50f, groundY - 26f, 3, 36f);
                    return 120f;
                }
            }
            case WorldTheme.WORLD_SNOW: {
                if (roll % 2 == 0) {
                    Obstacle ice = new Obstacle();
                    ice.set(GameEntities.OBS_ICE_PATCH, sx, groundY - 4f, 175f, 16f, 0f);
                    obstacles.add(ice);
                    Obstacle ball = new Obstacle();
                    ball.set(GameEntities.OBS_SNOWBALL, sx + 320f, groundY - 56f, 56f, 56f, 0f);
                    ball.vx = -140f;
                    obstacles.add(ball);
                    spawnCoinArc(sx + 230f, groundY - 155f, 4, 42f, 40f);
                    return 310f;
                } else {
                    Obstacle ball = new Obstacle();
                    ball.set(GameEntities.OBS_SNOWBALL, sx + 80f, groundY - 56f, 56f, 56f, 0f);
                    ball.vx = -150f;
                    obstacles.add(ball);
                    spawnCoinArc(sx + 20f, groundY - 155f, 4, 40f, 38f);
                    return 120f;
                }
            }
            case WorldTheme.WORLD_SEA: {
                if (roll % 2 == 0) {
                    Obstacle shark = new Obstacle();
                    shark.set(GameEntities.OBS_LEAPING_SHARK, sx, groundY + 12f, 76f, 42f, 0f);
                    obstacles.add(shark);
                    spawnCoinArc(sx - 20f, groundY - 190f, 4, 40f, 35f);
                    return 130f;
                } else {
                    Obstacle coral = new Obstacle();
                    coral.set(GameEntities.OBS_CORAL_SPIKE, sx, groundY - 62f, 46f, 62f, 0f);
                    obstacles.add(coral);
                    spawnCoinArc(sx + 23f, groundY - 160f, 4, 38f, 42f);
                    return 95f;
                }
            }
            case WorldTheme.WORLD_CYBERPUNK: {
                if (roll % 3 == 0) {
                    Obstacle car = new Obstacle();
                    car.set(GameEntities.OBS_HOVER_CAR, sx + 90f, groundY - 72f, 142f, 58f, 0f);
                    car.vx = -165f;
                    obstacles.add(car);
                    spawnCoinLine(sx + 20f, groundY - 150f, 4, 42f);
                    return 190f;
                } else if (roll % 2 == 0) {
                    Obstacle drone = new Obstacle();
                    drone.set(GameEntities.OBS_HOVER_DRONE, sx, groundY - 94f, 78f, 44f, 0f);
                    obstacles.add(drone);
                    spawnCoinLine(sx - 20f, groundY - 26f, 4, 34f);
                    return 100f;
                } else {
                    Obstacle bar = new Obstacle();
                    bar.set(GameEntities.OBS_TALL_BARRIER, sx, groundY - 96f, 42f, 96f, 0f);
                    obstacles.add(bar);
                    spawnCoinArc(sx + 21f, groundY - 195f, 4, 42f, 46f);
                    return 95f;
                }
            }
            case WorldTheme.WORLD_COWBOY: {
                if (roll % 2 == 0) {
                    Obstacle train = new Obstacle();
                    train.set(GameEntities.OBS_TRAIN_CAR, sx, groundY - 88f, 330f, 88f, 0f);
                    obstacles.add(train);
                    spawnCoinLine(sx + 35f, groundY - 122f, 6, 48f);
                    return 345f;
                } else {
                    Obstacle weed = new Obstacle();
                    weed.set(GameEntities.OBS_TUMBLEWEED, sx + 90f, groundY - 48f, 48f, 48f, 26f);
                    weed.vx = -215f;
                    obstacles.add(weed);
                    spawnCoinArc(sx + 10f, groundY - 155f, 4, 40f, 38f);
                    return 125f;
                }
            }
            case WorldTheme.WORLD_GHOST: {
                if (roll % 2 == 0) {
                    Obstacle ghost = new Obstacle();
                    ghost.set(GameEntities.OBS_GHOST_BLOCK, sx, groundY - 76f, 64f, 76f, 0f);
                    ghost.phase = rng.nextFloat() * 6.28f;
                    obstacles.add(ghost);
                    spawnCoinLine(sx - 10f, groundY - 140f, 3, 42f);
                    return 100f;
                } else {
                    Obstacle tomb = new Obstacle();
                    tomb.set(GameEntities.OBS_TOMBSTONE, sx, groundY - 64f, 46f, 64f, 0f);
                    obstacles.add(tomb);
                    spawnCoinArc(sx + 23f, groundY - 165f, 4, 38f, 42f);
                    return 95f;
                }
            }
            case WorldTheme.WORLD_GLITCH: {
                if (roll % 2 == 0) {
                    Obstacle glitch = new Obstacle();
                    glitch.set(GameEntities.OBS_GLITCH_BLOCK, sx, groundY - 70f, 56f, 70f, 0f);
                    obstacles.add(glitch);
                    spawnCoinArc(sx + 28f, groundY - 175f, 4, 40f, 42f);
                    return 105f;
                } else {
                    Obstacle drone = new Obstacle();
                    drone.set(GameEntities.OBS_HOVER_DRONE, sx, groundY - 94f, 80f, 44f, 0f);
                    obstacles.add(drone);
                    spawnCoinLine(sx - 20f, groundY - 26f, 4, 34f);
                    return 100f;
                }
            }
            default: {
                // World 9: HELL & DEVIL
                if (roll % 2 == 0) {
                    Obstacle geyser = new Obstacle();
                    geyser.set(GameEntities.OBS_LAVA_GEYSER, sx, groundY - 24f, 54f, 24f, 0f);
                    geyser.phase = rng.nextFloat() * 6.28f;
                    obstacles.add(geyser);
                    spawnCoinArc(sx + 27f, groundY - 195f, 4, 40f, 38f);
                    return 100f;
                } else {
                    boolean high = (roll % 3 == 0);
                    float fy = high ? (groundY - 94f) : (groundY - 46f);
                    Obstacle fb = new Obstacle();
                    fb.set(GameEntities.OBS_FIREBALL, sx + 110f, fy, 52f, 36f, 0f);
                    fb.vx = -240f;
                    obstacles.add(fb);
                    spawnCoinLine(sx, high ? groundY - 26f : groundY - 145f, 4, 38f);
                    return 135f;
                }
            }
        }
    }

    private static int baseHazardForWorld(int worldId) {
        switch (worldId) {
            case WorldTheme.WORLD_MOUNTAIN:
                return GameEntities.OBS_ROCK_SPIKE;
            case WorldTheme.WORLD_SEA:
                return GameEntities.OBS_CORAL_SPIKE;
            case WorldTheme.WORLD_GHOST:
                return GameEntities.OBS_TOMBSTONE;
            default:
                return GameEntities.OBS_SPIKE;
        }
    }

    private void spawnCoinArc(float centerX, float peakY, int count, float stepX, float drop) {
        float startX = centerX - (count - 1) * stepX * 0.5f;
        for (int i = 0; i < count; i++) {
            float norm = (count == 1) ? 0f : (2f * i / (count - 1) - 1f);
            float y = peakY + norm * norm * drop;
            addShard(startX + i * stepX, y, i * 0.4f);
        }
    }

    private void spawnCoinLine(float startX, float y, int count, float stepX) {
        for (int i = 0; i < count; i++) {
            addShard(startX + i * stepX, y, i * 0.4f);
        }
    }

    private void addShard(float x, float y, float phase) {
        Shard s = new Shard();
        s.set(x, y, phase);
        shards.add(s);
    }

    private void updateWorldEntities(float dt) {
        float dx = speed * dt;
        nextSpawnX -= dx;

        boolean sliding = slideTimer > 0f;
        float hitW = sliding ? 52f : 32f;
        float hitH = sliding ? 34f : 72f;
        float pLeft = playerX - hitW * 0.5f;
        float pRight = playerX + hitW * 0.5f;
        float pTop = playerY - hitH;
        float pBottom = playerY - 3f;

        Iterator<Obstacle> obsIt = obstacles.iterator();
        while (obsIt.hasNext()) {
            Obstacle o = obsIt.next();
            o.x -= dx;
            o.x += o.vx * dt;

            // Per-obstacle dynamic behaviors
            if (o.kind == GameEntities.OBS_ROLLING_LOG || o.kind == GameEntities.OBS_SNOWBALL) {
                o.phase += dt * 7.5f;
            } else if (o.kind == GameEntities.OBS_TUMBLEWEED) {
                o.phase += dt * 8.5f;
                o.y = o.baseY - Math.abs((float) Math.sin(o.phase * 0.8f)) * o.amp;
            } else if (o.kind == GameEntities.OBS_FALLING_BOULDER) {
                if (o.x < vw - 40f) {
                    if (o.timer > 0f) {
                        o.timer -= dt;
                    } else if (o.y < groundY - o.height) {
                        o.vy += 2250f * dt;
                        o.y += o.vy * dt;
                        if (o.y >= groundY - o.height) {
                            o.y = groundY - o.height;
                            o.vy = 0f;
                            triggerShake(0.08f, 5f);
                            for (int i = 0; i < 6; i++) {
                                spawnSpark(o.x + o.width * 0.5f, groundY - 4f,
                                        (rng.nextFloat() - 0.5f) * 240f,
                                        -60f - rng.nextFloat() * 120f,
                                        0xFFA6C8FF, 5f, 0.30f, false);
                            }
                        }
                    }
                }
            } else if (o.kind == GameEntities.OBS_LEAPING_SHARK) {
                if (o.x < vw - 30f && !o.bonusClaimed && o.vy == 0f && o.y >= groundY) {
                    o.vy = -880f;
                }
                if (o.vy != 0f || o.y < groundY + 10f) {
                    o.vy += 1550f * dt;
                    o.y += o.vy * dt;
                    if (o.y > groundY + 24f && o.vy > 0f) {
                        o.y = groundY + 24f;
                        o.vy = 0f;
                    }
                }
            } else if (o.kind == GameEntities.OBS_GHOST_BLOCK) {
                o.phase += dt * 2.5f;
                o.solid = Math.sin(o.phase) >= 0f;
            } else if (o.kind == GameEntities.OBS_GLITCH_BLOCK) {
                o.timer += dt;
                if (o.timer >= 0.24f) {
                    o.timer = 0f;
                    o.y = o.baseY + (rng.nextFloat() - 0.5f) * 20f;
                }
                if (!o.bonusClaimed && o.x < vw * 0.72f && o.x > playerX + 60f) {
                    o.bonusClaimed = true;
                    glitchPulseTimer = 0.28f;
                }
            } else if (o.kind == GameEntities.OBS_LAVA_GEYSER) {
                o.phase += dt * 3.1f;
                float cycle = Math.max(0f, (float) Math.sin(o.phase));
                o.height = 24f + cycle * 96f;
                o.y = groundY - o.height;
            } else if (o.kind == GameEntities.OBS_PULSE_ORB) {
                o.phase += dt * 3.4f;
                o.y = o.baseY + (float) Math.sin(o.phase) * o.amp;
            }

            if (o.x + o.width < -140f) {
                obsIt.remove();
                continue;
            }

            // Finish portal check
            if (o.kind == GameEntities.OBS_FINISH_PORTAL) {
                if (pRight > o.x + 12f) {
                    triggerLevelComplete();
                    return;
                }
                continue;
            }

            // Bonus checks when runner passes cleanly over Leaping Shark or Hover-Car
            if (!o.passed && o.x + o.width < playerX - 18f) {
                o.passed = true;
                if (o.kind == GameEntities.OBS_LEAPING_SHARK && !o.bonusClaimed && pBottom < o.y + o.height) {
                    o.bonusClaimed = true;
                    int pts = (overdriveTimer > 0f) ? 200 : 100;
                    bonusScore += pts;
                    spawnFloatingText("SHARK CLEAR +" + pts + "!", playerX, playerY - 95f, 0xFF52FFEE);
                } else if (o.kind == GameEntities.OBS_HOVER_CAR && !o.bonusClaimed && pBottom <= o.y + 24f) {
                    o.bonusClaimed = true;
                    int pts = (overdriveTimer > 0f) ? 300 : 150;
                    bonusScore += pts;
                    spawnFloatingText("HOVER-CAR +" + pts + "!", playerX, playerY - 95f, 0xFF00F5FF);
                }
                if (activeConfig.isTutorial) {
                    onTutorialObstacleCleared(o.kind);
                }
            }

            if (o.kind == GameEntities.OBS_PLATFORM) {
                continue;
            }

            // Non-lethal ground patches: Desert Quicksand & Snow Ice Patch
            if (o.kind == GameEntities.OBS_QUICKSAND) {
                if (onGround && jetpackTimer <= 0f && overdriveTimer <= 0f
                        && pRight > o.x + 12f && pLeft < o.x + o.width - 12f
                        && Math.abs(playerY - groundY) < 12f) {
                    quicksandSlowTimer = 1.35f;
                    if (!o.bonusClaimed) {
                        o.bonusClaimed = true;
                        sound.playDebuff();
                        spawnFloatingText("QUICKSAND! SLOW", playerX, playerY - 88f, 0xFFFFB830);
                    }
                }
                continue;
            }
            if (o.kind == GameEntities.OBS_ICE_PATCH) {
                if (onGround && pRight > o.x + 12f && pLeft < o.x + o.width - 12f
                        && Math.abs(playerY - groundY) < 12f) {
                    iceSurgeTimer = 1.25f;
                    if (!o.bonusClaimed) {
                        o.bonusClaimed = true;
                        sound.playSlide();
                        spawnFloatingText("ICE SURGE!", playerX, playerY - 88f, 0xFFB8F2FF);
                    }
                }
                continue;
            }

            // Ghost block is passable while transparent
            if (o.kind == GameEntities.OBS_GHOST_BLOCK && !o.solid) {
                continue;
            }

            // Hover-car & Train Car allow running on top safely
            if ((o.kind == GameEntities.OBS_HOVER_CAR || o.kind == GameEntities.OBS_TRAIN_CAR)
                    && pBottom <= o.y + 18f) {
                continue;
            }

            float inset = 6f;
            if (pRight > o.x + inset && pLeft < o.x + o.width - inset
                    && pBottom > o.y + inset && pTop < o.y + o.height - inset) {
                if (jetpackTimer > 0f || overdriveTimer > 0f) {
                    obsIt.remove();
                    int pts = (jetpackTimer > 0f ? 75 : 50) * (overdriveTimer > 0f && jetpackTimer > 0f ? 2 : 1);
                    bonusScore += pts;
                    triggerShake(0.10f, 6f);
                    sound.playShieldBreak();
                    int burstCol = jetpackTimer > 0f ? 0xFFFF6A00 : 0xFFFF38B8;
                    spawnFloatingText("SMASH +" + pts, o.x + o.width * 0.5f, o.y, burstCol);
                    for (int i = 0; i < 14; i++) {
                        spawnSpark(o.x + o.width * 0.5f, o.y + o.height * 0.5f,
                                (rng.nextFloat() - 0.5f) * 480f,
                                (rng.nextFloat() - 0.5f) * 480f,
                                burstCol, 6f, 0.42f, false);
                    }
                } else if (invulnTimer <= 0f) {
                    if (activeConfig.isTutorial) {
                        // Zero death penalty in Tutorial
                        invulnTimer = 1.15f;
                        obsIt.remove();
                        triggerShake(0.12f, 6f);
                        sound.playDebuff();
                        spawnFloatingText(tutorialStage == 1 ? "SLIDE UNDER VINES!" : "TAP TO JUMP!",
                                playerX, playerY - 92f, 0xFF00F5FF);
                    } else if (shieldTimer > 0f) {
                        shieldTimer = 0f;
                        invulnTimer = 1.25f;
                        damageTakenCount++;
                        obsIt.remove();
                        triggerShake(0.18f, 10f);
                        sound.playShieldBreak();
                        spawnRing(playerX, playerY - 40f, 0xFF00F5FF, 0.45f);
                        spawnFloatingText("SHIELD SAVED!", playerX, playerY - 95f, 0xFF00F5FF);
                        for (int i = 0; i < 20; i++) {
                            spawnSpark(playerX, playerY - 40f,
                                    (rng.nextFloat() - 0.5f) * 480f,
                                    (rng.nextFloat() - 0.5f) * 480f,
                                    0xFF00F5FF, 6.5f, 0.48f, false);
                        }
                    } else {
                        triggerGameOver();
                        return;
                    }
                }
            }
        }

        // Collect yellow diamonds
        float magnetRadius = magnetTimer > 0f ? 340f : 42f;
        float pCenterY = playerY - (sliding ? 18f : 40f);
        Iterator<Shard> shardIt = shards.iterator();
        while (shardIt.hasNext()) {
            Shard s = shardIt.next();
            s.x -= dx;
            s.phase += dt * 5f;
            s.y = s.baseY + (float) Math.sin(s.phase) * 5f;

            float ddx = playerX - s.x;
            float ddy = pCenterY - s.y;
            float distSq = ddx * ddx + ddy * ddy;

            if (magnetTimer > 0f && distSq < magnetRadius * magnetRadius && distSq > 1f) {
                float dist = (float) Math.sqrt(distSq);
                float pull = 980f * dt;
                s.x += (ddx / dist) * pull;
                s.baseY += (ddy / dist) * pull;
                s.y = s.baseY;
                ddx = playerX - s.x;
                ddy = pCenterY - s.y;
                distSq = ddx * ddx + ddy * ddy;
            }

            if (distSq < 40f * 40f) {
                collectShard(s);
                shardIt.remove();
            } else if (s.x < -80f) {
                shardIt.remove();
            }
        }

        // Collect 6 power-up orbs
        Iterator<PowerUp> puIt = powerUps.iterator();
        while (puIt.hasNext()) {
            PowerUp pu = puIt.next();
            pu.x -= dx;
            pu.phase += dt * 4f;
            pu.y = pu.baseY + (float) Math.sin(pu.phase) * 8f;

            float ddx = playerX - pu.x;
            float ddy = pCenterY - pu.y;
            if (ddx * ddx + ddy * ddy < 46f * 46f) {
                activatePowerUp(pu);
                puIt.remove();
            } else if (pu.x < -80f) {
                puIt.remove();
            }
        }
    }

    private void onTutorialObstacleCleared(int kind) {
        if (tutorialStage == 0 && kind == GameEntities.OBS_SPIKE) {
            tutorialProgress++;
            if (tutorialProgress >= 2) {
                tutorialStage = 1;
                tutorialProgress = 0;
                showBanner("NICE! NOW SLIDE UNDER VINES", 0xFF00F5FF, 2.5f);
            }
        } else if (tutorialStage == 1 && kind == GameEntities.OBS_HANGING_VINE) {
            tutorialProgress++;
            if (tutorialProgress >= 2) {
                tutorialStage = 2;
                tutorialProgress = 0;
                showBanner("GREAT! COLLECT YELLOW DIAMONDS", 0xFFFFD100, 2.5f);
            }
        }
    }

    private void collectShard(Shard s) {
        comboCount++;
        comboTimer = 2.2f;
        if (comboCount >= 12) {
            multiplier = 5;
        } else if (comboCount >= 7) {
            multiplier = 3;
        } else if (comboCount >= 3) {
            multiplier = 2;
        } else {
            multiplier = 1;
        }
        int diamondGain = multiplier * (overdriveTimer > 0f ? 2 : 1);
        runShards += diamondGain;
        sound.playCoin(comboCount);

        if (activeConfig.isTutorial && tutorialStage == 2) {
            tutorialProgress += diamondGain;
            if (tutorialProgress >= 5) {
                tutorialStage = 3;
                tutorialProgress = 0;
                showBanner("AWESOME! GRAB POWER-UPS!", 0xFF39FF14, 2.5f);
            }
        }

        for (int i = 0; i < 6; i++) {
            spawnSpark(s.x, s.y,
                    (rng.nextFloat() - 0.5f) * 220f,
                    (rng.nextFloat() - 0.5f) * 220f,
                    0xFFFFE047, 4.5f, 0.28f, false);
        }
        if (overdriveTimer > 0f && comboCount % 3 == 0) {
            spawnFloatingText("+" + diamondGain + " ◆ (2X)", s.x, s.y - 16f, 0xFFFF38B8);
        } else if (multiplier > 1 && comboCount % 4 == 0) {
            spawnFloatingText("x" + multiplier + " COMBO!", s.x, s.y - 16f, 0xFFFFE047);
        }
    }

    private void activatePowerUp(PowerUp pu) {
        sound.playPowerUp();
        int color;
        String label;
        switch (pu.kind) {
            case GameEntities.POWER_SHIELD:
                shieldMaxDur = shop.getShieldDuration();
                shieldTimer = shieldMaxDur;
                color = 0xFF00F5FF;
                label = "SHIELD READY!";
                break;
            case GameEntities.POWER_MAGNET:
                magnetMaxDur = shop.getMagnetDuration();
                magnetTimer = magnetMaxDur;
                color = 0xFFFFD100;
                label = "DIAMOND MAGNET!";
                break;
            case GameEntities.POWER_BOOST:
                overdriveMaxDur = shop.getOverdriveDuration();
                overdriveTimer = overdriveMaxDur;
                color = 0xFFFF38B8;
                label = "2X OVERDRIVE!";
                break;
            case GameEntities.POWER_SLOWMO:
                slowMoMaxDur = shop.getSlowMoDuration();
                slowMoTimer = slowMoMaxDur;
                color = 0xFF5CE1E6;
                label = "SLOW-MO 40%!";
                break;
            case GameEntities.POWER_JETPACK:
                jetpackMaxDur = shop.getJetpackDuration();
                jetpackTimer = jetpackMaxDur;
                color = 0xFFFF6A00;
                label = "JETPACK DASH!";
                break;
            default:
                doubleJumpMaxDur = shop.getDoubleJumpDuration();
                doubleJumpTimer = doubleJumpMaxDur;
                if (!onGround && jumpsLeft == 0) {
                    jumpsLeft = 1;
                } else if (onGround) {
                    jumpsLeft = 2;
                }
                color = 0xFF39FF14;
                label = "DOUBLE JUMP!";
                break;
        }

        spawnRing(pu.x, pu.y, color, 0.42f);
        spawnFloatingText(label, pu.x, pu.y - 24f, color);
        for (int i = 0; i < 14; i++) {
            spawnSpark(pu.x, pu.y,
                    (rng.nextFloat() - 0.5f) * 340f,
                    (rng.nextFloat() - 0.5f) * 340f,
                    color, 5.5f, 0.38f, false);
        }
    }

    private void triggerLevelComplete() {
        state = STATE_LEVEL_COMPLETE;
        stateTimer = 0f;
        if (activeConfig.isTutorial) {
            runShards += 25;
            earnedStars = 3;
        } else {
            earnedStars = 1
                    + (runShards >= activeConfig.starDiamondTarget ? 1 : 0)
                    + (damageTakenCount == 0 ? 1 : 0);
        }
        totalScore = (int) distanceScore + runShards * 10 + bonusScore + earnedStars * 250;
        bankRunDiamonds();
        selector.recordLevelCompletion(activeConfig.level, earnedStars);

        if (totalScore > bestScore) {
            bestScore = totalScore;
            newBestAchieved = true;
            prefs.edit().putInt(KEY_BEST_SCORE, bestScore).apply();
        }

        sound.playLevelClear();
        for (int i = 0; i < 32; i++) {
            int col = (i % 3 == 0) ? 0xFFFFD100 : (i % 3 == 1 ? activeTheme.accentColor : 0xFFFFFFFF);
            spawnSpark(playerX, playerY - 40f,
                    (rng.nextFloat() - 0.5f) * 560f,
                    -160f - rng.nextFloat() * 440f,
                    col, 6.5f, 0.65f, false);
        }
    }

    private void triggerGameOver() {
        state = STATE_GAME_OVER;
        stateTimer = 0f;
        totalScore = (int) distanceScore + runShards * 10 + bonusScore;
        bankRunDiamonds();

        if (totalScore > bestScore) {
            bestScore = totalScore;
            newBestAchieved = true;
            prefs.edit().putInt(KEY_BEST_SCORE, bestScore).apply();
        }

        triggerShake(0.32f, 15f);
        sound.playCrash();
        int skinCol = ShopManager.SKIN_ACCENT[shop.getEquippedSkin()];
        spawnRing(playerX, playerY - 38f, 0xFFFF2E63, 0.52f);
        for (int i = 0; i < 28; i++) {
            int col = (i % 2 == 0) ? 0xFFFF2E63 : skinCol;
            spawnSpark(playerX, playerY - 36f,
                    (rng.nextFloat() - 0.5f) * 620f,
                    -100f - rng.nextFloat() * 440f,
                    col, 6.5f, 0.55f, false);
        }
    }

    private void triggerShake(float duration, float strength) {
        shakeTimer = Math.max(shakeTimer, duration);
        shakeStrength = Math.max(shakeStrength, strength);
    }

    private void spawnSpark(float x, float y, float vx, float vy, int color, float size, float maxLife, boolean square) {
        for (Particle p : particles) {
            if (!p.active) {
                p.active = true;
                p.ring = false;
                p.square = square;
                p.x = x;
                p.y = y;
                p.vx = vx;
                p.vy = vy;
                p.color = color;
                p.size = size;
                p.life = maxLife;
                p.maxLife = maxLife;
                return;
            }
        }
    }

    private void spawnRing(float x, float y, int color, float maxLife) {
        for (Particle p : particles) {
            if (!p.active) {
                p.active = true;
                p.ring = true;
                p.square = false;
                p.x = x;
                p.y = y;
                p.vx = 0f;
                p.vy = 0f;
                p.color = color;
                p.size = 18f;
                p.life = maxLife;
                p.maxLife = maxLife;
                return;
            }
        }
    }

    private void spawnFloatingText(String text, float x, float y, int color) {
        for (FloatingText ft : floatingTexts) {
            if (!ft.active) {
                ft.active = true;
                ft.text = text;
                ft.x = x;
                ft.y = y;
                ft.vy = -70f;
                ft.life = 0.95f;
                ft.maxLife = 0.95f;
                ft.color = color;
                return;
            }
        }
    }

    private void updateParticles(float dt) {
        for (Particle p : particles) {
            if (!p.active) {
                continue;
            }
            p.life -= dt;
            if (p.life <= 0f) {
                p.active = false;
                continue;
            }
            if (!p.ring) {
                p.x += p.vx * dt;
                p.y += p.vy * dt;
                if (!p.square) {
                    p.vy += 420f * dt;
                }
            }
        }
    }

    private void updateFloatingTexts(float dt) {
        for (FloatingText ft : floatingTexts) {
            if (!ft.active) {
                continue;
            }
            ft.life -= dt;
            if (ft.life <= 0f) {
                ft.active = false;
                continue;
            }
            ft.y += ft.vy * dt;
        }
    }

    private void renderFrame() {
        if (!surfaceReady) {
            return;
        }
        Canvas canvas = null;
        try {
            canvas = holder.lockCanvas();
            if (canvas == null) {
                return;
            }
            canvas.save();
            canvas.scale(scale, scale);

            if (shakeTimer > 0f) {
                float sx = (rng.nextFloat() - 0.5f) * 2f * shakeStrength;
                float sy = (rng.nextFloat() - 0.5f) * 2f * shakeStrength;
                canvas.translate(sx, sy);
            }

            boolean boost = overdriveTimer > 0f || jetpackTimer > 0f;
            boolean slowMo = slowMoTimer > 0f;
            boolean glitchPulse = glitchPulseTimer > 0f;
            parallax.draw(canvas, vw, vh, groundY, activeTheme, boost, slowMo, glitchPulse);

            drawShards(canvas);
            drawPowerUps(canvas);
            for (Obstacle o : obstacles) {
                ObstacleRenderer.drawObstacle(canvas, o, groundY, stateTimer, activeTheme, glitchPulse,
                        paint, strokePaint, textPaint, tempPath, tempRect);
            }

            if (state != STATE_GAME_OVER) {
                drawPlayer(canvas);
            }

            drawParticles(canvas);
            drawFloatingTexts(canvas);

            drawUI(canvas);
            canvas.restore();
        } finally {
            if (canvas != null) {
                try {
                    holder.unlockCanvasAndPost(canvas);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private void drawShards(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        strokePaint.setStrokeWidth(2f);
        for (Shard s : shards) {
            float spinW = 6f + 7f * Math.abs((float) Math.cos(s.phase));
            float h = 15f;
            tempPath.reset();
            tempPath.moveTo(s.x, s.y - h);
            tempPath.lineTo(s.x + spinW, s.y);
            tempPath.lineTo(s.x, s.y + h);
            tempPath.lineTo(s.x - spinW, s.y);
            tempPath.close();

            paint.setColor(0x44FFE047);
            canvas.drawCircle(s.x, s.y, 18f, paint);
            paint.setColor(0xFFFFD100);
            canvas.drawPath(tempPath, paint);
            strokePaint.setColor(0xFFFFFFFF);
            canvas.drawPath(tempPath, strokePaint);
        }
    }

    private void drawPowerUps(Canvas canvas) {
        textPaint.setTextAlign(Paint.Align.CENTER);
        for (PowerUp pu : powerUps) {
            int col;
            String icon;
            float tSize = 16f;
            switch (pu.kind) {
                case GameEntities.POWER_SHIELD:
                    col = 0xFF00F5FF;
                    icon = "S";
                    tSize = 19f;
                    break;
                case GameEntities.POWER_MAGNET:
                    col = 0xFFFFD100;
                    icon = "M";
                    tSize = 19f;
                    break;
                case GameEntities.POWER_BOOST:
                    col = 0xFFFF38B8;
                    icon = "2X";
                    break;
                case GameEntities.POWER_SLOWMO:
                    col = 0xFF5CE1E6;
                    icon = "SL";
                    break;
                case GameEntities.POWER_JETPACK:
                    col = 0xFFFF6A00;
                    icon = "JP";
                    break;
                default:
                    col = 0xFF39FF14;
                    icon = "2J";
                    break;
            }
            float pulse = 24f + 3f * (float) Math.sin(pu.phase * 2f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(ParallaxRenderer.withAlpha(col, 65));
            canvas.drawCircle(pu.x, pu.y, pulse + 8f, paint);
            paint.setColor(0xFF0D1429);
            canvas.drawCircle(pu.x, pu.y, 21f, paint);
            strokePaint.setStrokeWidth(3f);
            strokePaint.setColor(col);
            canvas.drawCircle(pu.x, pu.y, 21f, strokePaint);

            textPaint.setTextSize(tSize);
            textPaint.setColor(0xFFFFFFFF);
            canvas.drawText(icon, pu.x, pu.y + 6f, textPaint);
        }
    }

    private void drawPlayer(Canvas canvas) {
        int skin = shop.getEquippedSkin();
        int skinAccent = ShopManager.SKIN_ACCENT[skin];
        int accent = (jetpackTimer > 0f) ? 0xFFFF6A00
                : (overdriveTimer > 0f ? 0xFFFF38B8 : skinAccent);
        int bodyCol = ShopManager.SKIN_BODY[skin];
        int headCol = ShopManager.SKIN_HEAD[skin];
        boolean sliding = slideTimer > 0f;

        drawScarfTrail(canvas, skin);

        canvas.save();
        canvas.translate(playerX, playerY);
        canvas.scale(squashX, squashY);

        if (spinAngle > 0f) {
            canvas.translate(0f, -38f);
            canvas.rotate(spinAngle);
            canvas.translate(0f, 38f);
        }

        if (sliding) {
            canvas.save();
            canvas.translate(0f, -18f);
            canvas.rotate(-22f);
            tempRect.set(-28f, -12f, 24f, 12f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(bodyCol);
            canvas.drawRoundRect(tempRect, 10f, 10f, paint);
            strokePaint.setStrokeWidth(3f);
            strokePaint.setColor(accent);
            canvas.drawRoundRect(tempRect, 10f, 10f, strokePaint);

            paint.setColor(headCol);
            canvas.drawCircle(16f, -14f, 13f, paint);
            strokePaint.setColor(accent);
            canvas.drawCircle(16f, -14f, 13f, strokePaint);
            paint.setColor(0xFFFFFFFF);
            canvas.drawRoundRect(16f, -18f, 28f, -11f, 3f, 3f, paint);
            canvas.restore();
        } else {
            float stride = onGround ? (float) Math.sin(runAnim) : 0.7f;
            float legA = stride * 16f;
            float legB = -stride * 16f;

            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeWidth(8f);
            strokePaint.setColor(ParallaxRenderer.withAlpha(accent, 175));
            canvas.drawLine(-2f, -30f, -4f + legB, -4f, strokePaint);

            strokePaint.setColor(0xFFFFFFFF);
            canvas.drawLine(2f, -30f, 4f + legA, -4f, strokePaint);

            canvas.save();
            canvas.translate(0f, -30f);
            canvas.rotate(jetpackTimer > 0f ? 22f : 10f);
            if (jetpackTimer > 0f) {
                // Jetpack pack on back
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF441806);
                canvas.drawRoundRect(-22f, -30f, -11f, -4f, 4f, 4f, paint);
                strokePaint.setStrokeWidth(2f);
                strokePaint.setColor(0xFFFF6A00);
                canvas.drawRoundRect(-22f, -30f, -11f, -4f, 4f, 4f, strokePaint);
            }

            tempRect.set(-13f, -32f, 13f, 4f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(bodyCol);
            canvas.drawRoundRect(tempRect, 8f, 8f, paint);
            strokePaint.setStrokeWidth(3f);
            strokePaint.setColor(accent);
            canvas.drawRoundRect(tempRect, 8f, 8f, strokePaint);

            paint.setColor(accent);
            canvas.drawRect(-3f, -24f, 5f, -6f, paint);

            strokePaint.setStrokeWidth(6.5f);
            strokePaint.setColor(0xFFEAF6FF);
            canvas.drawLine(2f, -24f, 14f - legA * 0.55f, -10f, strokePaint);

            paint.setColor(headCol);
            canvas.drawCircle(3f, -45f, 14f, paint);
            strokePaint.setStrokeWidth(2.8f);
            strokePaint.setColor(accent);
            canvas.drawCircle(3f, -45f, 14f, strokePaint);

            paint.setColor(0xFFFFFFFF);
            canvas.drawRoundRect(3f, -50f, 17f, -42f, 3f, 3f, paint);
            paint.setColor(accent);
            canvas.drawRoundRect(5f, -48f, 16f, -44f, 2f, 2f, paint);
            canvas.restore();
        }

        canvas.restore();

        // Active power-up & steady recovery auras around player
        float auraY = playerY - (sliding ? 18f : 42f);
        if (invulnTimer > 0f) {
            strokePaint.setStrokeWidth(2.8f);
            strokePaint.setColor(0x99A6F8FF);
            canvas.drawCircle(playerX, auraY, 54f, strokePaint);
        }
        if (shieldTimer > 0f) {
            strokePaint.setStrokeWidth(3f);
            strokePaint.setColor(0xCC00F5FF);
            canvas.drawCircle(playerX, auraY, 50f + 3f * (float) Math.sin(stateTimer * 6f), strokePaint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x2200F5FF);
            canvas.drawCircle(playerX, auraY, 50f, paint);
        }
        if (magnetTimer > 0f) {
            float r = 42f + ((stateTimer * 70f) % 28f);
            int a = (int) ((1f - (r - 42f) / 28f) * 180f);
            strokePaint.setStrokeWidth(2.5f);
            strokePaint.setColor(ParallaxRenderer.withAlpha(0xFFFFD100, a));
            canvas.drawCircle(playerX, auraY, r, strokePaint);
        }
        if (doubleJumpTimer > 0f) {
            strokePaint.setStrokeWidth(2f);
            strokePaint.setColor(0x9939FF14);
            canvas.drawCircle(playerX, playerY - 4f, 18f + 3f * (float) Math.sin(stateTimer * 8f), strokePaint);
        }
    }

    private void drawScarfTrail(Canvas canvas, int skin) {
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        if (skin == ShopManager.SKIN_CRIMSON_SHADOW) {
            for (int i = 0; i < SCARF_NODES - 1; i++) {
                float t = 1f - (float) i / SCARF_NODES;
                float jx0 = (i == 0) ? 0f : (float) Math.sin(stateTimer * 22f + i * 2.1f) * 3f;
                float jy0 = (i == 0) ? 0f : (float) Math.cos(stateTimer * 18f + i * 2.7f) * 9f;
                float jx1 = (float) Math.sin(stateTimer * 22f + (i + 1) * 2.1f) * 3f;
                float jy1 = (float) Math.cos(stateTimer * 18f + (i + 1) * 2.7f) * 9f;

                strokePaint.setStrokeWidth(8f * t + 2f);
                strokePaint.setColor(ParallaxRenderer.withAlpha(0xFFFF2A4B, (int) (185 * t)));
                canvas.drawLine(scarfX[i] + jx0, scarfY[i] + jy0,
                        scarfX[i + 1] + jx1, scarfY[i + 1] + jy1, strokePaint);

                strokePaint.setStrokeWidth(2.6f * t + 1f);
                strokePaint.setColor(ParallaxRenderer.withAlpha(0xFFFFC4CC, (int) (220 * t)));
                canvas.drawLine(scarfX[i] + jx0, scarfY[i] + jy0,
                        scarfX[i + 1] + jx1, scarfY[i + 1] + jy1, strokePaint);
            }
        } else if (skin == ShopManager.SKIN_SOLAR_GOLD) {
            for (int i = 0; i < SCARF_NODES - 1; i++) {
                float t = 1f - (float) i / SCARF_NODES;
                strokePaint.setStrokeWidth(10f * t + 2f);
                strokePaint.setColor(ParallaxRenderer.withAlpha(0xFFFF6600, (int) (210 * t)));
                canvas.drawLine(scarfX[i], scarfY[i], scarfX[i + 1], scarfY[i + 1], strokePaint);

                strokePaint.setStrokeWidth(4.5f * t + 1f);
                strokePaint.setColor(ParallaxRenderer.withAlpha(0xFFFFE047, (int) (245 * t)));
                canvas.drawLine(scarfX[i], scarfY[i], scarfX[i + 1], scarfY[i + 1], strokePaint);
            }
        } else if (skin == ShopManager.SKIN_VOID_MATRIX) {
            paint.setStyle(Paint.Style.FILL);
            for (int i = 1; i < SCARF_NODES; i++) {
                float t = 1f - (float) i / SCARF_NODES;
                float gx = scarfX[i] + ((int) (stateTimer * 35f + i * 7) % 5 - 2) * 3f;
                float gy = scarfY[i] + ((int) (stateTimer * 28f + i * 11) % 5 - 2) * 4f;
                float bw = 12f * t + 4f;
                float bh = 4f + (i % 2) * 3f;
                paint.setColor(ParallaxRenderer.withAlpha((i % 3 == 0) ? 0xFF00F5FF : 0xFF00FF66, (int) (220 * t)));
                canvas.drawRect(gx - bw * 0.5f, gy - bh * 0.5f, gx + bw * 0.5f, gy + bh * 0.5f, paint);
            }
        } else {
            for (int i = 0; i < SCARF_NODES - 1; i++) {
                float t = 1f - (float) i / SCARF_NODES;
                strokePaint.setStrokeWidth(7f * t + 2f);
                strokePaint.setColor(ParallaxRenderer.withAlpha(0xFFFF2E93, (int) (230 * t)));
                canvas.drawLine(scarfX[i], scarfY[i], scarfX[i + 1], scarfY[i + 1], strokePaint);
            }
        }
    }

    private void drawParticles(Canvas canvas) {
        for (Particle p : particles) {
            if (!p.active) {
                continue;
            }
            float t = Math.max(0f, p.life / p.maxLife);
            int alpha = (int) (t * 255);
            if (p.ring) {
                strokePaint.setStrokeWidth(4f * t + 1f);
                strokePaint.setColor(ParallaxRenderer.withAlpha(p.color, alpha));
                float r = p.size + (1f - t) * 75f;
                canvas.drawCircle(p.x, p.y, r, strokePaint);
            } else if (p.square) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(ParallaxRenderer.withAlpha(p.color, alpha));
                float half = p.size * t;
                canvas.drawRect(p.x - half, p.y - half * 0.6f, p.x + half, p.y + half * 0.6f, paint);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(ParallaxRenderer.withAlpha(p.color, alpha));
                canvas.drawCircle(p.x, p.y, p.size * t, paint);
            }
        }
    }

    private void drawFloatingTexts(Canvas canvas) {
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(22f);
        for (FloatingText ft : floatingTexts) {
            if (!ft.active) {
                continue;
            }
            float t = Math.max(0f, ft.life / ft.maxLife);
            textPaint.setColor(ParallaxRenderer.withAlpha(ft.color, (int) (t * 255)));
            canvas.drawText(ft.text, ft.x, ft.y, textPaint);
        }
    }

    private void drawUI(Canvas canvas) {
        drawBgmButton(canvas);
        drawMuteButton(canvas);

        if (state == STATE_TITLE) {
            drawTitleOverlay(canvas);
            if (shopOpen) {
                shop.draw(canvas, vw, vh, totalShardsBank, paint, strokePaint, textPaint);
            }
            if (selectorOpen) {
                selector.draw(canvas, vw, vh, paint, strokePaint, textPaint);
            }
            return;
        }

        // Top-left Score & Diamonds HUD
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x88070B1A);
        tempRect.set(20f, 18f, 348f, 102f);
        canvas.drawRoundRect(tempRect, 14f, 14f, paint);
        strokePaint.setStrokeWidth(2f);
        strokePaint.setColor(ParallaxRenderer.withAlpha(activeTheme.accentColor, 140));
        canvas.drawRoundRect(tempRect, 14f, 14f, strokePaint);

        boolean hudGlitch = glitchPulseTimer > 0f;
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(32f);
        drawHudText(canvas, String.valueOf(totalScore), 38f, 56f, 0xFFFFFFFF, hudGlitch);

        textPaint.setTextSize(15f);
        String subHud = isEndlessMode
                ? (activeTheme.name + " • " + (int) distanceMeters + "m")
                : (activeConfig.isTutorial ? "TUTORIAL • NO DEATH"
                : ("LV " + activeConfig.level + " • " + activeTheme.name));
        drawHudText(canvas, subHud, 38f, 84f, 0xFF9AB4D6, hudGlitch);

        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setTextSize(24f);
        drawHudText(canvas, "◆ " + runShards, 330f, 54f, 0xFFFFD100, hudGlitch);
        if (overdriveTimer > 0f) {
            textPaint.setTextSize(15f);
            drawHudText(canvas, "2X OVERDRIVE", 330f, 82f, 0xFFFF38B8, hudGlitch);
        } else if (multiplier > 1) {
            textPaint.setTextSize(16f);
            drawHudText(canvas, "x" + multiplier + " COMBO", 330f, 82f, 0xFFFF38B8, hudGlitch);
        }

        // Campaign Level Progress Bar at top center
        if (!isEndlessMode) {
            drawLevelProgressBar(canvas);
        }

        // Active power-up timer bars in HUD (supports all 6 power-ups!)
        float barY = 114f;
        int chipIdx = 0;
        if (shieldTimer > 0f) {
            drawBuffChip(canvas, chipIdx++, barY, "SHIELD " + (int) Math.ceil(shieldTimer) + "s",
                    shieldTimer / Math.max(1f, shieldMaxDur), 0xFF00F5FF);
        }
        if (magnetTimer > 0f) {
            drawBuffChip(canvas, chipIdx++, barY, "MAGNET " + (int) Math.ceil(magnetTimer) + "s",
                    magnetTimer / Math.max(1f, magnetMaxDur), 0xFFFFD100);
        }
        if (overdriveTimer > 0f) {
            drawBuffChip(canvas, chipIdx++, barY, "2X OVERDRIVE " + (int) Math.ceil(overdriveTimer) + "s",
                    overdriveTimer / Math.max(1f, overdriveMaxDur), 0xFFFF38B8);
        }
        if (slowMoTimer > 0f) {
            drawBuffChip(canvas, chipIdx++, barY, "SLOW-MO " + (int) Math.ceil(slowMoTimer) + "s",
                    slowMoTimer / Math.max(1f, slowMoMaxDur), 0xFF5CE1E6);
        }
        if (jetpackTimer > 0f) {
            drawBuffChip(canvas, chipIdx++, barY, "JETPACK " + (int) Math.ceil(jetpackTimer) + "s",
                    jetpackTimer / Math.max(1f, jetpackMaxDur), 0xFFFF6A00);
        }
        if (doubleJumpTimer > 0f) {
            drawBuffChip(canvas, chipIdx++, barY, "2X JUMP " + (int) Math.ceil(doubleJumpTimer) + "s",
                    doubleJumpTimer / Math.max(1f, doubleJumpMaxDur), 0xFF39FF14);
        }

        // Tutorial stage guide pill
        if (state == STATE_PLAYING && activeConfig.isTutorial) {
            drawTutorialGuide(canvas);
        }

        if (bannerTimer > 0f) {
            drawBanner(canvas);
        }

        if (state == STATE_PLAYING) {
            drawPauseButton(canvas);
            drawSlideButton(canvas);
        } else if (state == STATE_PAUSED) {
            drawPauseOverlay(canvas);
        } else if (state == STATE_GAME_OVER) {
            drawGameOverOverlay(canvas);
        } else if (state == STATE_LEVEL_COMPLETE) {
            drawLevelCompleteOverlay(canvas);
        }

        if (shopOpen) {
            shop.draw(canvas, vw, vh, totalShardsBank, paint, strokePaint, textPaint);
        }
        if (selectorOpen) {
            selector.draw(canvas, vw, vh, paint, strokePaint, textPaint);
        }
    }

    private void drawHudText(Canvas canvas, String text, float x, float y, int mainColor, boolean rgbAberration) {
        if (rgbAberration) {
            textPaint.setColor(0x6600E5FF);
            canvas.drawText(text, x - 2.5f, y, textPaint);
            textPaint.setColor(0x66FF006E);
            canvas.drawText(text, x + 2.5f, y, textPaint);
        }
        textPaint.setColor(mainColor);
        canvas.drawText(text, x, y, textPaint);
    }

    private void drawLevelProgressBar(Canvas canvas) {
        float leftBound = 366f;
        float rightBound = vw - 246f;
        float avail = rightBound - leftBound;
        float w = Math.min(380f, Math.max(190f, avail));
        float cx = (avail >= 200f) ? (leftBound + rightBound) * 0.5f : vw * 0.5f;
        float topY = (avail >= 200f) ? 26f : 112f;

        float ratio = Math.max(0f, Math.min(1f, distanceMeters / activeConfig.targetDistanceMeters));
        tempRect.set(cx - w * 0.5f, topY, cx + w * 0.5f, topY + 34f);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x99070B1A);
        canvas.drawRoundRect(tempRect, 14f, 14f, paint);
        strokePaint.setStrokeWidth(2f);
        strokePaint.setColor(ParallaxRenderer.withAlpha(activeTheme.accentColor, 160));
        canvas.drawRoundRect(tempRect, 14f, 14f, strokePaint);

        if (ratio > 0.01f) {
            paint.setColor(ParallaxRenderer.withAlpha(activeTheme.accentColor, 175));
            canvas.drawRoundRect(tempRect.left + 3f, tempRect.top + 3f,
                    tempRect.left + 3f + (w - 6f) * ratio, tempRect.bottom - 3f, 11f, 11f, paint);
        }

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(15f);
        String label = (int) Math.min(distanceMeters, activeConfig.targetDistanceMeters)
                + "m / " + (int) activeConfig.targetDistanceMeters + "m";
        canvas.drawText(label, cx, tempRect.centerY() + 5.5f, textPaint);
    }

    private void drawTutorialGuide(Canvas canvas) {
        String guide;
        if (tutorialStage == 0) {
            guide = "STAGE 1/4: TAP ANYWHERE TO JUMP OVER SPIKES (" + tutorialProgress + "/2)";
        } else if (tutorialStage == 1) {
            guide = "STAGE 2/4: SWIPE DOWN OR HOLD SLIDE UNDER VINES (" + tutorialProgress + "/2)";
        } else if (tutorialStage == 2) {
            guide = "STAGE 3/4: COLLECT YELLOW ◆ DIAMONDS (" + Math.min(5, tutorialProgress) + "/5)";
        } else {
            guide = "STAGE 4/4: GRAB POWER-UPS & REACH FINISH PORTAL!";
        }
        float cx = vw * 0.5f;
        tempRect.set(cx - 310f, vh - 80f, cx + 310f, vh - 36f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xCC071326);
        canvas.drawRoundRect(tempRect, 16f, 16f, paint);
        strokePaint.setStrokeWidth(2f);
        strokePaint.setColor(0xFF00F5FF);
        canvas.drawRoundRect(tempRect, 16f, 16f, strokePaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(16f);
        canvas.drawText(guide, cx, tempRect.centerY() + 5.5f, textPaint);
    }

    private void drawBanner(Canvas canvas) {
        float frac = bannerTimer / Math.max(0.1f, bannerMaxTimer);
        float alphaFactor = Math.min(1f, Math.min(frac * 4f, (1f - frac) * 5f));
        if (alphaFactor <= 0.02f) {
            return;
        }
        float cx = vw * 0.5f;
        tempRect.set(cx - 220f, 84f, cx + 220f, 126f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ParallaxRenderer.withAlpha(0xFF070C1E, (int) (205 * alphaFactor)));
        canvas.drawRoundRect(tempRect, 20f, 20f, paint);
        strokePaint.setStrokeWidth(2f);
        strokePaint.setColor(ParallaxRenderer.withAlpha(bannerColor, (int) (220 * alphaFactor)));
        canvas.drawRoundRect(tempRect, 20f, 20f, strokePaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(ParallaxRenderer.withAlpha(0xFFFFFFFF, (int) (255 * alphaFactor)));
        textPaint.setTextSize(19f);
        canvas.drawText(bannerText, cx, tempRect.centerY() + 7f, textPaint);
    }

    private void drawBuffChip(Canvas canvas, int idx, float startY, String label, float ratio, int color) {
        int col = idx / 3;
        int row = idx % 3;
        float x = 20f + col * 198f;
        float y = startY + row * 28f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x88070B1A);
        tempRect.set(x, y, x + 190f, y + 22f);
        canvas.drawRoundRect(tempRect, 11f, 11f, paint);

        paint.setColor(ParallaxRenderer.withAlpha(color, 185));
        tempRect.set(x + 2f, y + 2f, x + 2f + 186f * Math.max(0f, Math.min(1f, ratio)), y + 20f);
        canvas.drawRoundRect(tempRect, 9f, 9f, paint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(13f);
        canvas.drawText(label, x + 95f, y + 16f, textPaint);
    }

    private void drawPauseButton(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x88070B1A);
        canvas.drawRoundRect(pauseBtnRect, 12f, 12f, paint);
        strokePaint.setStrokeWidth(2f);
        strokePaint.setColor(0x88FFFFFF);
        canvas.drawRoundRect(pauseBtnRect, 12f, 12f, strokePaint);

        float cx = pauseBtnRect.centerX();
        float cy = pauseBtnRect.centerY();
        paint.setColor(0xFFFFFFFF);
        canvas.drawRect(cx - 9f, cy - 11f, cx - 3f, cy + 11f, paint);
        canvas.drawRect(cx + 3f, cy - 11f, cx + 9f, cy + 11f, paint);
    }

    private void drawBgmButton(Canvas canvas) {
        int trackId = sound.getBgmTrack();
        boolean active = trackId != SoundEngine.BGM_OFF;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x88070B1A);
        canvas.drawRoundRect(bgmBtnRect, 12f, 12f, paint);
        strokePaint.setStrokeWidth(2f);
        strokePaint.setColor(active ? 0x99FF38B8 : 0x668899AA);
        canvas.drawRoundRect(bgmBtnRect, 12f, 12f, strokePaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(active ? 0xFFFFFFFF : 0xFF99AABB);
        textPaint.setTextSize(12f);
        canvas.drawText("BGM", bgmBtnRect.centerX(), bgmBtnRect.top + 22f, textPaint);

        textPaint.setColor(active ? 0xFFFF6EC7 : 0xFF8899AA);
        textPaint.setTextSize(15f);
        canvas.drawText(sound.getBgmShortLabel(), bgmBtnRect.centerX(), bgmBtnRect.top + 43f, textPaint);
    }

    private void drawMuteButton(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x88070B1A);
        canvas.drawRoundRect(muteBtnRect, 12f, 12f, paint);
        strokePaint.setStrokeWidth(2f);
        strokePaint.setColor(sound.isMuted() ? 0xAAFF2E63 : 0x8800F5FF);
        canvas.drawRoundRect(muteBtnRect, 12f, 12f, strokePaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(sound.isMuted() ? 0xFFFF6688 : 0xFFFFFFFF);
        textPaint.setTextSize(15f);
        canvas.drawText(sound.isMuted() ? "MUTE" : "SFX", muteBtnRect.centerX(), muteBtnRect.centerY() + 5f, textPaint);
    }

    private void drawSlideButton(Canvas canvas) {
        int col = ShopManager.SKIN_ACCENT[shop.getEquippedSkin()];
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(holdingSlideBtn ? ParallaxRenderer.withAlpha(col, 105) : 0x55070B1A);
        canvas.drawRoundRect(slideBtnRect, 18f, 18f, paint);
        strokePaint.setStrokeWidth(2.5f);
        strokePaint.setColor(holdingSlideBtn ? 0xFFFFFFFF : ParallaxRenderer.withAlpha(col, 175));
        canvas.drawRoundRect(slideBtnRect, 18f, 18f, strokePaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(21f);
        canvas.drawText("SLIDE", slideBtnRect.centerX(), slideBtnRect.centerY() + 7f, textPaint);
    }

    private void drawTitleOverlay(Canvas canvas) {
        float cx = vw * 0.5f;
        float cy = vh * 0.25f;

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(0x6600F5FF);
        textPaint.setTextSize(74f);
        canvas.drawText("NEON STRIDE", cx + 3f, cy + 3f, textPaint);
        textPaint.setColor(0xFFFFFFFF);
        canvas.drawText("NEON STRIDE", cx, cy, textPaint);

        textPaint.setColor(activeTheme.accentColor);
        textPaint.setTextSize(20f);
        canvas.drawText("10 WORLDS  •  100 LEVELS  •  ENDLESS MODE", cx, cy + 34f, textPaint);

        textPaint.setColor(0xFFFFD100);
        textPaint.setTextSize(19f);
        canvas.drawText("BEST: " + bestScore + "   •   DIAMONDS: ◆ " + totalShardsBank
                + "   •   STARS: ★ " + selector.getTotalStars() + "/300", cx, cy + 72f, textPaint);

        float pulse = 0.6f + 0.4f * (float) Math.sin(stateTimer * 4.5f);
        drawPillButton(canvas, titleCampaignBtnRect, "CAMPAIGN (LEVELS)",
                ParallaxRenderer.withAlpha(0xFF00F5FF, (int) (pulse * 255)), 22f);
        drawPillButton(canvas, titleEndlessBtnRect, "ENDLESS MODE", 0xFFFF38B8, 22f);
        drawPillButton(canvas, titleShopBtnRect, "SHOP / SKINS", 0xFFFFD100, 20f);

        boolean allOn = selector.isUnlockAllMaps();
        drawPillButton(canvas, titleUnlockBtnRect,
                allOn ? "UNLOCK ALL MAPS: ON" : "UNLOCK ALL MAPS: OFF",
                allOn ? 0xFF39FF14 : 0xFF8899BB, 17f);

        if (bannerTimer > 0f) {
            drawBanner(canvas);
        }

        textPaint.setColor(0xFFC2D4F0);
        textPaint.setTextSize(17f);
        canvas.drawText("Skin: " + ShopManager.SKIN_NAMES[shop.getEquippedSkin()]
                + "   •   Highest Level: " + selector.getHighestUnlockedLevel() + "/100", cx, vh - 24f, textPaint);
    }

    private void drawPauseOverlay(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xAA050814);
        canvas.drawRect(0f, 0f, vw, vh, paint);

        float cx = vw * 0.5f;
        float cy = vh * 0.5f;
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(50f);
        canvas.drawText("PAUSED", cx, cy - 68f, textPaint);

        drawPillButton(canvas, resumeBtnRect, "RESUME", 0xFF00F5FF, 23f);
        drawPillButton(canvas, restartBtnRect, "RESTART", 0xFFFF2E93, 23f);
        drawPillButton(canvas, pauseMapBtnRect, "MAP SELECT", 0xFFFFD100, 23f);
    }

    private void drawGameOverOverlay(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xB8050814);
        canvas.drawRect(0f, 0f, vw, vh, paint);

        float cx = vw * 0.5f;
        float cy = vh * 0.5f;

        tempRect.set(cx - 280f, cy - 175f, cx + 280f, cy + 92f);
        paint.setColor(0xDD0C1329);
        canvas.drawRoundRect(tempRect, 24f, 24f, paint);
        strokePaint.setStrokeWidth(3f);
        strokePaint.setColor(newBestAchieved ? 0xFFFFD100 : 0xFFFF2E63);
        canvas.drawRoundRect(tempRect, 24f, 24f, strokePaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(newBestAchieved ? 0xFFFFD100 : 0xFFFF5577);
        textPaint.setTextSize(newBestAchieved ? 32f : 36f);
        canvas.drawText(newBestAchieved ? "NEW BEST SCORE!" : "SYSTEM CRASH", cx, cy - 115f, textPaint);

        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(56f);
        canvas.drawText(String.valueOf(totalScore), cx, cy - 42f, textPaint);

        textPaint.setColor(0xFFB5C7E8);
        textPaint.setTextSize(20f);
        canvas.drawText((int) distanceMeters + "m  •  +" + runShards + " ◆  •  Best " + bestScore, cx, cy + 16f, textPaint);

        textPaint.setColor(0xFFFFD100);
        textPaint.setTextSize(18f);
        canvas.drawText("Diamond Balance: ◆ " + totalShardsBank, cx, cy + 56f, textPaint);

        drawPillButton(canvas, retryBtnRect, "RUN AGAIN", 0xFF00F5FF, 20f);
        drawPillButton(canvas, gameOverShopBtnRect, "SHOP / SKINS", 0xFFFFD100, 19f);
        drawPillButton(canvas, gameOverMapBtnRect, "MAP SELECT", 0xFFFF38B8, 20f);
    }

    private void drawLevelCompleteOverlay(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xB8050814);
        canvas.drawRect(0f, 0f, vw, vh, paint);

        float cx = vw * 0.5f;
        float cy = vh * 0.5f;

        tempRect.set(cx - 290f, cy - 180f, cx + 290f, cy + 95f);
        paint.setColor(0xDD0B152C);
        canvas.drawRoundRect(tempRect, 24f, 24f, paint);
        strokePaint.setStrokeWidth(3f);
        strokePaint.setColor(0xFF39FF14);
        canvas.drawRoundRect(tempRect, 24f, 24f, strokePaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(0xFF39FF14);
        textPaint.setTextSize(32f);
        String header = activeConfig.isTutorial ? "TUTORIAL COMPLETE!"
                : ("LEVEL " + activeConfig.level + " CLEARED!");
        canvas.drawText(header, cx, cy - 122f, textPaint);

        textPaint.setColor(0xFFFFD100);
        textPaint.setTextSize(46f);
        String starStr = (earnedStars >= 3) ? "★★★" : (earnedStars == 2 ? "★★☆" : "★☆☆");
        canvas.drawText(starStr, cx, cy - 62f, textPaint);

        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(34f);
        canvas.drawText("SCORE: " + totalScore, cx, cy - 10f, textPaint);

        textPaint.setColor(0xFFB5C7E8);
        textPaint.setTextSize(20f);
        canvas.drawText("+" + runShards + " ◆ Earned   •   Balance: ◆ " + totalShardsBank, cx, cy + 36f, textPaint);

        textPaint.setColor(activeTheme.accentColor);
        textPaint.setTextSize(17f);
        canvas.drawText("World: " + activeTheme.name, cx, cy + 72f, textPaint);

        boolean hasNext = activeConfig.level < LevelConfig.MAX_LEVEL;
        drawPillButton(canvas, nextLevelBtnRect, hasNext ? "NEXT LEVEL" : "PLAY LV 100", 0xFF39FF14, 20f);
        drawPillButton(canvas, replayLevelBtnRect, "REPLAY", 0xFF00F5FF, 20f);
        drawPillButton(canvas, clearMapBtnRect, "MAP SELECT", 0xFFFFD100, 20f);
    }

    private void drawPillButton(Canvas canvas, RectF rect, String text, int borderColor, float fontSize) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xDD111B38);
        canvas.drawRoundRect(rect, 28f, 28f, paint);
        strokePaint.setStrokeWidth(3f);
        strokePaint.setColor(borderColor);
        canvas.drawRoundRect(rect, 28f, 28f, strokePaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(fontSize);
        canvas.drawText(text, rect.centerX(), rect.centerY() + fontSize * 0.34f, textPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int idx = event.getActionIndex();
        float vx = event.getX(idx) / scale;
        float vy = event.getY(idx) / scale;
        int pointerId = event.getPointerId(idx);

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (shopOpen) {
                int[] bankRef = new int[]{totalShardsBank};
                int res = shop.handleTouch(vx, vy, bankRef);
                totalShardsBank = bankRef[0];
                if (res == 1) {
                    shopOpen = false;
                } else if (res == 2) {
                    sound.playPowerUp();
                }
                return true;
            }
            if (selectorOpen) {
                int res = selector.handleTouch(vx, vy);
                if (res == SelectorOverlay.ACTION_CLOSE) {
                    selectorOpen = false;
                } else if (res == SelectorOverlay.ACTION_START_LEVEL) {
                    startCampaignLevel(selector.getChosenLevel());
                } else if (res == SelectorOverlay.ACTION_START_ENDLESS) {
                    startEndlessWorld(selector.getChosenWorld());
                }
                return true;
            }

            if (bgmBtnRect.contains(vx, vy)) {
                int next = sound.cycleBgmTrack();
                prefs.edit().putInt(KEY_BGM_TRACK, next).apply();
                showBanner("BGM: " + sound.getBgmDisplayName(), 0xFFFF38B8, 2.0f);
                return true;
            }
            if (muteBtnRect.contains(vx, vy)) {
                boolean next = !sound.isMuted();
                sound.setMuted(next);
                prefs.edit().putBoolean(KEY_MUTED, next).apply();
                return true;
            }

            if (state == STATE_TITLE) {
                if (titleCampaignBtnRect.contains(vx, vy)) {
                    selector.openCampaign();
                    selectorOpen = true;
                } else if (titleEndlessBtnRect.contains(vx, vy)) {
                    selector.openEndless();
                    selectorOpen = true;
                } else if (titleShopBtnRect.contains(vx, vy)) {
                    shopOpen = true;
                } else if (titleUnlockBtnRect.contains(vx, vy)) {
                    selector.toggleUnlockAllMaps();
                    showBanner(selector.isUnlockAllMaps() ? "ALL 10 MAPS UNLOCKED (PREVIEW)" : "PROGRESSION LOCK RESTORED",
                            0xFF39FF14, 2.0f);
                }
                return true;
            }

            if (state == STATE_PAUSED) {
                if (restartBtnRect.contains(vx, vy)) {
                    bankRunDiamonds();
                    restartCurrentMode();
                } else if (pauseMapBtnRect.contains(vx, vy)) {
                    bankRunDiamonds();
                    openSelectorForCurrentMode();
                } else {
                    state = STATE_PLAYING;
                }
                return true;
            }

            if (state == STATE_GAME_OVER) {
                if (stateTimer > 0.25f) {
                    if (gameOverShopBtnRect.contains(vx, vy)) {
                        shopOpen = true;
                    } else if (gameOverMapBtnRect.contains(vx, vy)) {
                        openSelectorForCurrentMode();
                    } else if (retryBtnRect.contains(vx, vy) || stateTimer > 0.45f) {
                        restartCurrentMode();
                    }
                }
                return true;
            }

            if (state == STATE_LEVEL_COMPLETE) {
                if (stateTimer > 0.25f) {
                    if (nextLevelBtnRect.contains(vx, vy)) {
                        int nextLvl = Math.min(LevelConfig.MAX_LEVEL, activeConfig.level + 1);
                        startCampaignLevel(nextLvl);
                    } else if (replayLevelBtnRect.contains(vx, vy)) {
                        startCampaignLevel(activeConfig.level);
                    } else if (clearMapBtnRect.contains(vx, vy)) {
                        selector.openCampaign();
                        selectorOpen = true;
                    }
                }
                return true;
            }

            // STATE_PLAYING
            if (pauseBtnRect.contains(vx, vy)) {
                state = STATE_PAUSED;
                return true;
            }
            if (slideBtnRect.contains(vx, vy)) {
                holdingSlideBtn = true;
                triggerSlideOrSlam();
                return true;
            }

            activeJumpPointerId = pointerId;
            touchStartY = vy;
            swipeTriggered = false;
            holdingJump = true;
            triggerJumpInput();
            return true;
        }

        if (action == MotionEvent.ACTION_MOVE && state == STATE_PLAYING && !shopOpen && !selectorOpen) {
            if (activeJumpPointerId != -1) {
                int pIdx = event.findPointerIndex(activeJumpPointerId);
                if (pIdx >= 0) {
                    float curVy = event.getY(pIdx) / scale;
                    if (!swipeTriggered && curVy - touchStartY > 46f) {
                        swipeTriggered = true;
                        holdingJump = false;
                        triggerSlideOrSlam();
                    }
                }
            }
            return true;
        }

        if (action == MotionEvent.ACTION_CANCEL) {
            holdingSlideBtn = false;
            holdingJump = false;
            activeJumpPointerId = -1;
            return true;
        }

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            if (slideBtnRect.contains(vx, vy) || (holdingSlideBtn && pointerId != activeJumpPointerId)) {
                holdingSlideBtn = false;
            }
            if (pointerId == activeJumpPointerId) {
                activeJumpPointerId = -1;
                if (holdingJump && jetpackTimer <= 0f && playerVy < -340f) {
                    playerVy *= 0.56f;
                }
                holdingJump = false;
            }
            return true;
        }

        return super.onTouchEvent(event);
    }

    private void restartCurrentMode() {
        if (isEndlessMode) {
            startEndlessWorld(activeConfig.worldId);
        } else {
            startCampaignLevel(activeConfig.level);
        }
    }

    private void openSelectorForCurrentMode() {
        if (isEndlessMode) {
            selector.openEndless();
        } else {
            selector.openCampaign();
        }
        selectorOpen = true;
    }

    public boolean handleKeyDown(int keyCode) {
        if (shopOpen || selectorOpen) {
            return false;
        }
        if (keyCode == KeyEvent.KEYCODE_SPACE || keyCode == KeyEvent.KEYCODE_DPAD_UP
                || keyCode == KeyEvent.KEYCODE_W) {
            if (state == STATE_PLAYING) {
                triggerJumpInput();
            } else if (state == STATE_GAME_OVER && stateTimer > 0.35f) {
                restartCurrentMode();
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_S) {
            if (state == STATE_PLAYING) {
                triggerSlideOrSlam();
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_P) {
            if (state == STATE_PLAYING) {
                state = STATE_PAUSED;
            } else if (state == STATE_PAUSED) {
                state = STATE_PLAYING;
            }
            return true;
        }
        return false;
    }

    public boolean handleBackPressed() {
        if (shopOpen) {
            shopOpen = false;
            return true;
        }
        if (selectorOpen) {
            selectorOpen = false;
            return true;
        }
        if (state == STATE_PLAYING) {
            state = STATE_PAUSED;
            return true;
        }
        if (state == STATE_PAUSED || state == STATE_GAME_OVER || state == STATE_LEVEL_COMPLETE) {
            bankRunDiamonds();
            state = STATE_TITLE;
            return true;
        }
        return false;
    }
}
