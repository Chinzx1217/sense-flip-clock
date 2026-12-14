package io.github.chinzx1217.senseclock;

import android.annotation.TargetApi;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

/** Android 5+: the weather asked for by the system's own job, once there is a network. The minute alarm
 *  asks too, but it has only a few seconds (a receiver that takes longer is ended by the system) and it may
 *  be cut by a battery saver; this job has the time to try every source, waits for a network by itself and
 *  is tried again by the system (after 1, 2, 4 … minutes) while the weather stays old. */
@TargetApi(21)
public class Fetch extends JobService {
    private static final int ID = 7102;

    /** asks for the job, unless it is waiting already */
    static void ask(Context c) {
        if (android.os.Build.VERSION.SDK_INT < 21) return;
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == ID) return;
            js.schedule(new JobInfo.Builder(ID, new ComponentName(c, Fetch.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setBackoffCriteria(60000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                    .build());
        } catch (Throwable ignored) {}
    }

    @Override public boolean onStartJob(final JobParameters p) {
        final Context c = getApplicationContext();
        new Thread(() -> {
            boolean got = false;
            try { got = W.refresh(c, W.STALE, 25000); } catch (Throwable ignored) {}
            final boolean fresh = got;
            new Handler(Looper.getMainLooper()).post(() -> {
                try {
                    if (fresh) ClockWidget.fresh(c);
                    jobFinished(p, !fresh && W.lastError(c).length() > 0);   // (failed: the system tries again later)
                } catch (Throwable ignored) {}
            });
        }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return true; }
}
