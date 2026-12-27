package br.com.aps.meteorologia.widget;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;

/** Foto da lua com a sombra da fase, vista do hemisfério sul: a crescente acende pela esquerda. */
final class MoonDisc {

    private static final int DAY_OPACITY = 209;

    private MoonDisc() {}

    /** A lua com a fase da noite, no céu de uma cena; acompanha o corte da imagem. */
    static void inScene(Card card, Moon moon, float x, float y) {
        float scale = Math.max(card.bounds.width() / Card.WIDE, card.bounds.height() / Card.HEIGHT);
        draw(card, moon, card.bounds.centerX() + (x - Card.WIDE / 2) * scale, card.bounds.centerY() + (y - Card.HEIGHT / 2) * scale, 10 * scale, false);
    }

    static void draw(Card card, Moon moon, float x, float y, float radius, boolean day) {
        Canvas canvas = card.canvas;
        Paint layer = new Paint();
        if (day) layer.setAlpha(DAY_OPACITY);
        RectF disc = new RectF(x - radius, y - radius, x + radius, y + radius);
        int saved = canvas.saveLayer(disc.left - 2, disc.top - 2, disc.right + 2, disc.bottom + 2, layer);
        if (!day) canvas.drawCircle(x, y, radius * .98f, Card.paint(0xFF0B1430));
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        Bitmap photo = BitmapFactory.decodeResource(card.context.getResources(), R.drawable.moon, options);
        canvas.drawBitmap(photo, null, disc, new Paint(Paint.FILTER_BITMAP_FLAG));
        canvas.translate(x, y);
        if (moon.phase() > .5) canvas.scale(-1, 1);
        Paint shadow = Card.paint(day ? 0xFF000000 : 0xE0060C1E);
        // de dia a parte escura some no azul do céu
        if (day) shadow.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        canvas.drawPath(shadow(moon.phase(), radius * 1.01f), shadow);
        canvas.restoreToCount(saved);
    }

    /** Lado escuro: meia-volta pela borda do disco e o resto pela linha entre luz e sombra. */
    private static Path shadow(double phase, float edge) {
        double bend = Math.cos(phase * 2 * Math.PI);
        float bulge = (float) Math.abs(bend) * edge;
        Path path = new Path();
        path.arcTo(new RectF(-edge, -edge, edge, edge), -90, 180, true);
        path.arcTo(new RectF(-bulge, -edge, bulge, edge), 90, bend < 0 ? -180 : 180, false);
        path.close();
        return path;
    }
}
