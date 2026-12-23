package vn.daithanh.watertracker;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.Toast;

public class WaterWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_ADD_200 = "vn.daithanh.watertracker.ACTION_ADD_200";
    public static final String ACTION_UNDO_200 = "vn.daithanh.watertracker.ACTION_UNDO_200";

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] appWidgetIds) {
        updateWidgets(context, mgr, appWidgetIds);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_ADD_200.equals(action)) {
            int before = WaterStore.getIntake(context);
            int after = WaterStore.add200(context);
            if (before < WaterStore.GOAL_ML && after >= WaterStore.GOAL_ML) {
                Toast.makeText(context, "Chúc mừng! Bạn đã đạt mục tiêu 3 lít nước hôm nay!", Toast.LENGTH_SHORT).show();
            }
        } else if (ACTION_UNDO_200.equals(action)) {
            WaterStore.undo200(context);
        } else if (Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            WaterStore.updateAllWidgets(context);
        }
    }

    public static void updateWidgets(Context context, AppWidgetManager mgr, int[] appWidgetIds) {
        int intake = WaterStore.getIntake(context);
        int cups = Math.round(intake / (float) WaterStore.STEP_ML);
        int pct = Math.round(intake * 100f / WaterStore.GOAL_ML);
        boolean done = intake >= WaterStore.GOAL_ML;
        float phase = WaterStore.getWavePhase(context);

        int nightMask = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        boolean isDark = nightMask == Configuration.UI_MODE_NIGHT_YES;

        int orbPx = Math.max(120, (int) (48f * context.getResources().getDisplayMetrics().density));
        Bitmap orbBmp = WaterOrbRenderer.render(Math.min(orbPx, 220), intake, phase, isDark);

        // Intents
        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent openPi = PendingIntent.getActivity(context, 0, openIntent, piFlags);

        Intent addIntent = new Intent(context, WaterWidgetProvider.class);
        addIntent.setAction(ACTION_ADD_200);
        PendingIntent addPi = PendingIntent.getBroadcast(context, 1, addIntent, piFlags);

        Intent undoIntent = new Intent(context, WaterWidgetProvider.class);
        undoIntent.setAction(ACTION_UNDO_200);
        PendingIntent undoPi = PendingIntent.getBroadcast(context, 2, undoIntent, piFlags);

        String amountText = WaterStore.formatMl(intake) + " / 3.000 ml";
        String subText;
        if (done) {
            int extra = intake - WaterStore.GOAL_ML;
            subText = extra > 0
                ? "Vượt +" + WaterStore.formatMl(extra) + " ml • " + cups + "/15 cốc"
                : "Đạt mục tiêu! • 15/15 cốc";
        } else {
            int remain = WaterStore.GOAL_ML - intake;
            subText = "Còn " + WaterStore.formatMl(remain) + " ml • " + cups + "/15 cốc";
        }

        for (int widgetId : appWidgetIds) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_water);
            views.setImageViewBitmap(R.id.widget_orb, orbBmp);
            views.setTextViewText(R.id.widget_amount, amountText);
            views.setTextViewText(R.id.widget_sub, subText);

            int clamped = Math.min(WaterStore.GOAL_ML, intake);
            if (done) {
                views.setViewVisibility(R.id.widget_progress, View.GONE);
                views.setViewVisibility(R.id.widget_progress_done, View.VISIBLE);
                views.setProgressBar(R.id.widget_progress_done, WaterStore.GOAL_ML, clamped, false);
                views.setInt(R.id.widget_btn_add, "setBackgroundResource", R.drawable.widget_btn_add_done);
            } else {
                views.setViewVisibility(R.id.widget_progress, View.VISIBLE);
                views.setViewVisibility(R.id.widget_progress_done, View.GONE);
                views.setProgressBar(R.id.widget_progress, WaterStore.GOAL_ML, clamped, false);
                views.setInt(R.id.widget_btn_add, "setBackgroundResource", R.drawable.widget_btn_add);
            }

            views.setOnClickPendingIntent(R.id.widget_open_area, openPi);
            views.setOnClickPendingIntent(R.id.widget_btn_add, addPi);
            views.setOnClickPendingIntent(R.id.widget_btn_undo, undoPi);

            mgr.updateAppWidget(widgetId, views);
        }
    }
}
