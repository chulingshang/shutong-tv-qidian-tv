package cn.shutong.tvreader;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * ShuTong's paper-warm loading orb.
 *
 * <p>A text-free, icon-free, non-interactive loading surface: soft warm light clouds drift inside
 * an organically breathing glass orb, with two staggered wave rings outside it. Everything is
 * drawn with API 22 Canvas primitives; no bitmap, microphone, audio, or volume input is used.</p>
 */
public final class LoadingIndicator extends View {
    private static final long LOOP_MS = 24000L;
    private static final long RING_PERIOD_MS = 3000L;
    private static final long FRAME_DELAY_MS = 33L;
    private static final float THEME_FADE_MS = 360f;
    private static final float TAU = (float) (Math.PI * 2.0);
    private static final float BASE_RADIUS_DP = 54f;
    private static final float EXTENT = 1.78f;
    private static final int SEGMENTS = 72;

    private static final int PAPER_DAY = 0xfff5f2eb;
    private static final int PAPER_NIGHT = 0xff171614;

    private static final float[] BASE_STOPS = {0f, 0.30f, 0.58f, 0.82f, 1f};
    private static final float[] GLOW_STOPS = {0f, 1f};
    private static final float[] SPEC_STOPS = {0f, 0.46f, 1f};
    private static final float[] HALO_STOPS = {0f, 0.50f, 1f};
    private static final float[] RIM_STOPS = {0f, 0.58f, 1f};
    private static final float[] CLOUD_STOPS = {0f, 0.30f, 1f};

    // Five light clouds. Every time coefficient is an integer multiple of OMEGA, so the whole
    // 24-second loop closes seamlessly without a visible jump at wrap-around.
    private static final float[] CLOUD_ANGLES = {0.35f, 2.20f, 4.10f, 3.70f, 0.50f};
    private static final float[] CLOUD_SPEEDS = {2f, -2f, 3f, -1f, 1f};
    private static final float[] CLOUD_DISTANCES = {0.42f, 0.40f, 0.38f, 0.36f, 0.20f};
    private static final float[] CLOUD_RADII = {0.66f, 0.72f, 0.60f, 0.56f, 0.64f};
    private static final float[] DIST_MOD_SPEED = {1f, 2f, 1f, 2f, 2f};
    private static final float[] DIST_MOD_PHASE = {0.2f, 1.3f, 2.5f, 0.4f, 0.8f};
    private static final float[] RAD_MOD_SPEED = {1f, 2f, 1f, 2f, 1f};
    private static final float[] RAD_MOD_PHASE = {0.9f, 0.1f, 1.7f, 2.3f, 3.1f};
    private static final float[] ALPHA_MOD_SPEED = {1f, 2f, 1f, 1f, 2f};
    private static final float[] ALPHA_MOD_PHASE = {0f, 1f, 2f, 3f, 4f};

    private static final Palette DAY_PALETTE = new Palette(
            PAPER_DAY,
            new int[]{0xfff6b7a4, 0xffe47d75, 0xffc64a54, 0xffa62e3d, 0xff7e1e2d},
            new int[]{0x73b5222b, 0x94e99b88, 0x80ffd1a8, 0x85ff8b78, 0x6bd45a72},
            0x29fff1e0,
            new int[]{0x66ffffff, 0x1afff7ef, 0x00ffffff},
            0x5c631522,
            0x66b5222b,
            0x6bb5222b,
            0x2ec4505a,
            0x1a151412);

    private static final Palette NIGHT_PALETTE = new Palette(
            PAPER_NIGHT,
            new int[]{0xff432221, 0xff2a1918, 0xff1d1414, 0xff171212, 0xff171614},
            new int[]{0x80e99b88, 0x8fff8f7a, 0x70ffc49b, 0x7ad66a7a, 0x6bc25a50},
            0x29f3efe6,
            new int[]{0x61f3efe6, 0x17ffe3d2, 0x00ffffff},
            0x940b0908,
            0x85e99b88,
            0x85e99b88,
            0x42e99b88,
            0x52000000);

    private final float scale;
    private final ColorDrawable surface;
    private final Paint haloPaint;
    private final Paint shadowPaint;
    private final Paint basePaint;
    private final Paint cloudPaint;
    private final Paint screenPaint;
    private final Paint glowPaint;
    private final Paint specPaint;
    private final Paint shadePaint;
    private final Paint rimPaint;
    private final Paint ringPaint;
    private final Path orbPath = new Path();
    private final Matrix matrix = new Matrix();
    private final RadialGradient[] cloudShaders = new RadialGradient[5];

    private boolean darkTheme;
    private boolean attached;
    private boolean framePosted;
    private boolean shadersBuilt;
    private long elapsedMs;
    private long lastFrameAt;
    private float nightMix;
    private float shaderRadius = -1f;
    private float shaderMix = -1f;
    private int surfaceColor;
    private Palette activePalette = DAY_PALETTE;
    private RadialGradient haloShader;
    private RadialGradient shadowShader;
    private RadialGradient baseShader;
    private RadialGradient glowShader;
    private RadialGradient specShader;
    private RadialGradient rimShadeShader;

    private final Runnable frameRunnable = new Runnable() {
        @Override
        public void run() {
            framePosted = false;
            if (!shouldAnimate()) return;
            long now = SystemClock.uptimeMillis();
            long dt = now - lastFrameAt;
            if (dt < 0L || dt > 100L) dt = FRAME_DELAY_MS;
            lastFrameAt = now;
            elapsedMs = (elapsedMs + dt) % LOOP_MS;
            float target = darkTheme ? 1f : 0f;
            if (nightMix != target) {
                float step = dt / THEME_FADE_MS;
                nightMix = nightMix < target ? Math.min(target, nightMix + step)
                        : Math.max(target, nightMix - step);
                updateSurfaceColor();
            }
            invalidate();
            if (shouldAnimate()) {
                framePosted = true;
                postDelayed(this, FRAME_DELAY_MS);
            }
        }
    };

    public LoadingIndicator(Context context, float screenScale) {
        super(context);
        scale = Math.max(0.25f, screenScale);
        surface = new ColorDrawable(PAPER_DAY);
        setBackground(surface);
        setFocusable(false);
        setFocusableInTouchMode(false);
        setClickable(false);
        setLongClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setWillNotDraw(false);
        int minimum = Math.round(2f * EXTENT * BASE_RADIUS_DP * scale);
        setMinimumWidth(minimum);
        setMinimumHeight(minimum);

        haloPaint = solidFill();
        shadowPaint = solidFill();
        basePaint = solidFill();
        cloudPaint = solidFill();
        screenPaint = solidFill();
        screenPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
        glowPaint = solidFill();
        specPaint = solidFill();
        shadePaint = solidFill();
        rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        rimPaint.setStyle(Paint.Style.STROKE);
        ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeCap(Paint.Cap.ROUND);
        setTheme(false);
    }

    /**
     * Selects the day or night paper palette. While the view is actively animating, the orb and
     * paper cross-fade over 360 ms; while hidden or detached the new palette is applied at once.
     */
    public void setTheme(boolean dark) {
        darkTheme = dark;
        if (!shouldAnimate()) {
            nightMix = dark ? 1f : 0f;
            updateSurfaceColor();
            invalidate();
            return;
        }
        if (nightMix == (dark ? 1f : 0f)) updateSurfaceColor();
        startFrames();
        invalidate();
    }

    private static Paint solidFill() {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        paint.setStyle(Paint.Style.FILL);
        return paint;
    }

    private boolean shouldAnimate() {
        return attached && getVisibility() == VISIBLE && getWindowVisibility() == VISIBLE && isShown();
    }

    private void updateAnimationState() {
        if (shouldAnimate()) startFrames();
        else stopFrames();
    }

    private void startFrames() {
        if (framePosted) return;
        lastFrameAt = SystemClock.uptimeMillis();
        framePosted = true;
        postDelayed(frameRunnable, FRAME_DELAY_MS);
        invalidate();
    }

    private void stopFrames() {
        if (framePosted) {
            removeCallbacks(frameRunnable);
            framePosted = false;
        }
        float target = darkTheme ? 1f : 0f;
        if (nightMix != target) {
            nightMix = target;
            updateSurfaceColor();
        }
    }

    private void updateSurfaceColor() {
        int color = blendColor(PAPER_DAY, PAPER_NIGHT, nightMix);
        if (surface != null && color != surfaceColor) {
            surfaceColor = color;
            surface.setColor(color);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        updateAnimationState();
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        stopFrames();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        updateAnimationState();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        updateAnimationState();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final int width = getWidth();
        final int height = getHeight();
        if (width <= 0 || height <= 0) return;

        final float preferredRadius = BASE_RADIUS_DP * scale;
        final float fit = Math.min(1f, Math.min(width, height) / (2f * EXTENT * preferredRadius));
        final float radius = preferredRadius * fit;
        if (radius < 1f) return;

        final float omegaT = (float) ((elapsedMs % LOOP_MS) * (Math.PI * 2.0 / LOOP_MS));
        final float breath = (float) Math.sin(5f * omegaT);
        final float breath2 = (float) Math.sin(2f * omegaT + 0.65f);
        final float breath01 = 0.5f + 0.5f * breath;
        final float baseRadius = radius * (1f + 0.020f * breath + 0.006f * breath2);

        ensureShaders(radius, nightMix);
        final Palette palette = activePalette;

        final int saved = canvas.save();
        canvas.translate(width * 0.5f, height * 0.5f);

        // 1. Soft paper halo: only the orb region is painted, never a full-screen clear.
        final float haloScale = 1.02f + 0.045f * breath01;
        int haloLayer = canvas.save();
        canvas.scale(haloScale, haloScale);
        haloPaint.setAlpha(Math.round(255f * (0.78f + 0.22f * breath01)));
        canvas.drawCircle(0f, 0.02f * radius, 1.64f * radius, haloPaint);
        canvas.restoreToCount(haloLayer);

        // 2. Two staggered wave rings, expanding from behind the orb.
        ringPaint.setColor(palette.ringColor);
        final float baseRingAlpha = Color.alpha(palette.ringColor) / 255f;
        final float ringPhase = (elapsedMs % RING_PERIOD_MS) / (float) RING_PERIOD_MS;
        final float ringStroke = 1.35f * scale * fit;
        for (int i = 0; i < 2; i++) {
            float phase = (ringPhase + 0.5f * i) % 1f;
            float inverse = 1f - phase;
            float ease = 1f - inverse * inverse;
            float ringRadius = radius * (0.985f + 0.60f * ease);
            float fadeIn = Math.min(1f, phase / 0.10f);
            fadeIn = fadeIn * fadeIn * (3f - 2f * fadeIn);
            float alpha = baseRingAlpha * fadeIn * (float) Math.pow(inverse, 1.25);
            ringPaint.setAlpha(Math.max(0, Math.min(255, Math.round(alpha * 255f))));
            ringPaint.setStrokeWidth(ringStroke * (1f - 0.35f * phase));
            canvas.drawCircle(0f, 0f, ringRadius, ringPaint);
        }

        // 3. Faint contact shadow beneath the orb.
        int shadowLayer = canvas.save();
        canvas.translate(0f, 0.94f * radius);
        canvas.scale(1f, 0.26f);
        shadowPaint.setAlpha(230);
        canvas.drawCircle(0f, 0f, 0.76f * radius, shadowPaint);
        canvas.restoreToCount(shadowLayer);

        // 4. The orb: clipped to an organic, gently breathing outline.
        buildOrbPath(orbPath, baseRadius, omegaT);
        int orbLayer = canvas.save();
        canvas.clipPath(orbPath);

        basePaint.setAlpha(255);
        canvas.drawCircle(0f, 0f, 1.12f * radius, basePaint);

        // 5. Five soft light clouds drift on slow, closed orbits. Four are translucent washes;
        // the third is screen-blended as the warmest light. All are clipped to the glass.
        for (int i = 0; i < 5; i++) {
            float angle = CLOUD_SPEEDS[i] * omegaT + CLOUD_ANGLES[i];
            float distance = radius * (CLOUD_DISTANCES[i]
                    + 0.050f * (float) Math.sin(DIST_MOD_SPEED[i] * omegaT + DIST_MOD_PHASE[i]));
            float bx = (float) Math.cos(angle) * distance;
            float by = (float) Math.sin(angle) * distance * 0.90f
                    + 0.04f * radius * (float) Math.sin(2f * angle + CLOUD_ANGLES[i]);
            float blobRadius = radius * CLOUD_RADII[i]
                    * (1f + 0.06f * (float) Math.sin(RAD_MOD_SPEED[i] * omegaT + RAD_MOD_PHASE[i]));
            float alphaMod = 0.86f + 0.14f * (float) Math.sin(ALPHA_MOD_SPEED[i] * omegaT + ALPHA_MOD_PHASE[i]);
            matrix.setTranslate(bx, by);
            cloudShaders[i].setLocalMatrix(matrix);
            Paint paint = i == 2 ? screenPaint : cloudPaint;
            paint.setShader(cloudShaders[i]);
            paint.setAlpha(Math.max(0, Math.min(255, Math.round(alphaMod * 255f))));
            canvas.drawCircle(bx, by, blobRadius, paint);
        }

        // 6. Warm inner bloom and a restrained, slowly drifting glass highlight.
        glowPaint.setAlpha(Math.round(255f * (0.86f + 0.14f * breath01)));
        canvas.drawCircle(0f, -0.04f * radius, 0.74f * radius, glowPaint);

        matrix.setTranslate(0.012f * radius * (float) Math.sin(3f * omegaT),
                0.010f * radius * (float) Math.cos(2f * omegaT));
        specShader.setLocalMatrix(matrix);
        specPaint.setAlpha(255);
        canvas.drawCircle(-0.32f * radius, -0.42f * radius, 0.72f * radius, specPaint);

        // 7. Edge falloff gives the orb spherical depth.
        shadePaint.setAlpha(255);
        canvas.drawCircle(0f, 0f, 1.05f * radius, shadePaint);
        canvas.restoreToCount(orbLayer);

        // 8. Fine paper-tinted rim.
        rimPaint.setColor(palette.rimStrokeColor);
        rimPaint.setStrokeWidth(1.0f * scale * fit);
        canvas.drawPath(orbPath, rimPaint);

        canvas.restoreToCount(saved);
    }

    private void buildOrbPath(Path path, float baseRadius, float omegaT) {
        path.reset();
        for (int i = 0; i <= SEGMENTS; i++) {
            float angle = TAU * i / SEGMENTS;
            float wobble = 0.50f * (float) Math.sin(3f * angle + 10f * omegaT)
                    + 0.32f * (float) Math.cos(4f * angle - 12f * omegaT)
                    + 0.36f * (float) Math.sin(2f * angle + 7f * omegaT + 1.2f);
            float r = baseRadius * (1f + 0.026f * wobble);
            float x = (float) Math.cos(angle) * r;
            float y = (float) Math.sin(angle) * r;
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
    }

    private void ensureShaders(float radius, float mix) {
        if (shadersBuilt && Math.abs(radius - shaderRadius) < 0.01f
                && Math.abs(mix - shaderMix) < 0.002f) {
            return;
        }
        final Palette p = blendPalette(DAY_PALETTE, NIGHT_PALETTE, mix);

        baseShader = new RadialGradient(-0.26f * radius, -0.33f * radius, 1.46f * radius,
                p.baseColors, BASE_STOPS, Shader.TileMode.CLAMP);

        final int halo = p.haloColor;
        final int haloMid = withAlpha(halo, Math.round(Color.alpha(halo) * 0.38f));
        haloShader = new RadialGradient(0f, 0.02f * radius, 1.64f * radius,
                new int[]{halo, haloMid, withAlpha(halo, 0)}, HALO_STOPS, Shader.TileMode.CLAMP);

        shadowShader = new RadialGradient(0f, 0f, 0.76f * radius,
                new int[]{p.shadowColor, withAlpha(p.shadowColor, 0)}, GLOW_STOPS, Shader.TileMode.CLAMP);

        for (int i = 0; i < 5; i++) {
            int color = p.cloudColors[i];
            int core = withAlpha(color, Math.round(Color.alpha(color) * 0.86f));
            cloudShaders[i] = new RadialGradient(0f, 0f, CLOUD_RADII[i] * radius,
                    new int[]{color, core, withAlpha(color, 0)}, CLOUD_STOPS, Shader.TileMode.CLAMP);
        }

        glowShader = new RadialGradient(0f, -0.04f * radius, 0.74f * radius,
                new int[]{p.glowColor, withAlpha(p.glowColor, 0)}, GLOW_STOPS, Shader.TileMode.CLAMP);

        specShader = new RadialGradient(-0.32f * radius, -0.42f * radius, 0.72f * radius,
                p.specColors, SPEC_STOPS, Shader.TileMode.CLAMP);

        int shade = p.rimShadeColor;
        int clearShade = withAlpha(shade, 0);
        rimShadeShader = new RadialGradient(0f, 0f, 1.05f * radius,
                new int[]{clearShade, clearShade, shade}, RIM_STOPS, Shader.TileMode.CLAMP);

        haloPaint.setShader(haloShader);
        shadowPaint.setShader(shadowShader);
        basePaint.setShader(baseShader);
        glowPaint.setShader(glowShader);
        specPaint.setShader(specShader);
        shadePaint.setShader(rimShadeShader);
        activePalette = p;
        shaderRadius = radius;
        shaderMix = mix;
        shadersBuilt = true;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00ffffff) | ((alpha & 0xff) << 24);
    }

    private static int blendColor(int from, int to, float t) {
        if (t <= 0f) return from;
        if (t >= 1f) return to;
        int a = Math.round(Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * t);
        int r = Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * t);
        int g = Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * t);
        int b = Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int[] blendColors(int[] from, int[] to, float t) {
        int[] out = new int[from.length];
        for (int i = 0; i < from.length; i++) out[i] = blendColor(from[i], to[i], t);
        return out;
    }

    private static Palette blendPalette(Palette from, Palette to, float t) {
        if (t <= 0f) return from;
        if (t >= 1f) return to;
        return new Palette(
                blendColor(from.paperColor, to.paperColor, t),
                blendColors(from.baseColors, to.baseColors, t),
                blendColors(from.cloudColors, to.cloudColors, t),
                blendColor(from.glowColor, to.glowColor, t),
                blendColors(from.specColors, to.specColors, t),
                blendColor(from.rimShadeColor, to.rimShadeColor, t),
                blendColor(from.rimStrokeColor, to.rimStrokeColor, t),
                blendColor(from.ringColor, to.ringColor, t),
                blendColor(from.haloColor, to.haloColor, t),
                blendColor(from.shadowColor, to.shadowColor, t));
    }

    private static final class Palette {
        final int paperColor;
        final int[] baseColors;
        final int[] cloudColors;
        final int glowColor;
        final int[] specColors;
        final int rimShadeColor;
        final int rimStrokeColor;
        final int ringColor;
        final int haloColor;
        final int shadowColor;

        Palette(int paperColor, int[] baseColors, int[] cloudColors, int glowColor,
                int[] specColors, int rimShadeColor, int rimStrokeColor, int ringColor,
                int haloColor, int shadowColor) {
            this.paperColor = paperColor;
            this.baseColors = baseColors;
            this.cloudColors = cloudColors;
            this.glowColor = glowColor;
            this.specColors = specColors;
            this.rimShadeColor = rimShadeColor;
            this.rimStrokeColor = rimStrokeColor;
            this.ringColor = ringColor;
            this.haloColor = haloColor;
            this.shadowColor = shadowColor;
        }
    }
}
