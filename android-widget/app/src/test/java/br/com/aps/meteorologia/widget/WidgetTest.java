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

    /** Gera as imagens de build/previews, para comparar com o desenho aprovado. */
    @Test
    public void paintsEveryStateAndSize() throws IOException {
        GaugesPainter painter = new GaugesPainter(app);
        Object[][] states = {
                {"sol", CITY, new Reading(13, 35, 40, 5, 8, 0)},
                {"chuva", CITY, new Reading(16, 22, 88, 85, 24, 63)},
                {"noite", CITY, new Reading(21, 28, 62, 0, 6, 0)},
                {"nublado", new City("São José do Vale do Rio Preto", "RJ"), new Reading(10, 19, 74, 30, 45, 3)},
                {"nuvens", CITY, new Reading(10, 27, 74, 10, 12, 2)},
                {"trovoada", CITY, new Reading(20, -12, 100, 100, 110, 95)},
                {"vazio", CITY, new Reading(12, 9.6, null, null, null, 71)},
        };
        float[][] sizes = {{342, 164}, {313, 170}, {164, 164}, {372, 210}, {300, 110}, {130, 190}};
        for (Object[] state : states) {
            for (float[] size : sizes) {
                Bitmap art = painter.paint((City) state[1], (Reading) state[2], state[0].equals("trovoada") ? "24/12 13:34" : "13:34", size[0], size[1]);
                assertTrue(art.getWidth() * art.getHeight() < 1_310_000);
                save(art, state[0] + "-" + (int) size[0] + "x" + (int) size[1]);
            }
        }
        save(painter.paintMessage(app.getString(R.string.widget_offline), app.getString(R.string.widget_offline_short), 342, 164), "aviso-342x164");
        save(painter.paintMessage(app.getString(R.string.widget_choose), app.getString(R.string.widget_choose_short), 164, 164), "aviso-164x164");
    }

    @Test
    public void paintsTheCityScreen() throws IOException {
        store.save(CITY, FORECAST);
        View screen = Robolectric.buildActivity(CityActivity.class).setup().get().getWindow().getDecorView();
        Bitmap bitmap = Bitmap.createBitmap(screen.getWidth(), screen.getHeight(), Bitmap.Config.ARGB_8888);
        screen.draw(new android.graphics.Canvas(bitmap));
        save(bitmap, "tela-cidade");
        assertNotNull(screen.findViewById(R.id.pin));
    }

    private View inflate(Instant now, SizeF size) {
        Bundle options = new Bundle();
        options.putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, new ArrayList<>(List.of(size)));
        return MeteoraWidget.build(app, options, now).apply(app, new FrameLayout(app));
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
