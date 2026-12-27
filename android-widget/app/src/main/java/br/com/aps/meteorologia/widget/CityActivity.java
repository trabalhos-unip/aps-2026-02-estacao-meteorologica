package br.com.aps.meteorologia.widget;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Única tela do app: escolhe a cidade, mostra a prévia de cada widget e coloca o escolhido na tela inicial. */
public final class CityActivity extends Activity {

    private static final long TYPING_PAUSE_MS = 350;
    private static final int MIN_LETTERS = 3;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final MeteoraApi api = new MeteoraApi(MeteoraApi.SITE);
    private ExecutorService executor;
    private Store store;
    private EditText search;
    private TextView status;
    private ArrayAdapter<String> rows;
    private List<City> found = List.of();
    /** Só a resposta do pedido mais novo vale; as atrasadas são ignoradas. */
    private int latest;
    private int widgetId;
    private Kind kind = Kind.GAUGES;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.city);
        executor = Executors.newFixedThreadPool(2);
        store = new Store(this);
        search = findViewById(R.id.search);
        status = findViewById(R.id.status);
        widgetId = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        reportResult();

        rows = new ArrayAdapter<>(this, R.layout.city_row);
        ListView results = findViewById(R.id.results);
        results.setAdapter(rows);
        results.setOnItemClickListener((list, view, position, id) -> choose(found.get(position)));
        search.addTextChangedListener(new TypingWatcher());
        findViewById(R.id.pin).setOnClickListener(view -> pin());
        offerKinds();
        findViewById(R.id.battery).setOnClickListener(view -> {
            if (!BatteryLimits.open(this)) status.setText(R.string.battery_manual);
        });
        showCurrent();
        if (store.city() != null) RefreshJob.fetchSoon(this);
    }

    /** Volta de uma tela de bateria: o passo já feito some. */
    @Override
    protected void onResume() {
        super.onResume();
        if (search.length() == 0) offerBattery();
    }

    private void offerBattery() {
        BatteryLimits.Step step = store.city() == null ? BatteryLimits.Step.DONE : BatteryLimits.next(this);
        Button battery = findViewById(R.id.battery);
        battery.setVisibility(step == BatteryLimits.Step.DONE ? View.GONE : View.VISIBLE);
        battery.setText(step == BatteryLimits.Step.SAMSUNG_LIST ? R.string.battery_samsung : R.string.battery_allow);
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        executor.shutdownNow();
        super.onDestroy();
    }

    /** Sem cidade escolhida, voltar cancela o widget que estava sendo colocado. */
    private void reportResult() {
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return;
        Intent result = new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        setResult(store.city() == null ? RESULT_CANCELED : RESULT_OK, result);
    }

    private void showCurrent() {
        City city = store.city();
        Moment moment = Moment.load(this, Instant.now());
        Painter.Art art = moment == null ? null : kind.painter(this).paint(moment, 342, 164);
        ImageView preview = findViewById(R.id.preview);
        preview.setVisibility(View.VISIBLE);
        preview.setImageBitmap(art != null ? art.bitmap()
                : MessagePainter.paint(this, getString(city == null ? R.string.city_hint : R.string.no_forecast), "", 342, 164));
        status.setText(city == null ? "" : getString(R.string.showing_city, city.name(), city.state()));
        boolean canPin = city != null && widgetId == AppWidgetManager.INVALID_APPWIDGET_ID;
        findViewById(R.id.pin).setVisibility(canPin ? View.VISIBLE : View.GONE);
        findViewById(R.id.kinds_row).setVisibility(canPin ? View.VISIBLE : View.GONE);
        offerBattery();
    }

    private void offerKinds() {
        RadioGroup kinds = findViewById(R.id.kinds);
        for (Kind offered : Kind.values()) {
            RadioButton option = (RadioButton) getLayoutInflater().inflate(R.layout.kind_option, kinds, false);
            option.setId(View.generateViewId());
            option.setText(offered.title);
            kinds.addView(option);
            if (offered == kind) option.setChecked(true);
            option.setOnClickListener(view -> {
                kind = offered;
                showCurrent();
            });
        }
    }

    /** Com o teclado aberto, a prévia tomaria o lugar da lista em celulares menores. */
    private void makeRoomForResults() {
        findViewById(R.id.preview).setVisibility(View.GONE);
        findViewById(R.id.kinds_row).setVisibility(View.GONE);
        findViewById(R.id.battery).setVisibility(View.GONE);
        findViewById(R.id.pin).setVisibility(View.GONE);
    }

    private void suggest(String term) {
        int request = ++latest;
        status.setText(R.string.searching);
        executor.execute(() -> {
            try {
                List<City> cities = api.suggestions(term);
                answer(request, () -> showSuggestions(cities));
            } catch (IOException e) {
                answer(request, () -> status.setText(R.string.offline));
            }
        });
    }

    private void showSuggestions(List<City> cities) {
        found = cities;
        rows.clear();
        for (City city : cities) rows.add(getString(R.string.city_row, city.name(), city.state()));
        status.setText(cities.isEmpty() ? getString(R.string.no_results) : "");
    }

    private void choose(City city) {
        main.removeCallbacksAndMessages(null);
        int request = ++latest;
        status.setText(getString(R.string.loading_city, city.name()));
        executor.execute(() -> {
            try {
                Forecast forecast = api.forecast(city, Instant.now());
                answer(request, () -> chosen(city, forecast));
            } catch (IOException e) {
                answer(request, () -> status.setText(R.string.offline));
            }
        });
    }

    private void chosen(City city, Forecast forecast) {
        store.save(city, forecast);
        WeatherWidget.redraw(this);
        if (WeatherWidget.anyPlaced(this)) RefreshJob.start(this);
        reportResult();
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish();
            return;
        }
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.setText("");
        showSuggestions(List.of());
        // depois da lista, que limpa a linha de situação
        showCurrent();
    }

    private void answer(int request, Runnable action) {
        main.post(() -> {
            if (request == latest && !isDestroyed()) action.run();
        });
    }

    private void pin() {
        AppWidgetManager manager = getSystemService(AppWidgetManager.class);
        boolean asked = manager.isRequestPinAppWidgetSupported()
                && manager.requestPinAppWidget(new ComponentName(this, kind.provider), null, null);
        if (!asked) status.setText(R.string.pin_manual);
    }

    /** Procura só depois de uma pausa na digitação. */
    private final class TypingWatcher implements TextWatcher {
        @Override
        public void afterTextChanged(Editable text) {
            main.removeCallbacksAndMessages(null);
            latest++;
            String term = text.toString().trim();
            if (term.isEmpty()) showCurrent();
            else makeRoomForResults();
            if (term.length() >= MIN_LETTERS) main.postDelayed(() -> suggest(term), TYPING_PAUSE_MS);
            else {
                found = List.of();
                rows.clear();
            }
        }

        @Override
        public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

        @Override
        public void onTextChanged(CharSequence text, int start, int before, int count) {}
    }
}
