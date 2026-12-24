package br.com.aps.meteorologia.widget;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.Instant;

/** O que fica no aparelho: a cidade e a última previsão recebida. */
final class Store {

    private final SharedPreferences preferences;

    Store(Context context) {
        preferences = context.getSharedPreferences("widget", Context.MODE_PRIVATE);
    }

    City city() {
        String name = preferences.getString("city", null);
        String state = preferences.getString("state", null);
        return name == null || state == null ? null : new City(name, state);
    }

    Forecast forecast() {
        String hours = preferences.getString("hours", null);
        String zone = preferences.getString("zone", null);
        if (hours == null || zone == null) return null;
        long updatedAt = preferences.getLong("updated_at", 0);
        return new Forecast(hours, zone, preferences.getString("live", null), updatedAt == 0 ? null : Instant.ofEpochMilli(updatedAt));
    }

    /** Cidade e previsão mudam juntas, para o widget nunca mostrar o tempo de uma com o nome de outra. */
    void save(City city, Forecast forecast) {
        edit(city, forecast).apply();
    }

    /** Guarda só se a pessoa não trocou de cidade enquanto a resposta vinha. */
    synchronized void refresh(City city, Forecast forecast) {
        if (city.equals(city())) save(city, forecast);
    }

    private SharedPreferences.Editor edit(City city, Forecast forecast) {
        return preferences.edit().putString("city", city.name()).putString("state", city.state())
                .putString("hours", forecast.hours()).putString("zone", forecast.zone())
                .putString("live", forecast.live())
                .putLong("updated_at", forecast.updatedAt() == null ? 0 : forecast.updatedAt().toEpochMilli());
    }
}
