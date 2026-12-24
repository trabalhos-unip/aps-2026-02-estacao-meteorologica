package br.com.aps.meteorologia.widget;

import android.content.Context;
import java.time.Instant;
import java.time.ZoneId;

/** Tudo o que um widget mostra: a cidade, a previsão e as medidas de agora. */
record Moment(City city, Forecast forecast, Reading reading, Instant now) {

    /** Nulo sem cidade ou quando a previsão guardada já não cobre esta hora. */
    static Moment load(Context context, Instant now) {
        Store store = new Store(context);
        City city = store.city();
        Forecast forecast = store.forecast();
        Reading reading = city == null || forecast == null ? null : forecast.at(now);
        return reading == null ? null : new Moment(city, forecast, reading, now);
    }

    /** Horário da última atualização, no relógio do celular; nulo se ainda não houve. */
    String updated() {
        return UpdateTime.label(forecast.updatedAt(), now, ZoneId.systemDefault());
    }
}
