package com.antigravity.neonrunner;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/**
 * Lightweight real-time procedural synth engine mixing SFX voices and
 * 3 switchable instrumental BGM tracks over a single AudioTrack stream.
 */
public class SoundEngine {

    public static final int BGM_OFF = 0;
    public static final int BGM_MIDNIGHT = 1;
    public static final int BGM_LOFI = 2;
    public static final int BGM_HYPERDRIVE = 3;

    private static final int SAMPLE_RATE = 22050;
    private static final int CHUNK_SAMPLES = 256;
    private static final int MAX_VOICES = 12;

    private static final int KIND_JUMP = 1;
    private static final int KIND_DOUBLE_JUMP = 2;
    private static final int KIND_SLIDE = 3;
    private static final int KIND_COIN = 4;
    private static final int KIND_POWERUP = 5;
    private static final int KIND_SHIELD_BREAK = 6;
    private static final int KIND_SLAM = 7;
    private static final int KIND_CRASH = 8;
    private static final int KIND_VICTORY = 9;
    private static final int KIND_DEBUFF = 10;

    // Midnight Synth (115 BPM) — A minor synthwave progression
    private static final float[] MIDNIGHT_BASS = {
            55.00f, 43.65f, 65.41f, 49.00f
    };
    private static final float[][] MIDNIGHT_ARP = {
            {220.00f, 261.63f, 329.63f, 440.00f},
            {174.61f, 220.00f, 261.63f, 349.23f},
            {261.63f, 329.63f, 392.00f, 523.25f},
            {196.00f, 246.94f, 293.66f, 392.00f}
    };

    // Chill Lo-Fi (85 BPM) — Fmaj7 -> Em7 -> Dm7 -> Cmaj7
    private static final float[] LOFI_BASS = {
            87.31f, 82.41f, 73.42f, 65.41f
    };
    private static final float[][] LOFI_CHORDS = {
            {174.61f, 220.00f, 261.63f, 329.63f},
            {164.81f, 196.00f, 246.94f, 293.66f},
            {146.83f, 174.61f, 220.00f, 261.63f},
            {130.81f, 164.81f, 196.00f, 246.94f}
    };

    // Hyperdrive (140 BPM) — Fast E minor chiptune pulse
    private static final float[] HYPER_BASS = {
            82.41f, 65.41f, 73.42f, 61.74f
    };
    private static final float[] HYPER_LEAD = {
            329.63f, 392.00f, 493.88f, 659.25f,
            587.33f, 493.88f, 392.00f, 493.88f,
            392.00f, 440.00f, 523.25f, 659.25f,
            587.33f, 523.25f, 493.88f, 392.00f
    };

    private static final class Voice {
        boolean active;
        int kind;
        float elapsed;
        float duration;
        float phase;
        float phase2;
        float param;
    }

    private final Voice[] voices = new Voice[MAX_VOICES];
    private final Object voiceLock = new Object();
    private final Object bgmLock = new Object();

    private volatile boolean muted = false;
    private volatile int bgmTrack = BGM_MIDNIGHT;
    private volatile boolean bgmDucked = false;
    private volatile boolean running = false;
    private volatile boolean paused = true;

    private Thread audioThread;
    private AudioTrack track;
    private int noiseSeed = 0x13579BDF;

    // BGM synthesis state (used strictly inside renderLoop under bgmLock)
    private int bgmStep = 0;
    private float bgmStepElapsed = 0f;
    private float bgmBassPhase = 0f;
    private float bgmArpPhase = 0f;
    private float bgmChordPhase0 = 0f;
    private float bgmChordPhase1 = 0f;
    private float bgmChordPhase2 = 0f;
    private float bgmChordPhase3 = 0f;
    private float bgmKickPhase = 0f;
    private float bgmKickEnv = 0f;
    private float bgmSnareEnv = 0f;
    private float bgmHatEnv = 0f;

    public SoundEngine() {
        for (int i = 0; i < MAX_VOICES; i++) {
            voices[i] = new Voice();
        }
    }

    public boolean isMuted() {
        return muted;
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
        if (muted) {
            clearVoices();
        }
    }

    public int getBgmTrack() {
        return bgmTrack;
    }

    public void setBgmTrack(int trackId) {
        int clamped = (trackId < BGM_OFF || trackId > BGM_HYPERDRIVE) ? BGM_MIDNIGHT : trackId;
        synchronized (bgmLock) {
            this.bgmTrack = clamped;
            this.bgmStep = 0;
            this.bgmStepElapsed = 0f;
            this.bgmKickEnv = 0f;
            this.bgmSnareEnv = 0f;
            this.bgmHatEnv = 0f;
        }
    }

    public int cycleBgmTrack() {
        int next = (bgmTrack + 1) % 4;
        setBgmTrack(next);
        return next;
    }

    public String getBgmShortLabel() {
        switch (bgmTrack) {
            case BGM_MIDNIGHT:
                return "T1";
            case BGM_LOFI:
                return "T2";
            case BGM_HYPERDRIVE:
                return "T3";
            default:
                return "OFF";
        }
    }

    public String getBgmDisplayName() {
        switch (bgmTrack) {
            case BGM_MIDNIGHT:
                return "Midnight Synth (115 BPM)";
            case BGM_LOFI:
                return "Chill Lo-Fi (85 BPM)";
            case BGM_HYPERDRIVE:
                return "Hyperdrive (140 BPM)";
            default:
                return "Off";
        }
    }

    public void setBgmDucked(boolean ducked) {
        this.bgmDucked = ducked;
    }

    public synchronized void start() {
        if (running) {
            paused = false;
            return;
        }
        try {
            int minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
            );
            int bufBytes = Math.max(minBuf, CHUNK_SAMPLES * 4);
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build();
            AudioFormat fmt = new AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();
            track = new AudioTrack(attrs, fmt, bufBytes, AudioTrack.MODE_STREAM, 0);
            if (track.getState() != AudioTrack.STATE_INITIALIZED) {
                track.release();
                track = null;
                return;
            }
            track.play();
            running = true;
            paused = false;
            audioThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    renderLoop();
                }
            }, "NeonAudio");
            audioThread.setPriority(Thread.MAX_PRIORITY);
            audioThread.start();
        } catch (Throwable ignored) {
            track = null;
            running = false;
        }
    }

    public void pause() {
        paused = true;
        clearVoices();
        if (track != null) {
            try {
                track.pause();
                track.flush();
            } catch (Throwable ignored) {
            }
        }
    }

    public void resume() {
        if (!running) {
            start();
            return;
        }
        paused = false;
        if (track != null) {
            try {
                track.play();
            } catch (Throwable ignored) {
            }
        }
    }

    public synchronized void release() {
        running = false;
        paused = true;
        clearVoices();
        if (audioThread != null) {
            audioThread.interrupt();
            try {
                audioThread.join(300);
            } catch (InterruptedException ignored) {
            }
            audioThread = null;
        }
        if (track != null) {
            try {
                track.stop();
            } catch (Throwable ignored) {
            }
            try {
                track.release();
            } catch (Throwable ignored) {
            }
            track = null;
        }
    }

    public void playJump() {
        trigger(KIND_JUMP, 0.14f, 0f);
    }

    public void playDoubleJump() {
        trigger(KIND_DOUBLE_JUMP, 0.16f, 0f);
    }

    public void playSlide() {
        trigger(KIND_SLIDE, 0.15f, 0f);
    }

    public void playCoin(int combo) {
        float pitchMul = 1.0f + Math.min(combo, 10) * 0.035f;
        trigger(KIND_COIN, 0.14f, pitchMul);
    }

    public void playPowerUp() {
        trigger(KIND_POWERUP, 0.34f, 0f);
    }

    public void playShieldBreak() {
        trigger(KIND_SHIELD_BREAK, 0.28f, 0f);
    }

    public void playSlam() {
        trigger(KIND_SLAM, 0.12f, 0f);
    }

    public void playCrash() {
        trigger(KIND_CRASH, 0.38f, 0f);
    }

    public void playLevelClear() {
        trigger(KIND_VICTORY, 0.52f, 0f);
    }

    public void playDebuff() {
        trigger(KIND_DEBUFF, 0.22f, 0f);
    }

    private void trigger(int kind, float duration, float param) {
        if (muted || paused || !running) {
            return;
        }
        synchronized (voiceLock) {
            Voice target = null;
            float oldest = -1f;
            for (Voice v : voices) {
                if (!v.active) {
                    target = v;
                    break;
                }
                if (v.elapsed > oldest) {
                    oldest = v.elapsed;
                    target = v;
                }
            }
            if (target != null) {
                target.active = true;
                target.kind = kind;
                target.elapsed = 0f;
                target.duration = duration;
                target.phase = 0f;
                target.phase2 = 0f;
                target.param = param;
            }
        }
    }

    private void clearVoices() {
        synchronized (voiceLock) {
            for (Voice v : voices) {
                v.active = false;
            }
        }
    }

    private void renderLoop() {
        short[] pcm = new short[CHUNK_SAMPLES];
        float[] mix = new float[CHUNK_SAMPLES];
        final float dt = 1.0f / SAMPLE_RATE;

        while (running) {
            if (paused || track == null) {
                try {
                    Thread.sleep(25);
                } catch (InterruptedException e) {
                    break;
                }
                continue;
            }

            boolean anyActive = false;
            for (int i = 0; i < CHUNK_SAMPLES; i++) {
                mix[i] = 0f;
            }

            int activeBgm = bgmTrack;
            if (activeBgm != BGM_OFF) {
                anyActive = true;
                float bgmGain = bgmDucked ? 0.42f : 1.0f;
                synchronized (bgmLock) {
                    if (bgmTrack != BGM_OFF) {
                        for (int i = 0; i < CHUNK_SAMPLES; i++) {
                            mix[i] += sampleBgm(bgmTrack, dt) * bgmGain;
                        }
                    }
                }
            }

            if (!muted) {
                synchronized (voiceLock) {
                    for (Voice v : voices) {
                        if (!v.active) {
                            continue;
                        }
                        anyActive = true;
                        for (int i = 0; i < CHUNK_SAMPLES; i++) {
                            if (v.elapsed >= v.duration) {
                                v.active = false;
                                break;
                            }
                            mix[i] += sampleVoice(v, dt);
                            v.elapsed += dt;
                        }
                    }
                }
            }

            if (anyActive) {
                for (int i = 0; i < CHUNK_SAMPLES; i++) {
                    float s = (float) Math.tanh(mix[i] * 0.9f);
                    pcm[i] = (short) (s * 24000f);
                }
            } else {
                for (int i = 0; i < CHUNK_SAMPLES; i++) {
                    pcm[i] = 0;
                }
            }

            try {
                int written = track.write(pcm, 0, CHUNK_SAMPLES);
                if (written < 0) {
                    Thread.sleep(20);
                }
            } catch (Throwable ignored) {
                try {
                    Thread.sleep(20);
                } catch (InterruptedException e) {
                    break;
                }
            }
        }
    }

    private float sampleBgm(int trackId, float dt) {
        float bpm = (trackId == BGM_MIDNIGHT) ? 115f : (trackId == BGM_LOFI ? 85f : 140f);
        float stepDur = 60f / (bpm * 4f); // 16th-note grid

        bgmStepElapsed += dt;
        if (bgmStepElapsed >= stepDur) {
            bgmStepElapsed -= stepDur;
            bgmStep = (bgmStep + 1) & 63;
            onBgmStepTrigger(trackId, bgmStep);
        }

        float stepFrac = bgmStepElapsed / stepDur;
        int bar = (bgmStep >> 4) & 3;
        float out = 0f;

        if (trackId == BGM_MIDNIGHT) {
            // Driving 16th-note synthwave bass
            float bassFreq = MIDNIGHT_BASS[bar];
            bgmBassPhase = advancePhase(bgmBassPhase, bassFreq, dt);
            float bassEnv = 0.45f + 0.55f * (1f - stepFrac);
            float bassSig = (saw(bgmBassPhase) * 0.45f + sine(bgmBassPhase) * 0.55f) * bassEnv * 0.16f;

            // Arpeggio shimmer
            int arpIdx = (bgmStep & 3);
            float arpFreq = MIDNIGHT_ARP[bar][arpIdx];
            bgmArpPhase = advancePhase(bgmArpPhase, arpFreq, dt);
            float arpEnv = (float) Math.exp(-stepFrac * 3.8f);
            float arpSig = (triangle(bgmArpPhase) * 0.65f + pulse25(bgmArpPhase) * 0.35f) * arpEnv * 0.10f;

            out += bassSig + arpSig + sampleDrums(dt, 0.16f, 0.10f, 0.04f);
        } else if (trackId == BGM_LOFI) {
            // Mellow 4-note Rhodes-like chord per bar
            float barFrac = ((bgmStep & 15) + stepFrac) / 16f;
            float chordEnv = Math.min(1f, barFrac * 18f) * (1f - barFrac * 0.55f);
            float[] ch = LOFI_CHORDS[bar];
            bgmChordPhase0 = advancePhase(bgmChordPhase0, ch[0], dt);
            bgmChordPhase1 = advancePhase(bgmChordPhase1, ch[1], dt);
            bgmChordPhase2 = advancePhase(bgmChordPhase2, ch[2], dt);
            bgmChordPhase3 = advancePhase(bgmChordPhase3, ch[3], dt);

            float chordSig = (sine(bgmChordPhase0) + sine(bgmChordPhase1)
                    + sine(bgmChordPhase2) + sine(bgmChordPhase3)) * 0.25f * chordEnv * 0.15f;

            // Warm sub bass
            float bassFreq = LOFI_BASS[bar];
            bgmBassPhase = advancePhase(bgmBassPhase, bassFreq, dt);
            float bassEnv = ((bgmStep & 7) == 0 || (bgmStep & 15) == 10) ? (1f - stepFrac * 0.4f) : 0.35f;
            float bassSig = sine(bgmBassPhase) * bassEnv * 0.14f;

            out += chordSig + bassSig + sampleDrums(dt, 0.14f, 0.06f, 0.03f);
        } else {
            // Track 3: Hyperdrive 140 BPM chiptune pulse
            float bassFreq = HYPER_BASS[bar] * ((bgmStep & 1) == 1 ? 2f : 1f);
            bgmBassPhase = advancePhase(bgmBassPhase, bassFreq, dt);
            float bassSig = triangle(bgmBassPhase) * (1f - stepFrac * 0.45f) * 0.16f;

            float leadFreq = HYPER_LEAD[bgmStep & 15];
            if ((bgmStep & 3) == 2 && bar == 3) {
                leadFreq *= 1.25f;
            }
            bgmArpPhase = advancePhase(bgmArpPhase, leadFreq, dt);
            float leadEnv = (1f - stepFrac * 0.65f);
            float leadSig = pulse25(bgmArpPhase) * leadEnv * 0.10f;

            out += bassSig + leadSig + sampleDrums(dt, 0.15f, 0.09f, 0.045f);
        }

        return out;
    }

    private void onBgmStepTrigger(int trackId, int step) {
        int s16 = step & 15;
        if (trackId == BGM_MIDNIGHT) {
            if (s16 == 0 || s16 == 4 || s16 == 8 || s16 == 12) {
                bgmKickEnv = 1f;
                bgmKickPhase = 0f;
            }
            if (s16 == 4 || s16 == 12) {
                bgmSnareEnv = 1f;
            }
            if ((s16 & 3) == 2) {
                bgmHatEnv = 1f;
            }
        } else if (trackId == BGM_LOFI) {
            if (s16 == 0 || s16 == 7 || s16 == 10) {
                bgmKickEnv = 0.85f;
                bgmKickPhase = 0f;
            }
            if (s16 == 4 || s16 == 12) {
                bgmSnareEnv = 0.7f;
            }
            if ((s16 & 1) == 0) {
                bgmHatEnv = (s16 % 4 == 2) ? 0.65f : 0.3f;
            }
        } else {
            // Hyperdrive
            if (s16 == 0 || s16 == 4 || s16 == 8 || s16 == 12 || s16 == 14) {
                bgmKickEnv = 1f;
                bgmKickPhase = 0f;
            }
            if (s16 == 4 || s16 == 12) {
                bgmSnareEnv = 1f;
            }
            if ((s16 & 1) == 1) {
                bgmHatEnv = 0.85f;
            }
        }
    }

    private float sampleDrums(float dt, float kickGain, float snareGain, float hatGain) {
        float d = 0f;
        if (bgmKickEnv > 0.005f) {
            float kFreq = 45f + 95f * bgmKickEnv * bgmKickEnv;
            bgmKickPhase = advancePhase(bgmKickPhase, kFreq, dt);
            d += sine(bgmKickPhase) * bgmKickEnv * kickGain;
            bgmKickEnv *= (1f - dt * 16f);
        }
        if (bgmSnareEnv > 0.005f) {
            d += nextNoise() * bgmSnareEnv * snareGain;
            bgmSnareEnv *= (1f - dt * 22f);
        }
        if (bgmHatEnv > 0.005f) {
            d += nextNoise() * bgmHatEnv * hatGain;
            bgmHatEnv *= (1f - dt * 45f);
        }
        return d;
    }

    private float sampleVoice(Voice v, float dt) {
        float t = v.elapsed / v.duration;
        float env = (1f - t);
        float freq;
        float sig = 0f;

        switch (v.kind) {
            case KIND_JUMP: {
                freq = 250f + 420f * (float) Math.sqrt(t);
                v.phase = advancePhase(v.phase, freq, dt);
                sig = (triangle(v.phase) * 0.7f + square(v.phase) * 0.3f) * env * 0.42f;
                break;
            }
            case KIND_DOUBLE_JUMP: {
                freq = 440f + 620f * t;
                v.phase = advancePhase(v.phase, freq, dt);
                v.phase2 = advancePhase(v.phase2, freq * 1.5f, dt);
                sig = (sine(v.phase) * 0.65f + triangle(v.phase2) * 0.35f) * env * 0.45f;
                break;
            }
            case KIND_SLIDE: {
                freq = 290f - 180f * t;
                v.phase = advancePhase(v.phase, freq, dt);
                float n = nextNoise();
                sig = (triangle(v.phase) * 0.4f + n * 0.35f) * env * 0.32f;
                break;
            }
            case KIND_COIN: {
                float base = (v.param > 0f ? v.param : 1f);
                freq = (v.elapsed < 0.045f ? 987.77f : 1318.51f) * base;
                v.phase = advancePhase(v.phase, freq, dt);
                sig = (sine(v.phase) * 0.75f + triangle(v.phase * 2f % 1f) * 0.25f) * env * 0.38f;
                break;
            }
            case KIND_POWERUP: {
                int step = Math.min(3, (int) (t * 4f));
                float[] notes = {523.25f, 659.25f, 783.99f, 1046.50f};
                freq = notes[step];
                v.phase = advancePhase(v.phase, freq, dt);
                v.phase2 = advancePhase(v.phase2, freq * 0.5f, dt);
                sig = (triangle(v.phase) * 0.7f + sine(v.phase2) * 0.3f) * env * 0.48f;
                break;
            }
            case KIND_SHIELD_BREAK: {
                freq = 720f - 540f * t;
                v.phase = advancePhase(v.phase, freq, dt);
                v.phase2 = advancePhase(v.phase2, 190f, dt);
                float mod = sine(v.phase2) * 0.4f;
                sig = (sine((v.phase + mod) % 1f) * 0.6f + nextNoise() * 0.4f) * env * 0.5f;
                break;
            }
            case KIND_SLAM: {
                freq = 150f - 105f * t;
                v.phase = advancePhase(v.phase, freq, dt);
                sig = (sine(v.phase) * 0.8f + nextNoise() * 0.2f) * env * env * 0.55f;
                break;
            }
            case KIND_CRASH: {
                freq = 190f - 145f * t;
                v.phase = advancePhase(v.phase, freq, dt);
                sig = (square(v.phase) * 0.45f + nextNoise() * 0.55f) * env * 0.55f;
                break;
            }
            case KIND_VICTORY: {
                int step = Math.min(4, (int) (t * 5f));
                float[] notes = {523.25f, 659.25f, 783.99f, 1046.50f, 1318.51f};
                freq = notes[step];
                v.phase = advancePhase(v.phase, freq, dt);
                v.phase2 = advancePhase(v.phase2, freq * 0.5f, dt);
                sig = (triangle(v.phase) * 0.65f + sine(v.phase2) * 0.35f) * (1f - t * 0.65f) * 0.48f;
                break;
            }
            case KIND_DEBUFF: {
                freq = 240f - 130f * t;
                v.phase = advancePhase(v.phase, freq, dt);
                sig = (saw(v.phase) * 0.35f + nextNoise() * 0.25f) * env * 0.35f;
                break;
            }
            default:
                break;
        }
        return sig;
    }

    private static float advancePhase(float phase, float freq, float dt) {
        phase += freq * dt;
        if (phase >= 1f) {
            phase -= (int) phase;
        }
        return phase;
    }

    private static float sine(float phase) {
        return (float) Math.sin(phase * 2.0 * Math.PI);
    }

    private static float square(float phase) {
        return phase < 0.5f ? 1f : -1f;
    }

    private static float pulse25(float phase) {
        return phase < 0.25f ? 1f : -1f;
    }

    private static float saw(float phase) {
        return 2f * phase - 1f;
    }

    private static float triangle(float phase) {
        return 1f - 4f * Math.abs(Math.round(phase - 0.25f) - (phase - 0.25f));
    }

    private float nextNoise() {
        noiseSeed ^= (noiseSeed << 13);
        noiseSeed ^= (noiseSeed >>> 17);
        noiseSeed ^= (noiseSeed << 5);
        return ((noiseSeed & 0xFFFF) / 32768f) - 1f;
    }
}
