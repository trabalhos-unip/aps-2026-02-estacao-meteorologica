package br.com.aps.meteorologia.widget;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Previsão guardada no aparelho: horas em JSON, como vieram da API, e o fuso da cidade. */
record Forecast(String hours, String zone) {

    /** Medidas da hora atual na cidade, ou nulo quando a previsão guardada já não cobre esta hora. */
    Reading at(Instant now) {
        LocalDateTime hour = LocalDateTime.ofInstant(now, ZoneId.of(zone)).truncatedTo(ChronoUnit.HOURS);
        try {
            JSONArray items = new JSONArray(hours);
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);
                if (!hour.equals(LocalDateTime.parse(item.getString("dataHora")))) continue;
                if (item.isNull("temperatura")) return null;
                return new Reading(hour.getHour(), item.getDouble("temperatura"), rounded(item, "umidadeRelativa"),
                        rounded(item, "probabilidadeChuva"), rounded(item, "velocidadeVento"), item.optInt("codigoClima", -1));
            }
            return null;
        } catch (JSONException e) {
            return null;
        }
    }

    private static Integer rounded(JSONObject item, String field) throws JSONException {
        return item.isNull(field) ? null : (int) Math.round(item.getDouble(field));
    }
}
