package vn.daithanh.watertracker;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

/** Renders a crisp circular wave-orb Bitmap for the Android Home Screen widget. */
public final class WaterOrbRenderer {
    private WaterOrbRenderer() {}

    public static Bitmap render(int sizePx, int intakeMl, float phase, boolean isDark) {
        Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        float cx = sizePx / 2f;
        float cy = sizePx / 2f;
        float radius = sizePx * 0.43f;
        float fill = Math.max(0f, Math.min(1f, intakeMl / (float) WaterStore.GOAL_ML));
        boolean done = intakeMl >= WaterStore.GOAL_ML;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Outer track ring
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(sizePx * 0.048f);
        p.setColor(isDark ? Color.argb(34, 248, 250, 252) : Color.argb(26, 15, 23, 42));
        canvas.drawCircle(cx, cy, radius + sizePx * 0.036f, p);

        // Outer progress arc
        if (fill > 0.005f) {
            p.setStrokeCap(Paint.Cap.ROUND);
            int c1 = done ? 0xFF2DD4BF : 0xFF38BDF8;
            int c2 = 0xFF0284C7;
            p.setShader(new LinearGradient(0, cy - radius, sizePx, cy + radius, c1, c2, Shader.TileMode.CLAMP));
            float inset = radius + sizePx * 0.036f;
            canvas.drawArc(cx - inset, cy - inset, cx + inset, cy + inset, -90f, 360f * fill, false, p);
            p.setShader(null);
        }

        // Clip inside orb
        canvas.save();
        Path circleClip = new Path();
        circleClip.addCircle(cx, cy, radius, Path.Direction.CW);
        canvas.clipPath(circleClip);

        // Backdrop
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(
            0, cy - radius, 0, cy + radius,
            isDark ? 0xB80F172A : 0xE6FFFFFF,
            isDark ? 0x330284C7 : 0xD9E0F2FE,
            Shader.TileMode.CLAMP
        ));
        canvas.drawCircle(cx, cy, radius, p);
        p.setShader(null);

        // Water level
        float minY = cy - radius + 2f;
        float maxY = cy + radius + 4f;
        float waterY = fill <= 0.001f ? maxY + 10f : maxY - (maxY - minY) * (0.06f + fill * 0.90f);
        float amp = sizePx * (fill > 0.95f ? 0.022f : 0.038f);

        // Back wave
        Path backWave = buildWave(cx, cy, radius, waterY - sizePx * 0.015f, phase + 2.1f, amp * 1.15f, 1.2f);
        p.setShader(new LinearGradient(
            0, waterY - 8f, 0, cy + radius,
            done ? 0x8C2DD4BF : 0x8838BDF8,
            done ? 0x780284C7 : 0x700369A1,
            Shader.TileMode.CLAMP
        ));
        canvas.drawPath(backWave, p);
        p.setShader(null);

        // Front wave
        Path frontWave = buildWave(cx, cy, radius, waterY, phase, amp, 1.05f);
        p.setShader(new LinearGradient(
            0, waterY - 6f, 0, cy + radius,
            done ? 0xEB2DD4BF : 0xEB38BDF8,
            done ? 0xFA0F766E : 0xFA0369A1,
            Shader.TileMode.CLAMP
        ));
        canvas.drawPath(frontWave, p);
        p.setShader(null);

        // Wave crest highlight
        Paint crest = new Paint(Paint.ANTI_ALIAS_FLAG);
        crest.setStyle(Paint.Style.STROKE);
        crest.setStrokeWidth(Math.max(2f, sizePx * 0.018f));
        crest.setColor(Color.argb(145, 255, 255, 255));
        Path crestLine = buildWaveLine(cx, radius, waterY + 1.5f, phase, amp, 1.05f);
        canvas.drawPath(crestLine, crest);

        // Percentage text (dark above water, white clipped below)
        int pct = Math.round(intakeMl * 100f / WaterStore.GOAL_ML);
        String txt = pct + "%";
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setFakeBoldText(true);
        tp.setTextSize(sizePx * 0.25f);
        Paint.FontMetrics fm = tp.getFontMetrics();
        float textY = cy - (fm.ascent + fm.descent) / 2f;

        tp.setColor(isDark ? 0xFFF8FAFC : 0xFF0F172A);
        canvas.drawText(txt, cx, textY, tp);

        canvas.save();
        canvas.clipPath(frontWave);
        tp.setColor(0xFFFFFFFF);
        tp.setShadowLayer(4f, 0f, 1.5f, Color.argb(110, 3, 105, 161));
        canvas.drawText(txt, cx, textY, tp);
        canvas.restore();

        canvas.restore();

        // Thin glass rim
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.5f, sizePx * 0.014f));
        p.setColor(isDark ? Color.argb(72, 125, 211, 252) : Color.argb(78, 14, 165, 233));
        canvas.drawCircle(cx, cy, radius, p);

        return bmp;
    }

    private static Path buildWave(float cx, float cy, float radius, float waterY, float phase, float amp, float freq) {
        Path path = new Path();
        float startX = cx - radius - 4f;
        float endX = cx + radius + 4f;
        int steps = 32;
        path.moveTo(startX, cy + radius + 12f);
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            float x = startX + (endX - startX) * t;
            float nx = (x - cx) / radius;
            float y = waterY + (float) Math.sin(nx * Math.PI * freq + phase) * amp;
            path.lineTo(x, y);
        }
        path.lineTo(endX, cy + radius + 12f);
        path.close();
        return path;
    }

    private static Path buildWaveLine(float cx, float radius, float waterY, float phase, float amp, float freq) {
        Path path = new Path();
        float startX = cx - radius - 4f;
        float endX = cx + radius + 4f;
        int steps = 32;
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            float x = startX + (endX - startX) * t;
            float nx = (x - cx) / radius;
            float y = waterY + (float) Math.sin(nx * Math.PI * freq + phase) * amp;
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        return path;
    }
}
