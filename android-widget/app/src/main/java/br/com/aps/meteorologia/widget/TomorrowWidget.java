package br.com.aps.meteorologia.widget;

/** Widget Hoje e amanhã. */
public final class TomorrowWidget extends WeatherWidget {

    @Override
    Kind kind() {
        return Kind.TOMORROW;
    }
}
