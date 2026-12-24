package br.com.aps.meteorologia.widget;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * O que a última atualização trouxe: horas da previsão e leitura atual em JSON, como vieram da API,
 * o fuso da cidade e quando chegou. Leitura e chegada são nulas se não houver.
 */
record Forecast(String hours, String zone, String live, Instant updatedAt) {

    /** Depois disso a leitura já não representa o agora, e vale a previsão da hora. */
    private static final Duration LIVE_FOR = Duration.ofMinutes(60);
    private static final Duration CLOCK_SKEW = Duration.ofMinutes(15);

    /** Medidas de agora na cidade, ou nulo quando a previsão guardada já não cobre esta hora. */
    Reading at(Instant now) {
        try {
            LocalDateTime time = LocalDateTime.ofInstant(now, ZoneId.of(zone));
            JSONObject hour = hourOf(time.truncatedTo(ChronoUnit.HOURS));
            if (hour == null || hour.isNull("temperatura")) return null;
            JSONObject current = freshLive(time);
            JSONObject source = current == null ? hour : current;
            // a leitura atual não tem chance de chuva, que é sempre da previsão
            return new Reading(time.getHour(), source.getDouble("temperatura"), rounded(source, "umidadeRelativa"),
                    rounded(hour, "probabilidadeChuva"), rounded(source, "velocidadeVento"), source.optInt("codigoClima", -1));
        } catch (JSONException | DateTimeException e) {
            return null;
        }
    }

    private JSONObject hourOf(LocalDateTime hour) throws JSONException {
        JSONArray items = new JSONArray(hours);
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            if (hour.equals(LocalDateTime.parse(item.getString("dataHora")))) return item;
        }
        return null;
    }

    private JSONObject freshLive(LocalDateTime now) {
        if (live == null) return null;
        try {
            JSONObject reading = new JSONObject(live);
            LocalDateTime time = LocalDateTime.parse(reading.getString("dataHoraFonte"));
            boolean fresh = time.isAfter(now.minus(LIVE_FOR)) && time.isBefore(now.plus(CLOCK_SKEW));
            return fresh && !reading.isNull("temperatura") ? reading : null;
        } catch (JSONException | DateTimeException e) {
            return null;
        }
    }

    private static Integer rounded(JSONObject item, String field) throws JSONException {
        return item.isNull(field) ? null : (int) Math.round(item.getDouble(field));
    }
}
