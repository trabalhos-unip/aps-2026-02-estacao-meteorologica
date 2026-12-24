package br.com.aps.meteorologia.widget;

/** Widget Atividades. */
public final class ActivityWidget extends WeatherWidget {

    @Override
    Kind kind() {
        return Kind.ACTIVITY;
    }
}
