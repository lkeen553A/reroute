package dev.reroute.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.widget.FrameLayout;

/** Minimal geometric emerald-on-obsidian signal banner artwork. Zero external bitmaps. */
final class NewsArtwork extends FrameLayout {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path route = new Path();
    private final boolean miniature;

    NewsArtwork(Context context, boolean miniature) {
        super(context);
        setWillNotDraw(false);
        this.miniature = miniature;
        if (miniature) setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (miniature) {
            c.scale(w / 20f, h / 20f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(2.1f);
            p.setColor(isActivated() ? 0xfffbbf24 : 0xff6ee7b7);
            route.reset();
            route.moveTo(3.5f, 14.5f);
            route.cubicTo(7.5f, 14.5f, 8.5f, 5.5f, 15.5f, 5.5f);
            c.drawPath(route, p);
            route.reset();
            route.moveTo(12.2f, 2.8f);
            route.lineTo(16.2f, 5.5f);
            route.lineTo(12.2f, 8.3f);
            c.drawPath(route, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(3.5f, 14.5f, 2.1f, p);
            return;
        }

        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, h, w, 0, new int[]{
                0xff0b1214, 0xff0f201d, 0xff13352c, 0xff0d1c1b}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        float unit = Math.min(w / 310f, h / 126f);
        c.save();
        c.translate(.80f * w, .52f * h);
        c.scale(unit, unit);

        p.setShader(new RadialGradient(0, 0, 96, new int[]{
                0x5534d399, 0x2210b981, 0x000b1214}, null, Shader.TileMode.CLAMP));
        c.drawCircle(0, 0, 96, p);

        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0x286ee7b7);
        p.setStrokeWidth(1.2f);
        c.drawCircle(0, 0, 32, p);
        c.drawCircle(0, 0, 54, p);
        p.setColor(0x185eead4);
        c.drawCircle(0, 0, 76, p);

        p.setStrokeWidth(3.2f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(0xff34d399);
        route.reset();
        route.moveTo(-42, 20);
        route.cubicTo(-14, 20, -10, -20, 26, -20);
        c.drawPath(route, p);
        route.reset();
        route.moveTo(15, -31);
        route.lineTo(28, -20);
        route.lineTo(15, -9);
        c.drawPath(route, p);

        p.setStyle(Paint.Style.FILL);
        p.setColor(0xffecfdf5);
        c.drawCircle(-42, 20, 4.5f, p);
        c.drawCircle(26, 20, 3.2f, p);
        c.restore();

        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 0, w * .72f, 0,
                new int[]{0xa80b1014, 0x660b1014, 0x000b1014}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }
}
