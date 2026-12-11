
package com.andrews.oro;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Trabajo en segundo plano: lo lanza Android cada ~15 min aunque la app esté cerrada. */
public class OroJob extends JobService {
    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(new Runnable() {
            @Override public void run() {
                try { OroNative.ciclo(getApplicationContext()); } catch (Exception ignored) {}
                jobFinished(params, false);
            }
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) { return true; }
}
