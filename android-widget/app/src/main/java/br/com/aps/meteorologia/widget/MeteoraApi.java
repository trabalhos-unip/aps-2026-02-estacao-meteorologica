package br.com.aps.meteorologia.widget;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** API pública do Meteora. Toda falha, inclusive resposta inesperada, sai como IOException. */
final class MeteoraApi {

    static final String SITE = "https://meteora.normaflowapp.com.br";
    private static final int TIMEOUT_MS = 15_000;
    private static final int MAX_BYTES = 1_000_000;
    /** Dias guardados, para a hora certa continuar aparecendo sem internet. */
    private static final int DAYS_AHEAD = 7;
    /** O que os widgets usam de cada hora; o resto só ocuparia espaço no aparelho. */
    private static final String[] FIELDS = {"dataHora", "temperatura", "umidadeRelativa", "probabilidadeChuva", "velocidadeVento", "codigoClima"};

    private final String base;

    MeteoraApi(String base) {
        this.base = base;
    }

    List<City> suggestions(String term) throws IOException {
        try {
            JSONArray items = new JSONArray(request("GET", "/api/estacao/sugestoes?termo=" + encode(term), null));
            // a API repete cidades homônimas do mesmo estado
            LinkedHashSet<City> cities = new LinkedHashSet<>();
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);
                cities.add(new City(item.getString("cidade"), item.getString("estado")));
            }
            return new ArrayList<>(cities);
        } catch (JSONException e) {
            throw new IOException("Resposta inesperada", e);
        }
    }

    Forecast forecast(City city, Instant now) throws IOException {
        try {
            String zone = new JSONObject(station(city)).getString("fusoHorario");
            LocalDateTime midnight = LocalDateTime.ofInstant(now, ZoneId.of(zone)).truncatedTo(ChronoUnit.DAYS);
            String hours = request("GET", period("previsoes", midnight, midnight.plusDays(DAYS_AHEAD), city), null);
            hours = withPast(hours, city, midnight, midnight.plusDays(1));
            Forecast forecast = new Forecast(hours, zone, live(city), now);
            if (forecast.at(now) == null) throw new IOException("Previsão sem a hora atual");
            return forecast;
        } catch (JSONException | DateTimeException e) {
            throw new IOException("Resposta inesperada", e);
        }
    }

    /** A previsão só traz da última sincronização em diante; as horas que já passaram vêm do histórico. */
    private String withPast(String hours, City city, LocalDateTime from, LocalDateTime to) throws JSONException {
        try {
            JSONArray all = new JSONArray(request("GET", period("historico", from, to, city), null));
            JSONArray ahead = new JSONArray(hours);
            for (int i = 0; i < ahead.length(); i++) all.put(ahead.get(i));
            return slim(all);
        } catch (IOException e) {
            // sem histórico, só a curva de hoje fica incompleta
            return slim(new JSONArray(hours));
        }
    }

    private static String slim(JSONArray hours) throws JSONException {
        JSONArray slim = new JSONArray();
        for (int i = 0; i < hours.length(); i++) slim.put(new JSONObject(hours.getJSONObject(i), FIELDS));
        return slim.toString();
    }

    private static String period(String kind, LocalDateTime from, LocalDateTime to, City city) throws IOException {
        return "/api/resumos-horarios/" + kind + "?inicio=" + iso(from) + "&fim=" + iso(to) + "&" + query(city);
    }

    /** Leitura atual, a mesma que o site mostra. Cidade recém-cadastrada ainda não tem: vale a previsão. */
    private String live(City city) {
        try {
            return request("GET", "/api/leituras/ultima?" + query(city), null);
        } catch (IOException e) {
            return null;
        }
    }

    /** Consultar a estação também registra o uso: sem isso, o coletor deixa de atualizar a cidade. */
    private String station(City city) throws IOException, JSONException {
        try {
            return request("GET", "/api/estacao?" + query(city), null);
        } catch (NotFoundException e) {
            JSONObject body = new JSONObject().put("cidade", city.name()).put("estado", city.state());
            return request("POST", "/api/estacao", body.toString());
        }
    }

    private String request(String method, String path, String body) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(base + path).openConnection();
        try {
            connection.setRequestMethod(method);
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/json");
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json");
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int status = connection.getResponseCode();
            if (status == HttpURLConnection.HTTP_NOT_FOUND) throw new NotFoundException();
            if (status < 200 || status > 299) throw new IOException("HTTP " + status);
            try (InputStream in = connection.getInputStream()) {
                return read(in);
            }
        } finally {
            connection.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int count = in.read(buffer); count >= 0; count = in.read(buffer)) {
            bytes.write(buffer, 0, count);
            if (bytes.size() > MAX_BYTES) throw new IOException("Resposta grande demais");
        }
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String query(City city) throws IOException {
        return "cidade=" + encode(city.name()) + "&estado=" + encode(city.state());
    }

    private static String iso(LocalDateTime time) {
        return time.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }

    private static String encode(String value) throws IOException {
        return URLEncoder.encode(value, "UTF-8");
    }

    private static final class NotFoundException extends IOException {}
}
