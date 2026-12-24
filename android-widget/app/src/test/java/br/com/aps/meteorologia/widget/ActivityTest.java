package br.com.aps.meteorologia.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.function.IntFunction;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class ActivityTest {

    private static final String GOOD = "20,60,0,5,0";
    private static final String RAIN = "20,90,90,5,63";
    private static final String STORM = "20,90,90,5,95";
    private static final String DRIZZLE = "20,75,55,5,51";

    /** O arquivo sai das regras do próprio site (activity-rules.mjs). */
    @Test
    public void givesTheSameAnswersAsTheSite() throws IOException, JSONException {
        JSONArray days = new JSONArray(resource());
        for (int i = 0; i < days.length(); i++) {
            JSONObject day = days.getJSONObject(i);
            Reading[] hours = new Reading[24];
            for (int hour = 0; hour < 24; hour++) {
                JSONArray v = day.getJSONArray("hours").getJSONArray(hour);
                hours[hour] = new Reading(hour, v.getDouble(0), v.getInt(1), v.getInt(2), v.getInt(3), v.getInt(4));
            }
            for (Activity activity : Activity.values()) {
                String where = "dia " + i + ", " + activity;
                JSONArray levels = day.getJSONArray("levels").getJSONArray(activity.ordinal());
                for (int hour = 0; hour < 24; hour++) assertEquals(where + ", " + hour + "h", levels.getInt(hour), activity.level(hours[hour]));
                JSONArray expected = day.getJSONArray("windows").optJSONArray(activity.ordinal());
                Activity.Window window = activity.bestWindow(hours, 8);
                if (expected == null) assertNull(where, window);
                else assertEquals(where, expected.toString(), "[" + window.start() + "," + window.end() + "," + window.level() + "]");
            }
        }
    }

    @Test
    public void suggestsWhatIsGoodNowUntilItStopsBeingGood() {
        Suggestion now = suggestion(14, hour -> hour < 17 ? GOOD : RAIN);
        assertEquals(Suggestion.When.GOOD_NOW, now.when());
        assertEquals(17, now.end());
    }

    @Test
    public void rotatesBetweenTheGoodOnesEachHour() {
        assertEquals(5, java.util.stream.IntStream.range(9, 14).mapToObj(hour -> suggestion(hour, any -> GOOD).activity()).distinct().count());
    }

    @Test
    public void waitsForTheRainToPass() {
        Suggestion later = suggestion(9, hour -> hour < 15 ? RAIN : GOOD);
        assertEquals(Suggestion.When.AFTER_RAIN, later.when());
        assertEquals(15, later.start());
    }

    @Test
    public void lateAtNightTalksAboutTomorrow() {
        Suggestion next = suggestion(23, any -> GOOD);
        assertEquals(Suggestion.When.TOMORROW, next.when());
        assertEquals(5, next.start());
    }

    @Test
    public void isHonestWhenNothingIsGood() {
        assertEquals(Suggestion.When.TOMORROW_CAREFUL, suggestion(9, any -> DRIZZLE).when());
        Suggestion none = suggestion(9, any -> STORM);
        assertEquals(Suggestion.When.NONE, none.when());
        assertNull(none.activity());
    }

    /** Mesmas horas hoje e amanhã. */
    private static Suggestion suggestion(int clock, IntFunction<String> values) {
        StringBuilder hours = new StringBuilder();
        for (int i = 0; i < 48; i++) {
            String[] v = values.apply(i % 24).split(",");
            hours.append(i == 0 ? "[" : ",").append(String.format(
                    "{\"dataHora\":\"2026-12-%dT%02d:00:00\",\"temperatura\":%s,\"umidadeRelativa\":%s,\"probabilidadeChuva\":%s,\"velocidadeVento\":%s,\"codigoClima\":%s}",
                    24 + i / 24, i % 24, v[0], v[1], v[2], v[3], v[4]));
        }
        Instant now = LocalDateTime.of(2026, 12, 24, clock, 10).toInstant(ZoneOffset.UTC);
        return Suggestion.of(new Forecast(hours + "]", "UTC", null, null), now);
    }

    private static String resource() throws IOException {
        try (InputStream in = ActivityTest.class.getResourceAsStream("/activity-rules.json")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
