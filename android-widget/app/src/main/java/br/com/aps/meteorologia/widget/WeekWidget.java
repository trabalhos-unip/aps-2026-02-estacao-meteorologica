package br.com.aps.meteorologia.widget;

/** Widget Próximos 7 dias. */
public final class WeekWidget extends WeatherWidget {

    @Override
    Kind kind() {
        return Kind.WEEK;
    }
}
