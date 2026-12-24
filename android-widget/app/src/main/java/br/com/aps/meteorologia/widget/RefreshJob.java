package br.com.aps.meteorologia.widget;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import java.io.IOException;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Atualização automática em dois passos. TICK roda a cada 30 minutos mesmo sem internet: redesenha
 * com a hora certa da previsão guardada e pede FETCH, que espera a internet e busca a previsão nova.
 */
public final class RefreshJob extends JobService {

    static final int TICK = 1;
    static final int FETCH = 2;
    private static final long PERIOD_MS = 30 * 60 * 1000L;

    private ExecutorService executor;

    static void start(Context context) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        // reagendar zeraria a contagem dos 30 minutos
        if (scheduler.getPendingJob(TICK) == null) {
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
            boolean retry = false;
            if (parameters.getJobId() == FETCH) retry = !fetch(this, new MeteoraApi(MeteoraApi.SITE), Instant.now());
            MeteoraWidget.redraw(this);
            if (parameters.getJobId() == TICK) fetchSoon(this);
            jobFinished(parameters, retry);
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters parameters) {
        return parameters.getJobId() == FETCH;
    }

    /** Devolve falso quando vale tentar de novo; a previsão guardada continua valendo. */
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
