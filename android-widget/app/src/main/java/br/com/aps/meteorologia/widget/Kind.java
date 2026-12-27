package br.com.aps.meteorologia.widget;

import android.content.Context;
import java.util.function.Function;

/** Os widgets que o app oferece, na ordem em que aparecem na tela dele. */
enum Kind {
    GAUGES(MeteoraWidget.class, R.string.kind_gauges, GaugesPainter::new),
    WEEK(WeekWidget.class, R.string.kind_week, WeekPainter::new),
    ACTIVITY(ActivityWidget.class, R.string.kind_activity, ActivityPainter::new),
    RAIN(RainWidget.class, R.string.kind_rain, RainPainter::new),
    MOON(MoonWidget.class, R.string.kind_moon, MoonPainter::new),
    TOMORROW(TomorrowWidget.class, R.string.kind_tomorrow, TomorrowPainter::new);

    final Class<? extends WeatherWidget> provider;
    final int title;
    private final Function<Context, Painter> painter;

    Kind(Class<? extends WeatherWidget> provider, int title, Function<Context, Painter> painter) {
        this.provider = provider;
        this.title = title;
        this.painter = painter;
    }

    Painter painter(Context context) {
        return painter.apply(context);
    }
}
