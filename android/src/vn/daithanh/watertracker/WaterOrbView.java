package vn.daithanh.watertracker;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Smooth 60fps interactive circular water-wave orb View. */
public class WaterOrbView extends View {
    private static class Bubble {
        float x, y, r, speed, drift, alpha;
    }

    private static class Drop {
        float x, y, vx, vy, r, life, decay;
    }

    private final Random rng = new Random();
    private final List<Bubble> bubbles = new ArrayList<>();
    private final List<Drop> drops = new ArrayList<>();

    private int intakeMl = 0;
    private float targetFill = 0f;
    private float currentFill = 0f;
    private float fillVel = 0f;

    private float phase1 = 0f;
    private float phase2 = 2.2f;
    private float waveEnergy = 0f;
    private float sloshOffset = 0f;
    private float sloshVel = 0f;
    private float celebrateGlow = 0f;

    private long lastFrameNs = 0L;
    private boolean running = false;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path circleClip = new Path();
    private final Path backPath = new Path();
    private final Path frontPath = new Path();
    private final Path crestPath = new Path();
    private final RectF oval = new RectF();

    public WaterOrbView(Context context) {
        super(context);
        setClickable(true);
        for (int i = 0; i < 16; i++) {
            Bubble b = new Bubble();
            b.x = rng.nextFloat();
            b.y = rng.nextFloat();
            b.r = 2f + rng.nextFloat() * 4.5f;
            b.speed = 0.08f + rng.nextFloat() * 0.14f;
            b.drift = rng.nextFloat() * (float) (Math.PI * 2.0);
            b.alpha = 0.18f + rng.nextFloat() * 0.35f;
            bubbles.add(b);
        }
    }

    public void setIntake(int ml, boolean animateSplash, boolean isAdd) {
        this.intakeMl = Math.max(0, ml);
        this.targetFill = Math.max(0f, Math.min(1f, this.intakeMl / (float) WaterStore.GOAL_ML));
        if (animateSplash) {
            if (isAdd) {
                waveEnergy = Math.min(1.4f, waveEnergy + 0.9f);
                sloshVel += (rng.nextBoolean() ? 1f : -1f) * 95f;
                fillVel += 0.35f;
                spawnDrops(this.intakeMl == WaterStore.GOAL_ML ? 20 : 12);
            } else {
                waveEnergy = Math.min(1.1f, waveEnergy + 0.45f);
                sloshVel += (rng.nextBoolean() ? 1f : -1f) * 55f;
            }
        } else {
            currentFill = targetFill;
            celebrateGlow = this.intakeMl >= WaterStore.GOAL_ML ? 1f : 0f;
        }
        postInvalidateOnAnimation();
    }

    private void spawnDrops(int count) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float fillY = h - (h * (0.04f + 0.90f * currentFill));
        for (int i = 0; i < count; i++) {
            double angle = -Math.PI * (0.18 + rng.nextDouble() * 0.64);
            float speed = (120f + rng.nextFloat() * 240f) * (w / 600f);
            Drop d = new Drop();
            d.x = w * (0.28f + rng.nextFloat() * 0.44f);
            d.y = Math.min(h - 32f, Math.max(32f, fillY));
            d.vx = (float) (Math.cos(angle) * speed * (rng.nextBoolean() ? 1 : -1) * 0.55);
            d.vy = (float) (Math.sin(angle) * speed);
            d.r = (3f + rng.nextFloat() * 5.5f) * (w / 600f);
            d.life = 1f;
            d.decay = 1.15f + rng.nextFloat() * 0.6f;
            drops.add(d);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        running = true;
        lastFrameNs = System.nanoTime();
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        super.onDetachedFromWindow();
    }

    private boolean isDark() {
        int mask = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mask == Configuration.UI_MODE_NIGHT_YES;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrameNs) / 1_000_000_000f));
        lastFrameNs = now;

        // Smooth spring physics
        float force = (targetFill - currentFill) * 18f;
        fillVel += force * dt;
        fillVel *= (float) Math.exp(-6.2 * dt);
        currentFill += fillVel * dt;
        if (currentFill < 0f) { currentFill = 0f; fillVel = 0f; }
        if (currentFill > 1.03f) { currentFill = 1.03f; fillVel *= -0.3f; }

        waveEnergy *= (float) Math.exp(-1.55 * dt);
        sloshVel += (-sloshOffset * 26f) * dt;
        sloshVel *= (float) Math.exp(-3.4 * dt);
        sloshOffset += sloshVel * dt;

        float speedFactor = 1f + waveEnergy * 2.1f;
        phase1 += dt * 2.15f * speedFactor;
        phase2 -= dt * 1.55f * speedFactor;

        float doneTarget = intakeMl >= WaterStore.GOAL_ML ? 1f : 0f;
        celebrateGlow += (doneTarget - celebrateGlow) * Math.min(1f, dt * 4f);

        boolean dark = isDark();
        float density = getResources().getDisplayMetrics().density;
        float cx = w / 2f;
        float cy = h / 2f;
        float radius = Math.min(w, h) / 2f - 14f * density;
        boolean done = celebrateGlow > 0.5f;

        // Soft outer glow
        paint.setStyle(Paint.Style.FILL);
        int glowColor = done
            ? Color.argb((int) (46 + waveEnergy * 45), 20, 184, 166)
            : Color.argb((int) (36 + waveEnergy * 48), 14, 165, 233);
        paint.setShader(new RadialGradient(cx, cy, radius + 12f * density, glowColor, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius + 12f * density, paint);
        paint.setShader(null);

        // Outer progress track
        float ringR = radius + 6f * density;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4.5f * density);
        paint.setColor(dark ? Color.argb(26, 248, 250, 252) : Color.argb(22, 15, 23, 42));
        canvas.drawCircle(cx, cy, ringR, paint);

        // Active outer progress arc
        if (currentFill > 0.002f) {
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setShader(new LinearGradient(
                0, cy - radius, w, cy + radius,
                done ? 0xFF2DD4BF : 0xFF38BDF8,
                0xFF0284C7,
                Shader.TileMode.CLAMP
            ));
            oval.set(cx - ringR, cy - ringR, cx + ringR, cy + ringR);
            canvas.drawArc(oval, -90f, 360f * Math.min(1f, currentFill), false, paint);
            paint.setShader(null);
        }

        // Clip inside orb
        canvas.save();
        circleClip.reset();
        circleClip.addCircle(cx, cy, radius, Path.Direction.CW);
        canvas.clipPath(circleClip);

        // Glass interior
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(
            0, cy - radius, 0, cy + radius,
            dark ? 0xB80F172A : 0xE6FFFFFF,
            dark ? 0x290284C7 : 0xC8E0F2FE,
            Shader.TileMode.CLAMP
        ));
        canvas.drawRect(cx - radius, cy - radius, cx + radius, cy + radius, paint);
        paint.setShader(null);

        // Readout above water
        drawReadout(canvas, cx, cy, w, h, false, dark);

        float visualFill = Math.max(0f, Math.min(1f, currentFill));
        float minY = cy - radius + 2f;
        float maxY = cy + radius + 4f;
        float waterY = currentFill <= 0.001f
            ? maxY + 14f * density
            : maxY - (maxY - minY) * (0.04f + visualFill * 0.94f);

        float edgeDamp = currentFill > 0.96f ? 0.55f : (currentFill < 0.05f ? 0.4f : 1f);
        float baseAmp = (4.2f + waveEnergy * 13.5f) * density * edgeDamp;
        float backAmp = (5.4f + waveEnergy * 15.5f) * density * edgeDamp;
        float tilt = sloshOffset * density;

        // Back wave
        fillWavePath(backPath, cx, cy, radius, waterY - 2f * density, phase2, backAmp, 1.35f, -tilt * 0.7f);
        paint.setShader(new LinearGradient(
            0, waterY - 12f * density, 0, cy + radius,
            done ? 0x852DD4BF : 0x8038BDF8,
            done ? 0x730284C7 : 0x6B0369A1,
            Shader.TileMode.CLAMP
        ));
        canvas.drawPath(backPath, paint);
        paint.setShader(null);

        // Front wave
        fillWavePath(frontPath, cx, cy, radius, waterY, phase1, baseAmp, 1.15f, tilt);
        paint.setShader(new LinearGradient(
            0, waterY - 10f * density, 0, cy + radius,
            done ? 0xEB2DD4BF : 0xEB38BDF8,
            done ? 0xFA0F766E : 0xFA0369A1,
            Shader.TileMode.CLAMP
        ));
        canvas.drawPath(frontPath, paint);
        paint.setShader(null);

        // Clip to front wave for crest, bubbles & white text
        canvas.save();
        canvas.clipPath(frontPath);

        buildWaveLine(crestPath, cx, radius, waterY + 1.3f * density, phase1, baseAmp, 1.15f, tilt);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.4f * density);
        paint.setColor(Color.argb(140, 255, 255, 255));
        canvas.drawPath(crestPath, paint);
        paint.setStyle(Paint.Style.FILL);

        for (Bubble b : bubbles) {
            b.y -= b.speed * dt * (1f + waveEnergy * 1.5f);
            if (b.y < 0f) {
                b.y = 1f + rng.nextFloat() * 0.25f;
                b.x = rng.nextFloat();
            }
            float bx = cx - radius + b.x * radius * 2f + (float) Math.sin(phase1 + b.drift) * 4.5f * density;
            float by = waterY + 6f * density + b.y * Math.max(24f * density, (cy + radius - waterY));
            if (by > waterY + 4f * density && by < cy + radius) {
                paint.setColor(Color.argb((int) (b.alpha * (0.65f + celebrateGlow * 0.45f) * 255f), 255, 255, 255));
                canvas.drawCircle(bx, by, b.r * density * 0.65f, paint);
            }
        }

        drawReadout(canvas, cx, cy, w, h, true, dark);
        canvas.restore();

        // Splash drops
        Iterator<Drop> it = drops.iterator();
        while (it.hasNext()) {
            Drop d = it.next();
            d.vy += 380f * density * dt;
            d.x += d.vx * dt;
            d.y += d.vy * dt;
            d.life -= d.decay * dt;
            if (d.life <= 0f) {
                it.remove();
                continue;
            }
            int alpha = (int) (Math.max(0f, Math.min(1f, d.life)) * 215f);
            paint.setColor(done ? Color.argb(alpha, 45, 212, 191) : Color.argb(alpha, 56, 189, 248));
            canvas.drawCircle(d.x, d.y, d.r * d.life, paint);
        }

        // Specular highlight
        canvas.save();
        canvas.rotate(-42f, cx - radius * 0.34f, cy - radius * 0.36f);
        paint.setShader(new LinearGradient(
            cx - radius, cy - radius, cx, cy,
            dark ? Color.argb(60, 255, 255, 255) : Color.argb(180, 255, 255, 255),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        ));
        oval.set(cx - radius * 0.74f, cy - radius * 0.58f, cx + radius * 0.06f, cy - radius * 0.14f);
        canvas.drawOval(oval, paint);
        paint.setShader(null);
        canvas.restore();

        canvas.restore(); // end orb clip

        // Subtle rim stroke
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.4f * density);
        paint.setColor(dark ? Color.argb(62, 125, 211, 252) : Color.argb(72, 14, 165, 233));
        canvas.drawCircle(cx, cy, radius, paint);

        if (running) {
            postInvalidateOnAnimation();
        }
    }

    private void drawReadout(Canvas canvas, float cx, float cy, int w, int h, boolean onWater, boolean dark) {
        String main = WaterStore.formatMl(intakeMl);
        String sub = "ml  •  " + Math.round(intakeMl * 100f / WaterStore.GOAL_ML) + "%";

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
        textPaint.setTextSize(w * 0.185f);
        if (onWater) {
            textPaint.setColor(0xFFFFFFFF);
            textPaint.setShadowLayer(8f, 0f, 1.5f, Color.argb(95, 3, 105, 161));
        } else {
            textPaint.setColor(dark ? 0xFFF8FAFC : 0xFF0F172A);
            textPaint.clearShadowLayer();
        }
        canvas.drawText(main, cx, cy - h * 0.005f, textPaint);

        textPaint.setTextSize(Math.max(13f * getResources().getDisplayMetrics().density, w * 0.062f));
        textPaint.setColor(onWater ? 0xEBFFFFFF : (dark ? 0xFF94A3B8 : 0xFF64748B));
        textPaint.clearShadowLayer();
        canvas.drawText(sub, cx, cy + h * 0.13f, textPaint);
    }

    private void fillWavePath(Path path, float cx, float cy, float radius, float waterY,
                              float phase, float amp, float freq, float tilt) {
        path.reset();
        float startX = cx - radius - 8f;
        float endX = cx + radius + 8f;
        int steps = 52;
        path.moveTo(startX, cy + radius + 24f);
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            float x = startX + (endX - startX) * t;
            float nx = (x - cx) / radius;
            float y = waterY
                + (float) Math.sin(nx * Math.PI * freq + phase) * amp
                + (float) Math.sin(nx * Math.PI * (freq * 1.8) - phase * 1.3) * (amp * 0.35f)
                + nx * tilt;
            path.lineTo(x, y);
        }
        path.lineTo(endX, cy + radius + 24f);
        path.close();
    }

    private void buildWaveLine(Path path, float cx, float radius, float waterY,
                               float phase, float amp, float freq, float tilt) {
        path.reset();
        float startX = cx - radius - 8f;
        float endX = cx + radius + 8f;
        int steps = 52;
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            float x = startX + (endX - startX) * t;
            float nx = (x - cx) / radius;
            float y = waterY
                + (float) Math.sin(nx * Math.PI * freq + phase) * amp
                + (float) Math.sin(nx * Math.PI * (freq * 1.8) - phase * 1.3) * (amp * 0.35f)
                + nx * tilt;
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
    }
}
