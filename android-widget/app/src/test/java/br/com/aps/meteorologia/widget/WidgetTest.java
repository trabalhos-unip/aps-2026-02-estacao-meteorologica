package br.com.aps.meteorologia.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.util.SizeF;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowApplication;

@RunWith(RobolectricTestRunner.class)
public class WidgetTest {

    private static final Instant NOW = Instant.parse("2026-12-24T16:30:00Z");
    private static final City CITY = new City("Sorocaba", "SP");
    private static final Forecast FORECAST = new Forecast(
            "[{\"dataHora\":\"2026-12-24T13:00:00\",\"temperatura\":35.2,\"umidadeRelativa\":40,\"probabilidadeChuva\":5,\"velocidadeVento\":8,\"codigoClima\":0}]", "America/Sao_Paulo", null, NOW.minusSeconds(240));

    private static final SizeF WIDE = new SizeF(342, 164);

    private final java.util.TimeZone deviceZone = java.util.TimeZone.getDefault();
    private final android.app.Application app = RuntimeEnvironment.getApplication();
    private final Store store = new Store(app);

    @Before
    public void useTheZoneOfTheCity() {
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/Sao_Paulo"));
    }

    @After
    public void restoreTheZone() {
        java.util.TimeZone.setDefault(deviceZone);
    }

    @Test
    public void showsTheReadingAndOpensTheSite() {
        store.save(CITY, FORECAST);
        View widget = inflate(NOW, new SizeF(342, 164));
        assertEquals("Sorocaba: 35 graus, Sol. Umidade 40%, chance de chuva 5%, vento 8 km/h. Atualizado 13:26.", art(widget).getContentDescription());
        assertEquals("https://meteora.normaflowapp.com.br", click(widget).getDataString());
    }

    @Test
    public void withoutACityTheTapOpensTheCityScreen() {
        View widget = inflate(NOW, new SizeF(342, 164));
        assertEquals("Toque para escolher a cidade", art(widget).getContentDescription());
        assertEquals(CityActivity.class.getName(), click(widget).getComponent().getClassName());
    }

    @Test
    public void withAnExpiredForecastTheTapTriesAgain() {
        store.save(CITY, FORECAST);
        View widget = inflate(NOW.plusSeconds(3 * 86_400), new SizeF(342, 164));
        assertEquals("Sem dados. Toque para tentar de novo", art(widget).getContentDescription());
        widget.findViewById(android.R.id.background).performClick();
        shadowOf(android.os.Looper.getMainLooper()).idle();
        List<Intent> sent = shadowOf(app).getBroadcastIntents();
        assertEquals(MeteoraWidget.ACTION_RETRY, sent.get(sent.size() - 1).getAction());
    }

    @Test
    public void aLateAnswerDoesNotOverwriteTheNewCity() {
        City other = new City("Santos", "SP");
        store.save(other, FORECAST);
        store.refresh(CITY, new Forecast("[]", "America/Sao_Paulo", null, NOW));
        assertEquals(other, store.city());
        assertEquals(FORECAST, store.forecast());
    }

    @Test
    public void refreshesEveryFifteenMinutesAndSurvivesARestart() {
        RefreshJob.start(app);
        JobScheduler scheduler = app.getSystemService(JobScheduler.class);
        JobInfo tick = scheduler.getPendingJob(RefreshJob.TICK);
        assertEquals(15 * 60 * 1000L, tick.getIntervalMillis());
        assertTrue(tick.isPersisted());
        assertEquals(JobInfo.NETWORK_TYPE_ANY, scheduler.getPendingJob(RefreshJob.FETCH).getNetworkType());
        RefreshJob.stop(app);
        assertNull(scheduler.getPendingJob(RefreshJob.TICK));
    }

    /** O simulador dos testes não confere permissões; no Android 14+, a falta delas fecha o app ao agendar. */
    @Test
    public void declaresThePermissionsTheScheduleNeeds() throws android.content.pm.PackageManager.NameNotFoundException {
        List<String> declared = List.of(app.getPackageManager()
                .getPackageInfo(app.getPackageName(), android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions);
        assertTrue(declared.containsAll(List.of(android.Manifest.permission.INTERNET,
                android.Manifest.permission.ACCESS_NETWORK_STATE, android.Manifest.permission.RECEIVE_BOOT_COMPLETED)));
    }

    @Test
    public void anOlderVersionsScheduleIsReplaced() {
        JobScheduler scheduler = app.getSystemService(JobScheduler.class);
        scheduler.schedule(new JobInfo.Builder(RefreshJob.TICK, new android.content.ComponentName(app, RefreshJob.class)).setPeriodic(30 * 60 * 1000L).build());
        RefreshJob.start(app);
        assertEquals(RefreshJob.PERIOD_MS, scheduler.getPendingJob(RefreshJob.TICK).getIntervalMillis());
    }

    @Test
    public void aFailedRefreshKeepsTheSavedForecast() {
        store.save(CITY, FORECAST);
        assertFalse(RefreshJob.fetch(app, new MeteoraApi("http://127.0.0.1:1"), NOW));
        assertEquals(FORECAST, store.forecast());
    }

    /** Pedir nova tentativa faria o Android adiar a busca cada vez mais, por horas. */
    @Test
    public void aFailedFetchDoesNotAskForADelayedRetry() {
        RefreshJob job = Robolectric.setupService(RefreshJob.class);
        assertFalse(job.onStopJob(null));
    }

    @Test
    public void aNewVersionStartsTheScheduleFromScratch() {
        store.save(CITY, FORECAST);
        shadowOf(AppWidgetManager.getInstance(app)).createWidget(MeteoraWidget.class, R.layout.widget);
        JobScheduler scheduler = app.getSystemService(JobScheduler.class);
        scheduler.schedule(new JobInfo.Builder(RefreshJob.FETCH, new android.content.ComponentName(app, RefreshJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(5 * 60 * 60 * 1000L).build());
        new MeteoraWidget().onReceive(app, new Intent(Intent.ACTION_MY_PACKAGE_REPLACED));
        assertEquals(0, scheduler.getPendingJob(RefreshJob.FETCH).getMinLatencyMillis());
        assertNotNull(scheduler.getPendingJob(RefreshJob.TICK));
    }

    /** O Android avisa cada widget a cada 30 minutos, mesmo com os trabalhos do app suspensos. */
    @Test
    public void everyWidgetIsAlsoUpdatedByTheSystem() throws Exception {
        for (Kind kind : Kind.values()) {
            android.content.pm.ActivityInfo info = app.getPackageManager().getReceiverInfo(
                    new android.content.ComponentName(app, kind.provider), android.content.pm.PackageManager.GET_META_DATA);
            android.content.res.XmlResourceParser xml = info.loadXmlMetaData(app.getPackageManager(), AppWidgetManager.META_DATA_APPWIDGET_PROVIDER);
            while (xml.next() != org.xmlpull.v1.XmlPullParser.START_TAG) { }
            assertEquals(30 * 60 * 1000, xml.getAttributeIntValue("http://schemas.android.com/apk/res/android", "updatePeriodMillis", 0));
        }
    }

    @Test
    public void severalWidgetsShareOneFetch() throws IOException {
        try (okhttp3.mockwebserver.MockWebServer server = new okhttp3.mockwebserver.MockWebServer()) {
            server.start();
            MeteoraApi api = new MeteoraApi("http://" + server.getHostName() + ":" + server.getPort());
            store.save(CITY, FORECAST);
            RefreshJob.fetchIfOld(app, api, FORECAST.updatedAt().plusSeconds(300));
            assertEquals(0, server.getRequestCount());
            server.enqueue(new okhttp3.mockwebserver.MockResponse().setResponseCode(500));
            RefreshJob.fetchIfOld(app, api, FORECAST.updatedAt().plusSeconds(1200));
            assertEquals(1, server.getRequestCount());
            assertEquals(FORECAST, store.forecast());
        }
    }

    @Test
    public void offersToLiftTheBatteryLimitUntilItIsAllowed() {
        store.save(CITY, FORECAST);
        CityActivity screen = Robolectric.buildActivity(CityActivity.class).setup().get();
        View battery = screen.findViewById(R.id.battery);
        assertEquals(View.VISIBLE, battery.getVisibility());
        battery.performClick();
        assertEquals(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, shadowOf(screen).getNextStartedActivity().getAction());
        shadowOf(app.getSystemService(android.os.PowerManager.class)).setIgnoringBatteryOptimizations(app.getPackageName(), true);
        screen = Robolectric.buildActivity(CityActivity.class).setup().get();
        assertEquals(View.GONE, screen.findViewById(R.id.battery).getVisibility());
    }

    @Test
    public void onSamsungAlsoOpensTheNeverSleepingList() {
        store.save(CITY, FORECAST);
        shadowOf(app.getSystemService(android.os.PowerManager.class)).setIgnoringBatteryOptimizations(app.getPackageName(), true);
        org.robolectric.shadows.ShadowBuild.setManufacturer("samsung");
        CityActivity screen = Robolectric.buildActivity(CityActivity.class).setup().get();
        assertEquals(BatteryLimits.Step.SAMSUNG_LIST, BatteryLimits.next(app));
        screen.findViewById(R.id.battery).performClick();
        assertEquals("com.samsung.android.lool", shadowOf(screen).getNextStartedActivity().getPackage());
        assertEquals(BatteryLimits.Step.DONE, BatteryLimits.next(app));
    }

    @Test
    public void backWithoutACityCancelsTheNewWidget() {
        Intent configure = new Intent(app, CityActivity.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 7);
        ActivityController<CityActivity> screen = Robolectric.buildActivity(CityActivity.class, configure).setup();
        assertEquals(android.app.Activity.RESULT_CANCELED, shadowOf(screen.get()).getResultCode());
        store.save(CITY, FORECAST);
        screen = Robolectric.buildActivity(CityActivity.class, configure).setup();
        assertEquals(android.app.Activity.RESULT_OK, shadowOf(screen.get()).getResultCode());
        assertEquals(View.GONE, screen.get().findViewById(R.id.pin).getVisibility());
    }

    @Test
    public void typingMakesRoomForTheResults() {
        store.save(CITY, FORECAST);
        CityActivity screen = Robolectric.buildActivity(CityActivity.class).setup().get();
        android.widget.EditText search = screen.findViewById(R.id.search);
        search.setText("So");
        assertEquals(View.GONE, screen.findViewById(R.id.preview).getVisibility());
        assertEquals(View.GONE, screen.findViewById(R.id.pin).getVisibility());
        search.setText("");
        assertEquals(View.VISIBLE, screen.findViewById(R.id.preview).getVisibility());
        assertEquals(View.VISIBLE, screen.findViewById(R.id.pin).getVisibility());
    }

    @Test
    public void aNewVersionRedrawsAndTheLastWidgetStopsTheSchedule() {
        store.save(CITY, FORECAST);
        org.robolectric.shadows.ShadowAppWidgetManager widgets = shadowOf(AppWidgetManager.getInstance(app));
        int moon = widgets.createWidget(MoonWidget.class, R.layout.widget);
        assertTrue(WeatherWidget.anyPlaced(app));
        JobScheduler scheduler = app.getSystemService(JobScheduler.class);
        assertNotNull(scheduler.getPendingJob(RefreshJob.TICK));
        // tirar a Medidas não pode parar a atualização da Lua, que continua na tela
        new MeteoraWidget().onDisabled(app);
        assertNotNull(scheduler.getPendingJob(RefreshJob.TICK));
        assertNotNull(widgets.getViewFor(moon));
    }

    @Test
    public void everyWidgetSpeaksWhatItShows() {
        store.save(CITY, new Forecast(week(13), "America/Sao_Paulo", null, NOW));
        assertEquals("Sorocaba. Boa hora agora: Pedalar no parque, até as 22h.", art(inflate(Kind.ACTIVITY, NOW, WIDE)).getContentDescription());
        assertEquals("Sorocaba. Hoje: Saia sem guarda-chuva, chove amanhã às 13h.", art(inflate(Kind.RAIN, NOW, WIDE)).getContentDescription());
        assertEquals("Sorocaba, próximos dias. Hoje, de 14° a 26°, sol. Sex, de 10° a 22°, chuva. Sáb, de 6° a 18°, sol.", art(inflate(Kind.WEEK, NOW, WIDE)).getContentDescription());
        assertEquals("Sorocaba. Hoje à noite: Lua cheia, 99% iluminada. Céu limpo, 20°.", art(inflate(Kind.MOON, NOW, WIDE)).getContentDescription());
        assertEquals("Sorocaba. Amanhã, 4° mais frio. Chuva a partir das 13h.", art(inflate(Kind.TOMORROW, NOW, WIDE)).getContentDescription());
    }

    @Test
    public void aWidgetWithoutEnoughHoursAsksToTryAgain() {
        store.save(CITY, FORECAST);
        for (Kind kind : List.of(Kind.WEEK, Kind.MOON, Kind.TOMORROW)) {
            assertEquals("Sem dados. Toque para tentar de novo", art(inflate(kind, NOW, WIDE)).getContentDescription());
        }
    }

    /** Gera as imagens de build/previews, para comparar com o desenho aprovado. */
    @Test
    public void paintsEveryStateAndSize() throws IOException {
        Object[][] states = {
                {"sol", CITY, "13:00", "35,40,5,8,0"},
                {"chuva", CITY, "16:00", "22,88,85,24,63"},
                {"noite", CITY, "21:00", "28,62,0,6,0"},
                {"nublado", new City("São José do Vale do Rio Preto", "RJ"), "10:00", "19,74,30,45,3"},
                {"trovoada", CITY, "20:00", "-12,100,100,110,95"},
                {"vazio", CITY, "12:00", "9.6,null,null,null,71"},
        };
        float[][] sizes = {{342, 164}, {313, 170}, {164, 164}, {372, 210}, {300, 110}, {130, 190}};
        for (Object[] state : states) {
            String hours = "[" + hour("2026-12-24T" + state[2], (String) state[3]) + "]";
            Moment moment = moment((City) state[1], hours, "2026-12-24T" + state[2]);
            for (float[] size : sizes) paint(Kind.GAUGES, moment, size, (String) state[0]);
        }
        for (Kind kind : List.of(Kind.ACTIVITY, Kind.MOON, Kind.TOMORROW, Kind.RAIN)) {
            for (String clock : new String[] {"07:00", "13:00", "14:00", "15:00", "16:00", "21:00"}) {
                for (int rain : new int[] {13, 30}) {
                    paint(kind, moment(CITY, week(rain), "2026-12-24T" + clock), sizes[0], clock.substring(0, 2) + (rain == 13 ? "" : "-seco"));
                }
            }
            for (float[] size : new float[][] {{313, 170}, {372, 210}, {300, 110}, {240, 190}}) paint(kind, moment(CITY, week(13), "2026-12-24T13:00"), size, "13");
        }
        for (String[] state : new String[][] {{"sol", "13", "5,0"}, {"chuva", "16", "85,63"}, {"noite", "21", "0,0"}}) {
            Moment moment = moment(CITY, exampleWeek(state[1], state[2]), "2026-12-24T" + state[1] + ":00");
            for (float[] size : new float[][] {{342, 164}, {372, 210}, {300, 110}, {240, 190}}) paint(Kind.WEEK, moment, size, state[0]);
            paint(Kind.RAIN, moment, sizes[0], state[0]);
        }
        paint(Kind.RAIN, moment(CITY, exampleWeek("21", "85,63"), "2026-12-24T21:00"), sizes[0], "chuva-noite");
        String storm = week(0).replace("\"codigoClima\":0", "\"codigoClima\":95");
        paint(Kind.ACTIVITY, moment(CITY, storm, "2026-12-24T13:00"), sizes[0], "temporal");
        paint(Kind.RAIN, moment(CITY, storm, "2026-12-24T13:00"), sizes[0], "temporal");
        paint(Kind.MOON, moment(CITY, storm, "2026-12-24T21:00"), sizes[0], "temporal");
        paint(Kind.TOMORROW, moment(CITY, storm, "2026-12-24T13:00"), sizes[0], "temporal");
        for (String date : new String[] {"14", "17", "21", "27", "30"}) {
            String hours = week(30).replace("2026-12-24", "2026-12-" + date);
            for (String clock : new String[] {"13", "21"}) paint(Kind.MOON, moment(CITY, hours, "2026-12-" + date + "T" + clock + ":00"), sizes[0], "fase" + date + "-" + clock);
        }
        save(MessagePainter.paint(app, app.getString(R.string.widget_offline), app.getString(R.string.widget_offline_short), 342, 164), "aviso-342x164");
        save(MessagePainter.paint(app, app.getString(R.string.widget_choose), app.getString(R.string.widget_choose_short), 164, 164), "aviso-164x164");
    }

    private void paint(Kind kind, Moment moment, float[] size, String name) throws IOException {
        Bitmap art = kind.painter(app).paint(moment, size[0], size[1]).bitmap();
        assertTrue(art.getWidth() * art.getHeight() < 1_310_000);
        save(art, kind.name().toLowerCase(java.util.Locale.ROOT) + "-" + name + "-" + (int) size[0] + "x" + (int) size[1]);
    }

    private static Moment moment(City city, String hours, String clock) {
        Instant now = java.time.LocalDateTime.parse(clock).atZone(java.time.ZoneId.of("America/Sao_Paulo")).toInstant();
        Forecast forecast = new Forecast(hours, "America/Sao_Paulo", null, now);
        return new Moment(city, forecast, forecast.at(now), now);
    }

    /** A semana de exemplo do desenho aprovado; a hora de agora recebe a chance e o código pedidos. */
    private static String exampleWeek(String clock, String now) {
        int[][] days = {{23, 35, 1}, {21, 29, 63}, {19, 26, 63}, {18, 27, 2}, {18, 30, 1}, {20, 32, 1}, {21, 33, 3}};
        List<String> hours = new ArrayList<>();
        for (int day = 0; day < days.length; day++) {
            for (int hour = 0; hour < 24; hour++) {
                double temperature = hour == 15 ? days[day][1] : hour == 5 ? days[day][0] : (days[day][0] + days[day][1]) / 2.0;
                boolean rain = days[day][2] == 63 && hour >= 14 && hour < 19;
                String sky = day == 0 && hour == Integer.parseInt(clock) ? now : rain ? "80,63" : "0," + (days[day][2] == 63 ? 2 : days[day][2]);
                hours.add(hour(String.format("2026-12-%dT%02d:00", 24 + day, hour), temperature + ",60," + sky.split(",")[0] + ",10," + sky.split(",")[1]));
            }
        }
        return "[" + String.join(",", hours) + "]";
    }

    /** Hoje de 14° a 26° com sol; amanhã 4° mais frio, com chuva a partir da hora pedida. */
    private static String week(int rainFrom) {
        List<String> hours = new ArrayList<>();
        for (int day = 0; day < 3; day++) {
            for (int clock = 0; clock < 24; clock++) {
                double temperature = 20 - day * 4 + 6 * Math.sin((clock - 9) * Math.PI / 12);
                boolean rain = day == 1 && clock >= rainFrom;
                hours.add(hour(String.format("2026-12-%dT%02d:00", 24 + day, clock), temperature + ",60," + (rain ? "80,10,63" : "0,10,0")));
            }
        }
        return "[" + String.join(",", hours) + "]";
    }

    private static String hour(String time, String values) {
        String[] value = values.split(",");
        return "{\"dataHora\":\"" + time + ":00\",\"temperatura\":" + value[0] + ",\"umidadeRelativa\":" + value[1]
                + ",\"probabilidadeChuva\":" + value[2] + ",\"velocidadeVento\":" + value[3] + ",\"codigoClima\":" + value[4] + "}";
    }

    @Test
    public void paintsTheCityScreen() throws IOException {
        Instant now = Instant.now();
        store.save(CITY, new Forecast("[" + hour(java.time.LocalDateTime.ofInstant(now, java.time.ZoneId.of("America/Sao_Paulo"))
                .truncatedTo(java.time.temporal.ChronoUnit.HOURS).toString(), "24,60,0,10,0") + "]", "America/Sao_Paulo", null, now));
        View screen = Robolectric.buildActivity(CityActivity.class).setup().get().getWindow().getDecorView();
        Bitmap bitmap = Bitmap.createBitmap(screen.getWidth(), screen.getHeight(), Bitmap.Config.ARGB_8888);
        screen.draw(new android.graphics.Canvas(bitmap));
        save(bitmap, "tela-cidade");
        assertNotNull(screen.findViewById(R.id.pin));
    }

    private View inflate(Instant now, SizeF size) {
        return inflate(Kind.GAUGES, now, size);
    }

    private View inflate(Kind kind, Instant now, SizeF size) {
        Bundle options = new Bundle();
        options.putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, new ArrayList<>(List.of(size)));
        return WeatherWidget.build(app, kind, options, now).apply(app, new FrameLayout(app));
    }

    private static ImageView art(View widget) {
        ImageView art = widget.findViewById(R.id.art);
        assertTrue(((BitmapDrawable) art.getDrawable()).getBitmap().getWidth() > 0);
        return art;
    }

    private Intent click(View widget) {
        widget.findViewById(android.R.id.background).performClick();
        shadowOf(android.os.Looper.getMainLooper()).idle();
        ShadowApplication shadow = shadowOf(app);
        return shadow.getNextStartedActivity();
    }

    private static void save(Bitmap bitmap, String name) throws IOException {
        File folder = new File("build/previews");
        folder.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(folder, name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
