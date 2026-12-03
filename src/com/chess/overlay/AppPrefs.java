package com.chess.overlay;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;

public class AppPrefs {
    private static final String PREFS_NAME = "chess_overlay_prefs";

    public static final String DEFAULT_ATK = "#EF4444";
    public static final String DEFAULT_DEF = "#3B82F6";
    public static final String DEFAULT_BRILL = "#22D3EE";

    public static final String[] COLOR_NAMES = {
        "Красный", "Синий", "Бирюзовый", "Зелёный", "Жёлтый", "Фиолетовый", "Оранжевый", "Белый"
    };
    public static final String[] COLOR_HEXES = {
        "#EF4444", "#3B82F6", "#22D3EE", "#22C55E", "#FACC15", "#A855F7", "#F97316", "#FFFFFF"
    };

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static String getAtkColor(Context ctx) {
        return prefs(ctx).getString("atk_color", DEFAULT_ATK);
    }

    public static void setAtkColor(Context ctx, String hex) {
        prefs(ctx).edit().putString("atk_color", hex).apply();
    }

    public static String getDefColor(Context ctx) {
        return prefs(ctx).getString("def_color", DEFAULT_DEF);
    }

    public static void setDefColor(Context ctx, String hex) {
        prefs(ctx).edit().putString("def_color", hex).apply();
    }

    public static String getBrillColor(Context ctx) {
        return prefs(ctx).getString("brill_color", DEFAULT_BRILL);
    }

    public static void setBrillColor(Context ctx, String hex) {
        prefs(ctx).edit().putString("brill_color", hex).apply();
    }

    public static boolean isSoundOnEnabled(Context ctx) {
        return prefs(ctx).getBoolean("sound_on", true);
    }

    public static void setSoundOnEnabled(Context ctx, boolean v) {
        prefs(ctx).edit().putBoolean("sound_on", v).apply();
    }

    public static boolean isSoundOffEnabled(Context ctx) {
        return prefs(ctx).getBoolean("sound_off", true);
    }

    public static void setSoundOffEnabled(Context ctx, boolean v) {
        prefs(ctx).edit().putBoolean("sound_off", v).apply();
    }

    public static boolean isSoundBoardEnabled(Context ctx) {
        return prefs(ctx).getBoolean("sound_board", true);
    }

    public static void setSoundBoardEnabled(Context ctx, boolean v) {
        prefs(ctx).edit().putBoolean("sound_board", v).apply();
    }

    public static void playActivateSound(Context ctx) {
        if (!isSoundOnEnabled(ctx)) return;
        playTone(ToneGenerator.TONE_PROP_ACK, 140);
    }

    public static void playDeactivateSound(Context ctx) {
        if (!isSoundOffEnabled(ctx)) return;
        playTone(ToneGenerator.TONE_PROP_NACK, 160);
    }

    public static void playBoardFoundSound(Context ctx) {
        if (!isSoundBoardEnabled(ctx)) return;
        playTone(ToneGenerator.TONE_PROP_BEEP, 120);
    }

    private static void playTone(final int toneType, final int durationMs) {
        Handler h = new Handler(Looper.getMainLooper());
        h.post(new Runnable() {
            @Override
            public void run() {
                try {
                    final ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85);
                    tg.startTone(toneType, durationMs);
                    new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                tg.release();
                            } catch (Throwable ignored) {
                            }
                        }
                    }, durationMs + 80L);
                } catch (Throwable ignored) {
                }
            }
        });
    }
}
