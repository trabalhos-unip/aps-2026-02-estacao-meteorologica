package br.com.aps.meteorologia.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.text.TextPaint;
import android.text.TextUtils;

/**
 * Cartão com a tela nas coordenadas dos desenhos aprovados: 342 x 164 no tamanho largo e 164 x 164
 * no pequeno. A escala adapta ao espaço que a tela inicial der, com o conteúdo no centro.
 */
final class Card {

    static final float HEIGHT = 164f;
    static final float WIDE = 342f;
    /** Limite de pixels por imagem, para o conjunto de tamanhos caber no que o Android aceita. */
    private static final float MAX_PIXELS = 1_300_000f;
    private static final float WIDE_FROM = 1.5f;

    final Context context;
    final Bitmap bitmap;
    final Canvas canvas;
    final boolean wide;
    /** O cartão inteiro nas coordenadas do desenho; passa das medidas dele quando a proporção é outra. */
    final RectF bounds;
    final Typeface light;
    final Typeface regular;
    final Typeface semibold;

    /** @param onlyWide o desenho só existe no tamanho largo */
    Card(Context context, float widthDp, float heightDp, boolean onlyWide) {
        this.context = context;
        light = context.getResources().getFont(R.font.sora_light);
        regular = context.getResources().getFont(R.font.sora_regular);
        semibold = context.getResources().getFont(R.font.sora_semibold);
        wide = onlyWide || widthDp / heightDp >= WIDE_FROM;

        float density = context.getResources().getDisplayMetrics().density;
        density = Math.min(density, (float) Math.sqrt(MAX_PIXELS / (widthDp * heightDp)));
        float width = widthDp * density;
        float height = heightDp * density;
        bitmap = Bitmap.createBitmap(Math.max(1, Math.round(width)), Math.max(1, Math.round(height)), Bitmap.Config.ARGB_8888);
        canvas = new Canvas(bitmap);

        float base = wide ? WIDE : HEIGHT;
        float scale = Math.min(width / base, height / HEIGHT);
        float left = (width / scale - base) / 2;
        float top = (height / scale - HEIGHT) / 2;
        canvas.scale(scale, scale);
        canvas.translate(left, top);
        bounds = new RectF(-left, -top, base + left, HEIGHT + top);
        this.radius = cornerRadius(density) / scale;
    }

    private final float radius;

    /** Raio dos cantos que o próprio Android usa nos widgets; antes do 12, o do desenho. */
    private float cornerRadius(float density) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return 26 * density;
        return context.getResources().getDimension(android.R.dimen.system_app_widget_background_radius)
                * density / context.getResources().getDisplayMetrics().density;
    }

    /** Pinta o cartão inteiro, com os cantos redondos. */
    void fill(Paint paint) {
        canvas.drawRoundRect(bounds, radius, radius, paint);
    }

    void clip() {
        Path card = new Path();
        card.addRoundRect(bounds, radius, radius, Path.Direction.CW);
        canvas.clipPath(card);
    }

    /** Degradê relativo à caixa do cartão, como no SVG: de (0, 0) até (x, y), onde 1 é o lado inteiro. */
    void gradient(float x, float y, int[] colors, float[] stops) {
        LinearGradient gradient = new LinearGradient(0, 0, x, y, colors, stops, Shader.TileMode.CLAMP);
        gradient.setLocalMatrix(boxMatrix());
        Paint paint = paint(0xFFFFFFFF);
        paint.setShader(gradient);
        fill(paint);
    }

    Matrix boxMatrix() {
        Matrix box = new Matrix();
        box.setRectToRect(new RectF(0, 0, 1, 1), bounds, Matrix.ScaleToFit.FILL);
        return box;
    }

    void glow(float x, float y, float r, int color) {
        Paint paint = paint(0xFFFFFFFF);
        paint.setShader(new RadialGradient(x, y, r, color, color & 0x00FFFFFF, Shader.TileMode.CLAMP));
        fill(paint);
    }

    void stars() {
        int columns = Math.max(1, (int) bounds.width());
        int rows = Math.max(1, (int) bounds.height());
        for (int i = 0; i < 15; i++) {
            float x = bounds.left + (i * 97 * 7 + 31) % columns;
            float y = bounds.top + (i * i * 53 + i * 41 * 7 + 13) % rows;
            Paint star = paint(0xFFFFFFFF);
            star.setAlpha(Math.round(255 * (.25f + (i % 4) * .13f)));
            canvas.drawCircle(x, y, .5f + (i % 3) * .28f, star);
        }
    }

    /** Foto cobrindo o cartão inteiro, sem distorcer. */
    void photo(int resource) {
        fill(photoPaint(resource));
    }

    Paint photoPaint(int resource) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        Bitmap photo = BitmapFactory.decodeResource(context.getResources(), resource, options);
        float scale = Math.max(bounds.width() / photo.getWidth(), bounds.height() / photo.getHeight());
        Matrix cover = new Matrix();
        cover.setScale(scale, scale);
        cover.postTranslate(bounds.centerX() - photo.getWidth() * scale / 2, bounds.centerY() - photo.getHeight() * scale / 2);
        android.graphics.BitmapShader shader = new android.graphics.BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        shader.setLocalMatrix(cover);
        Paint paint = paint(0xFFFFFFFF);
        paint.setFilterBitmap(true);
        paint.setShader(shader);
        return paint;
    }

    /** Escreve em uma linha, encolhendo um pouco antes de cortar, e devolve a largura ocupada. */
    float text(String text, float x, float y, float size, Typeface face, int color, Paint.Align align, float maxWidth) {
        TextPaint paint = textPaint(size, face, color, align);
        float needed = paint.measureText(text);
        if (needed > maxWidth) paint.setTextSize(Math.max(size * .8f, size * maxWidth / needed));
        String line = TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString();
        canvas.drawText(line, x, y, paint);
        return paint.measureText(line);
    }

    /** Número com a sombra longa do relógio de sol. Devolve onde ele termina. */
    float temperature(double value, float x, float y, float size, int color, int shadowColor) {
        String text = Math.round(value) + "°";
        TextPaint ink = textPaint(size, light, color, Paint.Align.LEFT);
        TextPaint shadow = textPaint(size, light, shadowColor, Paint.Align.LEFT);
        shadow.setMaskFilter(new BlurMaskFilter(size * .045f * 2, BlurMaskFilter.Blur.NORMAL));
        canvas.drawText(text, x - size * .13f, y + size * .12f, shadow);
        canvas.drawText(text, x, y, ink);
        return x + ink.measureText(text);
    }

    static Paint paint(int color) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        paint.setColor(color);
        return paint;
    }

    static Paint line(int color, float width) {
        Paint paint = paint(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        return paint;
    }

    static Path polygon(float... points) {
        Path path = new Path();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        path.close();
        return path;
    }

    private static TextPaint textPaint(float size, Typeface face, int color, Paint.Align align) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(face);
        paint.setTextSize(size);
        paint.setColor(color);
        paint.setTextAlign(align);
        return paint;
    }
}
