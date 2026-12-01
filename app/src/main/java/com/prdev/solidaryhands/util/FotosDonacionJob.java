package com.prdev.solidaryhands.util;

import android.app.job.JobParameters;
import android.app.job.JobService;

import java.util.concurrent.Future;

public class FotosDonacionJob extends JobService {
    private JobParameters ejecucion;
    private Future<?> tarea;

    @Override
    public boolean onStartJob(JobParameters params) {
        ejecucion = params;
        tarea = FotosDonacionServicio.sincronizarPendientes(this, repetir -> {
            if (ejecucion != params) return;
            ejecucion = null;
            tarea = null;
            jobFinished(params, repetir);
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        if (ejecucion == params) {
            ejecucion = null;
            if (tarea != null) tarea.cancel(true);
            tarea = null;
        }
        return true;
    }
}
