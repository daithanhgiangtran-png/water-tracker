package vn.daithanh.watertracker;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private WaterOrbView orbView;
    private TextView dateText;
    private TextView goalBadge;
    private TextView statCurrent;
    private TextView labelRemaining;
    private TextView statRemaining;
    private TextView statCups;
    private TextView metaText;
    private TextView pctText;
    private View[] cupViews = new View[WaterStore.TOTAL_CUPS];
    private Button addBtn;
    private Button undoBtn;
    private Button resetBtn;

    private boolean confirmReset = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable cancelConfirm = new Runnable() {
        @Override
        public void run() {
            confirmReset = false;
            resetBtn.setText("Đặt lại ngày");
            resetBtn.setTextColor(isDark() ? 0xFF94A3B8 : 0xFF64748B);
        }
    };

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private boolean isDark() {
        int mask = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mask == Configuration.UI_MODE_NIGHT_YES;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        boolean dark = isDark();
        int fg = dark ? 0xFFF8FAFC : 0xFF0F172A;
        int muted = dark ? 0xFF94A3B8 : 0xFF64748B;
        int cardBg = dark ? 0xA60F172A : 0xC8FFFFFF;
        int borderCol = dark ? 0x22F8FAFC : 0x1A0F172A;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        final int padH = dp(20);
        final int padTop = dp(18);
        final int padBot = dp(22);
        root.setPadding(padH, padTop, padH, padBot);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public android.view.WindowInsets onApplyWindowInsets(View v, android.view.WindowInsets insets) {
                    android.graphics.Insets bars = insets.getInsets(
                        android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout()
                    );
                    v.setPadding(padH + bars.left, padTop + bars.top, padH + bars.right, padBot + bars.bottom);
                    return insets;
                }
            });
            if (!dark && getWindow().getInsetsController() != null) {
                getWindow().getInsetsController().setSystemBarsAppearance(
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                );
            }
        } else if (!dark && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
        GradientDrawable bg = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            dark ? new int[]{0xFF08101F, 0xFF0C1A30} : new int[]{0xFFF0F9FF, 0xFFE0F2FE}
        );
        root.setBackground(bg);

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleWrap = new LinearLayout(this);
        titleWrap.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("Uống nước mỗi ngày");
        title.setTextColor(fg);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(null, Typeface.BOLD);
        dateText = new TextView(this);
        dateText.setText(WaterStore.getDisplayDate());
        dateText.setTextColor(muted);
        dateText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        titleWrap.addView(title);
        titleWrap.addView(dateText);
        header.addView(titleWrap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        goalBadge = new TextView(this);
        goalBadge.setText("Đạt 3 lít!");
        goalBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        goalBadge.setTypeface(null, Typeface.BOLD);
        goalBadge.setTextColor(dark ? 0xFF2DD4BF : 0xFF059669);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(dark ? 0x2B2DD4BF : 0x2410B981);
        badgeBg.setCornerRadius(dp(99));
        goalBadge.setBackground(badgeBg);
        goalBadge.setPadding(dp(12), dp(5), dp(12), dp(5));
        goalBadge.setVisibility(View.GONE);
        header.addView(goalBadge);
        root.addView(header);

        // Center orb
        FrameLayout orbContainer = new FrameLayout(this);
        orbView = new WaterOrbView(this);
        int orbSize = Math.min(dp(276), Math.round(getResources().getDisplayMetrics().widthPixels * 0.72f));
        FrameLayout.LayoutParams orbLp = new FrameLayout.LayoutParams(orbSize, orbSize, Gravity.CENTER);
        orbContainer.addView(orbView, orbLp);
        orbView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { handleAdd(); }
        });
        root.addView(orbContainer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Bottom panel card
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(18), dp(18), dp(18));
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(cardBg);
        panelBg.setCornerRadius(dp(24));
        panelBg.setStroke(dp(1), borderCol);
        panel.setBackground(panelBg);

        // Metrics row
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        statCurrent = addStat(stats, "Đã uống", "0 ml", fg, muted);
        LinearLayout remCol = new LinearLayout(this);
        remCol.setOrientation(LinearLayout.VERTICAL);
        remCol.setGravity(Gravity.CENTER);
        labelRemaining = new TextView(this);
        labelRemaining.setText("Còn lại");
        labelRemaining.setTextColor(muted);
        labelRemaining.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        labelRemaining.setGravity(Gravity.CENTER);
        statRemaining = new TextView(this);
        statRemaining.setText("3.000 ml");
        statRemaining.setTextColor(fg);
        statRemaining.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        statRemaining.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        statRemaining.setGravity(Gravity.CENTER);
        remCol.addView(labelRemaining);
        remCol.addView(statRemaining);
        stats.addView(remCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statCups = addStat(stats, "Số cốc", "0 / 15", fg, muted);
        panel.addView(stats);

        // 15-cup progress strip
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams stripLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
        stripLp.topMargin = dp(14);
        for (int i = 0; i < WaterStore.TOTAL_CUPS; i++) {
            View seg = new View(this);
            LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (i < WaterStore.TOTAL_CUPS - 1) segLp.rightMargin = dp(3);
            strip.addView(seg, segLp);
            cupViews[i] = seg;
        }
        panel.addView(strip, stripLp);

        // Meta line
        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metaLp.topMargin = dp(6);
        metaText = new TextView(this);
        metaText.setTextColor(muted);
        metaText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        metaRow.addView(metaText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pctText = new TextView(this);
        pctText.setTextColor(fg);
        pctText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        pctText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        metaRow.addView(pctText);
        panel.addView(metaRow, metaLp);

        // Primary +200 ml button
        addBtn = new Button(this);
        addBtn.setText("+ 200 ml nước");
        addBtn.setAllCaps(false);
        addBtn.setTextColor(Color.WHITE);
        addBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        addBtn.setTypeface(null, Typeface.BOLD);
        addBtn.setStateListAnimator(null);
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { handleAdd(); }
        });
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        addLp.topMargin = dp(14);
        panel.addView(addBtn, addLp);

        // Undo & Reset row
        LinearLayout secRow = new LinearLayout(this);
        secRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams secLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        secLp.topMargin = dp(10);

        undoBtn = makeSecondaryButton("− 200 ml", muted, borderCol);
        undoBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { handleUndo(); }
        });
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        uLp.rightMargin = dp(8);
        secRow.addView(undoBtn, uLp);

        resetBtn = makeSecondaryButton("Đặt lại ngày", muted, borderCol);
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { handleReset(); }
        });
        secRow.addView(resetBtn, new LinearLayout.LayoutParams(0, dp(40), 1f));
        panel.addView(secRow, secLp);

        // Pin widget button
        Button pinBtn = new Button(this);
        pinBtn.setText("Gắn Widget ra Màn hình chính");
        pinBtn.setAllCaps(false);
        pinBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        pinBtn.setTypeface(null, Typeface.BOLD);
        pinBtn.setTextColor(dark ? 0xFF7DD3FC : 0xFF0284C7);
        GradientDrawable pinBg = new GradientDrawable();
        pinBg.setColor(dark ? 0x2438BDF8 : 0x1A0EA5E9);
        pinBg.setCornerRadius(dp(12));
        pinBtn.setBackground(pinBg);
        pinBtn.setStateListAnimator(null);
        pinBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { requestPinWidget(); }
        });
        LinearLayout.LayoutParams pinLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        pinLp.topMargin = dp(10);
        panel.addView(pinBtn, pinLp);

        root.addView(panel);
        setContentView(root);
        refreshUI(false, false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUI(false, false);
    }

    private TextView addStat(LinearLayout parent, String label, String value, int fg, int muted) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        TextView lv = new TextView(this);
        lv.setText(label);
        lv.setTextColor(muted);
        lv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        lv.setGravity(Gravity.CENTER);
        TextView vv = new TextView(this);
        vv.setText(value);
        vv.setTextColor(fg);
        vv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        vv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        vv.setGravity(Gravity.CENTER);
        col.addView(lv);
        col.addView(vv);
        parent.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return vv;
    }

    private Button makeSecondaryButton(String label, int textColor, int borderCol) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(textColor);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTypeface(null, Typeface.BOLD);
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.TRANSPARENT);
        d.setCornerRadius(dp(12));
        d.setStroke(dp(1), borderCol);
        b.setBackground(d);
        b.setStateListAnimator(null);
        return b;
    }

    private void handleAdd() {
        handler.removeCallbacks(cancelConfirm);
        confirmReset = false;
        resetBtn.setText("Đặt lại ngày");
        int before = WaterStore.getIntake(this);
        int after = WaterStore.add200(this);
        refreshUI(true, true);
        if (before < WaterStore.GOAL_ML && after >= WaterStore.GOAL_ML) {
            Toast.makeText(this, "Chúc mừng! Bạn đã đạt mục tiêu 3 lít hôm nay!", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleUndo() {
        if (WaterStore.getIntake(this) <= 0) return;
        handler.removeCallbacks(cancelConfirm);
        confirmReset = false;
        resetBtn.setText("Đặt lại ngày");
        WaterStore.undo200(this);
        refreshUI(true, false);
    }

    private void handleReset() {
        if (WaterStore.getIntake(this) <= 0) return;
        if (!confirmReset) {
            confirmReset = true;
            resetBtn.setText("Bấm lại để xóa");
            resetBtn.setTextColor(0xFFE11D48);
            handler.postDelayed(cancelConfirm, 3000);
            return;
        }
        handler.removeCallbacks(cancelConfirm);
        confirmReset = false;
        resetBtn.setText("Đặt lại ngày");
        resetBtn.setTextColor(isDark() ? 0xFF94A3B8 : 0xFF64748B);
        WaterStore.resetToday(this);
        refreshUI(true, false);
    }

    private void requestPinWidget() {
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        ComponentName provider = new ComponentName(this, WaterWidgetProvider.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && mgr.isRequestPinAppWidgetSupported()) {
            boolean requested = mgr.requestPinAppWidget(provider, null, null);
            if (!requested) {
                showManualWidgetDialog();
            }
        } else {
            showManualWidgetDialog();
        }
    }

    private void showManualWidgetDialog() {
        new AlertDialog.Builder(this)
            .setTitle("Cách thêm Widget")
            .setMessage("1. Quay ra màn hình chính điện thoại.\n2. Nhấn giữ vào một khoảng trống.\n3. Chọn Tiện ích (Widgets).\n4. Tìm mục \"Uống nước\" và kéo widget ra màn hình chính.")
            .setPositiveButton("Đã hiểu", null)
            .show();
    }

    private void refreshUI(boolean animateSplash, boolean isAdd) {
        int intake = WaterStore.getIntake(this);
        int cups = Math.round(intake / (float) WaterStore.STEP_ML);
        int pct = Math.round(intake * 100f / WaterStore.GOAL_ML);
        boolean done = intake >= WaterStore.GOAL_ML;
        boolean dark = isDark();

        dateText.setText(WaterStore.getDisplayDate());
        orbView.setIntake(intake, animateSplash, isAdd);

        statCurrent.setText(WaterStore.formatMl(intake) + " ml");
        if (intake > WaterStore.GOAL_ML) {
            labelRemaining.setText("Vượt mục tiêu");
            statRemaining.setText("+" + WaterStore.formatMl(intake - WaterStore.GOAL_ML) + " ml");
        } else {
            labelRemaining.setText("Còn lại");
            statRemaining.setText(WaterStore.formatMl(WaterStore.GOAL_ML - intake) + " ml");
        }
        statCups.setText(cups + " / " + WaterStore.TOTAL_CUPS);
        pctText.setText(pct + "%");
        goalBadge.setVisibility(done ? View.VISIBLE : View.GONE);

        String last = WaterStore.getLastTime(this);
        if (done) {
            metaText.setText(last != null ? "Đủ 3 lít • Lần cuối " + last : "Xuất sắc! Đã đủ 3 lít");
        } else if (last != null) {
            metaText.setText("Lần cuối lúc " + last + " • Mục tiêu 3 lít");
        } else {
            metaText.setText("Mục tiêu: 3 lít (15 × 200 ml)");
        }

        GradientDrawable addBg = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            done ? new int[]{0xFF14B8A6, 0xFF0284C7} : new int[]{0xFF0EA5E9, 0xFF0284C7}
        );
        addBg.setCornerRadius(dp(16));
        addBtn.setBackground(addBg);

        int track = dark ? 0x24FFFFFF : 0x1A0F172A;
        for (int i = 0; i < cupViews.length; i++) {
            GradientDrawable segBg = new GradientDrawable();
            segBg.setCornerRadius(dp(99));
            if (i < cups) {
                segBg.setColor(done ? 0xFF14B8A6 : 0xFF0EA5E9);
            } else {
                segBg.setColor(track);
            }
            cupViews[i].setBackground(segBg);
        }

        undoBtn.setEnabled(intake > 0);
        undoBtn.setAlpha(intake > 0 ? 1f : 0.42f);
        resetBtn.setEnabled(intake > 0 || confirmReset);
        resetBtn.setAlpha((intake > 0 || confirmReset) ? 1f : 0.42f);
    }
}
