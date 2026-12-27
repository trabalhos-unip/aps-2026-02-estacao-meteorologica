package br.com.aps.meteorologia.widget;

import android.graphics.Path;
import android.graphics.PointF;
import java.util.List;

/** Curva suave que passa por todos os pontos. */
final class Curve {

    private Curve() {}

    static Path of(List<PointF> points) {
        Path path = new Path();
        if (!points.isEmpty()) path.moveTo(points.get(0).x, points.get(0).y);
        return follow(path, points);
    }

    /** Continua um caminho que já está no primeiro ponto. */
    static Path follow(Path path, List<PointF> points) {
        for (int i = 0; i + 1 < points.size(); i++) {
            PointF before = points.get(Math.max(i - 1, 0));
            PointF from = points.get(i);
            PointF to = points.get(i + 1);
            PointF after = points.get(Math.min(i + 2, points.size() - 1));
            path.cubicTo(from.x + (to.x - before.x) / 6, from.y + (to.y - before.y) / 6,
                    to.x - (after.x - from.x) / 6, to.y - (after.y - from.y) / 6, to.x, to.y);
        }
        return path;
    }
}
