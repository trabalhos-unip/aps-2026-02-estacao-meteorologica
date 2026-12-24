package br.com.aps.meteorologia.widget;

/** Widget Medidas. O nome da classe não pode mudar: é por ele que o Android acha os widgets já colocados. */
public final class MeteoraWidget extends WeatherWidget {

    @Override
    Kind kind() {
        return Kind.GAUGES;
    }
}
