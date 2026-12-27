package br.com.aps.meteorologia.widget;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Atualização automática. TICK roda a cada 15 minutos: busca a previsão nova e redesenha. Sem
 * internet, redesenha com a hora certa da previsão guardada e deixa FETCH esperando a conexão voltar.
 */
public final class RefreshJob extends JobService {

    static final int TICK = 1;
    static final int FETCH = 2;
    /** O menor intervalo que o Android aceita para um trabalho que se repete. */
    static final long PERIOD_MS = 15 * 60 * 1000L;

    private static final Duration FRESH_FOR = Duration.ofMinutes(10);

    private ExecutorService executor;

    static void start(Context context) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        JobInfo tick = scheduler.getPendingJob(TICK);
        // reagendar zera a contagem: só quando falta ou quando veio de uma versão com outro intervalo
        if (tick == null || tick.getIntervalMillis() != PERIOD_MS) {
            scheduler.schedule(job(context, TICK).setPeriodic(PERIOD_MS).setPersisted(true).build());
        }
        fetchSoon(context);
    }

    static void stop(Context context) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        scheduler.cancel(TICK);
        scheduler.cancel(FETCH);
    }

    static void fetchSoon(Context context) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        if (scheduler.getPendingJob(FETCH) != null) return;
        scheduler.schedule(job(context, FETCH).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    }

    private static JobInfo.Builder job(Context context, int id) {
        return new JobInfo.Builder(id, new ComponentName(context, RefreshJob.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        executor = Executors.newSingleThreadExecutor();
    }

    @Override
    public void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    @Override
    public boolean onStartJob(JobParameters parameters) {
        executor.execute(() -> {
            boolean fetched = fetch(this, new MeteoraApi(MeteoraApi.SITE), Instant.now());
            WeatherWidget.redraw(this);
            if (!fetched && parameters.getJobId() == TICK) fetchSoon(this);
            // sem pedir nova tentativa: o Android a adiaria cada vez mais, por horas, e o próximo TICK já tenta de novo
            jobFinished(parameters, false);
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters parameters) {
        return false;
    }

    /** Busca só se a última resposta já tem alguns minutos: cada widget colocado pede a sua atualização. */
    static synchronized void fetchIfOld(Context context, MeteoraApi api, Instant now) {
        Forecast saved = new Store(context).forecast();
        Instant last = saved == null ? null : saved.updatedAt();
        if (last == null || last.isAfter(now) || last.isBefore(now.minus(FRESH_FOR))) fetch(context, api, now);
    }

    /** Devolve falso quando a busca falhou; a previsão guardada continua valendo. */
    static boolean fetch(Context context, MeteoraApi api, Instant now) {
        Store store = new Store(context);
        City city = store.city();
        if (city == null) return true;
        try {
            store.refresh(city, api.forecast(city, now));
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
