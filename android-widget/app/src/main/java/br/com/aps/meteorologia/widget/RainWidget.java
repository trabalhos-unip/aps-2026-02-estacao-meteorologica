package br.com.aps.meteorologia.widget;

/** Widget Vai chover? */
public final class RainWidget extends WeatherWidget {

    @Override
    Kind kind() {
        return Kind.RAIN;
    }
}
