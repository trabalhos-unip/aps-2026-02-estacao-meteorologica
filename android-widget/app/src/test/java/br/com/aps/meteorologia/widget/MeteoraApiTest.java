package br.com.aps.meteorologia.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class MeteoraApiTest {

    private static final Instant NOW = Instant.parse("2026-12-24T19:30:00Z");
    private static final City CITY = new City("São Paulo", "SP");
    private static final String STATION = "{\"fusoHorario\":\"America/Sao_Paulo\"}";
    private static final String HOURS = "[{\"dataHora\":\"2026-12-24T16:00:00\",\"temperatura\":25.0}]";

    private final List<String> requests = new CopyOnWriteArrayList<>();
    private boolean registered = true;
    private String hours = HOURS;
    private String live;
    private String past;
    private final MockWebServer server = new MockWebServer();
    private MeteoraApi api;

    @Before
    public void startServer() throws IOException {
        server.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest request) {
                String call = request.getMethod() + " " + request.getPath() + request.getBody().readUtf8();
                requests.add(call);
                if (call.startsWith("GET /api/estacao?") && !registered) return new MockResponse().setResponseCode(404);
                if (call.contains("/leituras/")) return live == null ? new MockResponse().setResponseCode(404) : new MockResponse().setBody(live);
                if (call.contains("/sugestoes")) return new MockResponse().setBody("[{\"cidade\":\"São Paulo\",\"estado\":\"PE\"},{\"cidade\":\"São Paulo\",\"estado\":\"PE\"},{\"cidade\":\"São Paulo\",\"estado\":\"PB\"}]");
                if (call.contains("/historico")) return past == null ? new MockResponse().setResponseCode(500) : new MockResponse().setBody(past);
                return new MockResponse().setBody(call.contains("/api/estacao") ? STATION : hours);
            }
        });
        server.start();
        api = new MeteoraApi("http://" + server.getHostName() + ":" + server.getPort());
    }

    @After
    public void stopServer() throws IOException {
        server.shutdown();
    }

    @Test
    public void asksForTodayAndTheNextDaysInTheCityClockAndRegistersUse() throws IOException {
        assertEquals(25.0, api.forecast(CITY, NOW).at(NOW).temperature(), 0);
        assertEquals("GET /api/estacao?cidade=S%C3%A3o+Paulo&estado=SP", requests.get(0));
        assertEquals("GET /api/resumos-horarios/previsoes?inicio=2026-12-24T00:00:00&fim=2026-12-27T00:00:00&cidade=S%C3%A3o+Paulo&estado=SP", requests.get(1));
    }

    @Test
    public void bringsTheSameLiveReadingAsTheSite() throws IOException {
        live = "{\"dataHoraFonte\":\"2026-12-24T16:30:00\",\"temperatura\":27.2}";
        Forecast forecast = api.forecast(CITY, NOW);
        assertEquals(27.2, forecast.at(NOW).temperature(), 0);
        assertEquals(NOW, forecast.updatedAt());
    }

    @Test
    public void thePastHoursOfTodayComeFromTheHistoryAndTheForecastWinsOnRepeats() throws IOException {
        past = "[{\"dataHora\":\"2026-12-24T09:00:00\",\"temperatura\":18.0},{\"dataHora\":\"2026-12-24T16:00:00\",\"temperatura\":1.0}]";
        Forecast forecast = api.forecast(CITY, NOW);
        Reading[] today = forecast.day(java.time.LocalDate.parse("2026-12-24"));
        assertEquals(18.0, today[9].temperature(), 0);
        assertEquals(25.0, today[16].temperature(), 0);
        assertEquals(25.0, forecast.at(NOW).temperature(), 0);
    }

    @Test
    public void registersACityTheSiteDoesNotKnowYet() throws IOException {
        registered = false;
        api.forecast(CITY, NOW);
        assertTrue(requests.get(1).startsWith("POST /api/estacao{"));
        assertTrue(requests.get(1).contains("São Paulo"));
    }

    @Test
    public void refusesAnswersWithoutTheCurrentHour() {
        hours = "[]";
        assertThrows(IOException.class, () -> api.forecast(CITY, NOW));
        hours = "<html>";
        assertThrows(IOException.class, () -> api.forecast(CITY, NOW));
    }

    @Test
    public void suggestionsComeWithoutRepeats() throws IOException {
        assertEquals(List.of(new City("São Paulo", "PE"), new City("São Paulo", "PB")), api.suggestions("são paulo"));
    }
}
