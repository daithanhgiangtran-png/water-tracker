package vn.daithanh.watertracker;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class WaterStore {
    public static final int GOAL_ML = 3000;
    public static final int STEP_ML = 200;
    public static final int TOTAL_CUPS = GOAL_ML / STEP_ML;

    private static final String PREFS_NAME = "water_tracker_prefs";
    private static final String KEY_DATE = "date";
    private static final String KEY_INTAKE = "intake_ml";
    private static final String KEY_LAST_TIME = "last_time";
    private static final String KEY_PHASE = "wave_phase";

    private WaterStore() {}

    public static String getTodayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static String getDisplayDate() {
        Date now = new Date();
        SimpleDateFormat dayFmt = new SimpleDateFormat("dd/MM/yyyy", Locale.US);
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTime(now);
        String[] days = {"Chủ nhật", "Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7"};
        String dow = days[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1];
        return dow + ", " + dayFmt.format(now);
    }

    public static String formatMl(int value) {
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.US);
        sym.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,###", sym);
        return df.format(value);
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static void ensureToday(SharedPreferences p) {
        String today = getTodayKey();
        if (!today.equals(p.getString(KEY_DATE, ""))) {
            p.edit()
                .putString(KEY_DATE, today)
                .putInt(KEY_INTAKE, 0)
                .remove(KEY_LAST_TIME)
                .apply();
        }
    }

    public static int getIntake(Context ctx) {
        SharedPreferences p = prefs(ctx);
        ensureToday(p);
        return Math.max(0, p.getInt(KEY_INTAKE, 0));
    }

    public static String getLastTime(Context ctx) {
        SharedPreferences p = prefs(ctx);
        ensureToday(p);
        return p.getString(KEY_LAST_TIME, null);
    }

    public static float getWavePhase(Context ctx) {
        return prefs(ctx).getFloat(KEY_PHASE, 0.4f);
    }

    /** Adds 200 ml and returns the new intake value. */
    public static int add200(Context ctx) {
        SharedPreferences p = prefs(ctx);
        ensureToday(p);
        int next = p.getInt(KEY_INTAKE, 0) + STEP_ML;
        String timeStr = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
        float phase = (p.getFloat(KEY_PHASE, 0.4f) + 1.15f) % (float) (Math.PI * 2.0);
        p.edit()
            .putString(KEY_DATE, getTodayKey())
            .putInt(KEY_INTAKE, next)
            .putString(KEY_LAST_TIME, timeStr)
            .putFloat(KEY_PHASE, phase)
            .apply();
        vibrateShort(ctx);
        updateAllWidgets(ctx);
        return next;
    }

    /** Subtracts 200 ml (floor 0) and returns the new intake value. */
    public static int undo200(Context ctx) {
        SharedPreferences p = prefs(ctx);
        ensureToday(p);
        int cur = p.getInt(KEY_INTAKE, 0);
        int next = Math.max(0, cur - STEP_ML);
        float phase = (p.getFloat(KEY_PHASE, 0.4f) - 0.8f) % (float) (Math.PI * 2.0);
        p.edit()
            .putString(KEY_DATE, getTodayKey())
            .putInt(KEY_INTAKE, next)
            .putFloat(KEY_PHASE, phase)
            .apply();
        updateAllWidgets(ctx);
        return next;
    }

    public static void resetToday(Context ctx) {
        SharedPreferences p = prefs(ctx);
        p.edit()
            .putString(KEY_DATE, getTodayKey())
            .putInt(KEY_INTAKE, 0)
            .remove(KEY_LAST_TIME)
            .apply();
        updateAllWidgets(ctx);
    }

    public static void updateAllWidgets(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        ComponentName cn = new ComponentName(ctx, WaterWidgetProvider.class);
        int[] ids = mgr.getAppWidgetIds(cn);
        if (ids != null && ids.length > 0) {
            WaterWidgetProvider.updateWidgets(ctx, mgr, ids);
        }
    }

    @SuppressWarnings("deprecation")
    private static void vibrateShort(Context ctx) {
        try {
            Vibrator v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                v.vibrate(18);
            }
        } catch (Throwable ignored) {}
    }
}
