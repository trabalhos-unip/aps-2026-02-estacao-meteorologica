package br.com.aps.meteorologia.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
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
 * Desenha o widget Medidas. As coordenadas são as do desenho aprovado: 342 x 164 no tamanho
 * grande e 164 x 164 no pequeno; a escala adapta ao espaço que a tela inicial der.
 */
final class GaugesPainter {

    /** Limite de pixels por imagem, para o conjunto de tamanhos caber no que o Android aceita. */
    private static final float MAX_PIXELS = 1_300_000f;
    private static final float HEIGHT = 164f;
    private static final float WIDE = 342f;
    private static final float WIDE_FROM = 1.5f;

    private record Colors(int from, int to, int ink, int muted, int track, int water, int sock, int shadow) {}

    private static final Colors SUN = light(0xFFF3F6FB, 0xFFFBE2A0);
    private static final Colors OVERCAST = light(0xFFF3F6FB, 0xFFCFDCEC);
    private static final Colors RAIN = dark(0xFF5F7FAE, 0xFF33507F, 0xFFFFFFFF, 0xFFDFE8F6);
    private static final Colors NIGHT = dark(0xFF16264B, 0xFF070D1E, 0xFFF2F6FF, 0xFFB4C2DC);

    private final Context context;
    private final Typeface light;
    private final Typeface regular;
    private final Typeface semibold;

    GaugesPainter(Context context) {
        this.context = context;
        this.light = context.getResources().getFont(R.font.sora_light);
        this.regular = context.getResources().getFont(R.font.sora_regular);
        this.semibold = context.getResources().getFont(R.font.sora_semibold);
    }

    private static Colors light(int from, int to) {
        return new Colors(from, to, 0xFF10223F, 0xFF485A78, 0xBFFFFFFF, 0xFF3D86E0, 0xFF2F7BDC, 0x6B46587C);
    }

    private static Colors dark(int from, int to, int ink, int muted) {
        return new Colors(from, to, ink, muted, 0x29FFFFFF, 0xFF5AA0F5, 0xFF8FC0FF, 0x80000814);
    }

    private static Colors colorsOf(Sky.Palette palette) {
        return switch (palette) {
            case SUN -> SUN;
            case OVERCAST -> OVERCAST;
            case RAIN -> RAIN;
            case NIGHT, NIGHT_CLEAR -> NIGHT;
        };
    }

    /** O horário da atualização é nulo enquanto não houver uma. */
    Bitmap paint(City city, Reading reading, String updated, float widthDp, float heightDp) {
        Sky sky = Sky.of(reading);
        Colors colors = colorsOf(sky.palette());
        Frame frame = new Frame(widthDp, heightDp, colors, sky.palette());
        if (frame.wide) {
            float taken = updated == null ? 0
                    : 12 + frame.text(context.getString(R.string.widget_updated, updated), 320, 36, 12, regular, colors.muted, Paint.Align.RIGHT, 150);
            frame.text(city.name(), 22, 36, 13, semibold, colors.ink, Paint.Align.LEFT, 298 - taken);
            frame.temperature(reading.temperature(), 20, 100, 54);
            frame.text(sky.label(), 22, 134, 14, regular, colors.muted, Paint.Align.LEFT, 126);
            frame.gauges(reading, new float[] {178, 236, 294}, 70, 24, true);
        } else {
            float end = frame.temperature(reading.temperature(), 18, 56, 42);
            frame.text(sky.shortLabel(), 148, 38, 12, semibold, colors.muted, Paint.Align.RIGHT, 148 - end - 6);
            if (updated != null) frame.text(updated, 148, 55, 11, regular, colors.muted, Paint.Align.RIGHT, 148 - end - 6);
            frame.gauges(reading, new float[] {36, 82, 128}, 100, 19, false);
        }
        return frame.bitmap;
    }

    /** Cartão sem medidas: ainda sem cidade ou sem previsão guardada. */
    Bitmap paintMessage(String title, String shortTitle, float widthDp, float heightDp) {
        Frame frame = new Frame(widthDp, heightDp, OVERCAST, Sky.Palette.OVERCAST);
        float center = frame.wide ? WIDE / 2 : HEIGHT / 2;
        frame.text("Meteora", center, 76, frame.wide ? 20 : 17, semibold, OVERCAST.ink, Paint.Align.CENTER, center * 2 - 32);
        frame.text(frame.wide ? title : shortTitle, center, 102, 13, regular, OVERCAST.muted, Paint.Align.CENTER, center * 2 - 24);
        return frame.bitmap;
    }

    /** Raio dos cantos que o próprio Android usa nos widgets; antes do 12, o do desenho. */
    private float cornerRadius(float density) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return 26 * density;
        return context.getResources().getDimension(android.R.dimen.system_app_widget_background_radius)
                * density / context.getResources().getDisplayMetrics().density;
    }

    /** Imagem com fundo pronto e a tela já nas coordenadas do desenho. */
    private final class Frame {
        final Bitmap bitmap;
        final Canvas canvas;
        final boolean wide;
        final Colors colors;

        Frame(float widthDp, float heightDp, Colors colors, Sky.Palette palette) {
            this.colors = colors;
            this.wide = widthDp / heightDp >= WIDE_FROM;
            float density = context.getResources().getDisplayMetrics().density;
            density = Math.min(density, (float) Math.sqrt(MAX_PIXELS / (widthDp * heightDp)));
            float width = widthDp * density;
            float height = heightDp * density;
            bitmap = Bitmap.createBitmap(Math.max(1, Math.round(width)), Math.max(1, Math.round(height)), Bitmap.Config.ARGB_8888);
            canvas = new Canvas(bitmap);
            float base = wide ? WIDE : HEIGHT;
            float scale = Math.min(width / base, height / HEIGHT);
            background(width, height, palette, scale, cornerRadius(density));
            canvas.translate((width - base * scale) / 2, (height - HEIGHT * scale) / 2);
            canvas.scale(scale, scale);
        }

        private void background(float width, float height, Sky.Palette palette, float scale, float radius) {
            // o degradê do SVG corre na caixa do cartão: a direção (.6, 1) é relativa a largura e altura
            Paint paint = fill(0xFFFFFFFF);
            LinearGradient gradient = new LinearGradient(0, 0, .6f, 1, colors.from, colors.to, Shader.TileMode.CLAMP);
            android.graphics.Matrix box = new android.graphics.Matrix();
            box.setScale(width, height);
            gradient.setLocalMatrix(box);
            paint.setShader(gradient);
            canvas.drawRoundRect(0, 0, width, height, radius, radius, paint);

            if (palette == Sky.Palette.SUN) {
                Paint glow = fill(0xFFFFFFFF);
                glow.setShader(new RadialGradient(width * .1f, 0, height * .95f, 0x80FFC53D, 0x00FFC53D, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(0, 0, width, height, radius, radius, glow);
            }
            if (palette == Sky.Palette.NIGHT_CLEAR) stars(width, height, scale);
        }

        private void stars(float width, float height, float scale) {
            int columns = Math.max(1, (int) (width / scale));
            int rows = Math.max(1, (int) (height / scale));
            for (int i = 0; i < 15; i++) {
                float x = ((i * 97 * 7 + 31) % columns) * scale;
                float y = ((i * i * 53 + i * 41 * 7 + 13) % rows) * scale;
                Paint star = fill(0xFFFFFFFF);
                star.setAlpha(Math.round(255 * (.25f + (i % 4) * .13f)));
                canvas.drawCircle(x, y, (.5f + (i % 3) * .28f) * scale, star);
            }
        }

        /** Número com a sombra longa do relógio de sol. Devolve onde ele termina. */
        float temperature(double value, float x, float y, float size) {
            String text = Math.round(value) + "°";
            TextPaint ink = textPaint(size, light, colors.ink, Paint.Align.LEFT);
            TextPaint shadow = textPaint(size, light, colors.shadow, Paint.Align.LEFT);
            shadow.setMaskFilter(new BlurMaskFilter(size * .045f * 2, BlurMaskFilter.Blur.NORMAL));
            canvas.drawText(text, x - size * .13f, y + size * .12f, shadow);
            canvas.drawText(text, x, y, ink);
            return x + ink.measureText(text);
        }

        /** Escreve em uma linha e devolve a largura ocupada. */
        float text(String text, float x, float y, float size, Typeface face, int color, Paint.Align align, float maxWidth) {
            TextPaint paint = textPaint(size, face, color, align);
            // encolhe um pouco antes de cortar com reticências
            float needed = paint.measureText(text);
            if (needed > maxWidth) paint.setTextSize(Math.max(size * .8f, size * maxWidth / needed));
            String line = TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString();
            canvas.drawText(line, x, y, paint);
            return paint.measureText(line);
        }

        void gauges(Reading reading, float[] columns, float cy, float r, boolean labels) {
            humidity(reading.humidity(), columns[0], cy, r);
            rainChance(reading.rainChance(), columns[1], cy, r);
            wind(reading.wind(), columns[2], cy, r);
            String[] values = {percent(reading.humidity()), percent(reading.rainChance()), plain(reading.wind())};
            String[] names = {"Umidade", "Chuva", "km/h"};
            for (int i = 0; i < columns.length; i++) {
                text(values[i], columns[i], cy + r + 22, labels ? 14 : 13, semibold, colors.ink, Paint.Align.CENTER, 56);
                if (labels) text(names[i], columns[i], cy + r + 39, 12, regular, colors.muted, Paint.Align.CENTER, 56);
            }
        }

        /** Umidade: água no copo redondo. */
        private void humidity(Integer value, float x, float cy, float r) {
            canvas.drawCircle(x, cy, r, fill(colors.track));
            if (value == null) return;
            float level = cy + r - 2 * r * value / 100f;
            Path water = new Path();
            water.moveTo(x - r, level);
            water.rQuadTo(r / 2, -5, r, 0);
            water.rQuadTo(r / 2, 5, r, 0);
            water.lineTo(x + r, cy + r);
            water.lineTo(x - r, cy + r);
            water.close();
            Path glass = new Path();
            glass.addCircle(x, cy, r, Path.Direction.CW);
            // interseção de formas em vez de recorte: a borda sai suavizada
            if (value >= 100) water.set(glass);
            else water.op(glass, Path.Op.INTERSECT);
            canvas.drawPath(water, fill(colors.water));
        }

        /** Chance de chuva: coluna do pluviômetro. */
        private void rainChance(Integer value, float x, float cy, float r) {
            RectF tube = new RectF(x - 10, cy - r, x + 10, cy + r);
            canvas.drawRoundRect(tube, 10, 10, fill(colors.track));
            if (value == null) return;
            Path water = new Path();
            water.addRect(x - 10, cy + r - Math.max(2 * r * value / 100f, 3), x + 10, cy + r, Path.Direction.CW);
            Path glass = new Path();
            glass.addRoundRect(tube, 10, 10, Path.Direction.CW);
            water.op(glass, Path.Op.INTERSECT);
            canvas.drawPath(water, fill(colors.water));
        }

        /** Vento: biruta, mais caída com vento fraco. */
        private void wind(Integer value, float column, float cy, float r) {
            float x = column - r * .72f;
            Paint pole = fill(colors.ink);
            pole.setStyle(Paint.Style.STROKE);
            pole.setStrokeWidth(2.5f);
            pole.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(x, cy + r, x, cy - r, pole);
            if (value == null) return;
            canvas.save();
            canvas.translate(x, cy - r + 4);
            canvas.rotate(Windsock.droop(value));
            canvas.scale(r / 24, r / 24);
            canvas.drawPath(polygon(0, -7, 40, -3, 40, 5, 0, 9), fill(Windsock.color(value, colors.sock)));
            canvas.drawPath(polygon(10, -6, 18, -5.2f, 18, 7.2f, 10, 8), fill(0xFFFFFFFF));
            canvas.drawPath(polygon(26, -4.4f, 33, -3.7f, 33, 5.7f, 26, 6.4f), fill(0xFFFFFFFF));
            canvas.restore();
        }
    }

    static String percent(Integer value) {
        return value == null ? "–" : value + "%";
    }

    static String plain(Integer value) {
        return value == null ? "–" : String.valueOf(value);
    }

    private static Paint fill(int color) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        paint.setColor(color);
        return paint;
    }

    private static TextPaint textPaint(float size, Typeface face, int color, Paint.Align align) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(face);
        paint.setTextSize(size);
        paint.setColor(color);
        paint.setTextAlign(align);
        return paint;
    }

    private static Path polygon(float... points) {
        Path path = new Path();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        path.close();
        return path;
    }
}
