package io.github.chinzx1217.senseclock;

import android.annotation.TargetApi;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** owner 12-12: "the time sometimes stops". The clock goes on by an alarm at each full minute, each one
 *  setting the next; when the system cuts the app in the background (battery savers, cleaners) that chain
 *  breaks and the widget keeps the old time. This is the system's own job, about every 15 minutes, batched
 *  with others by the system (no wake-ups of its own, no battery to speak of): it ties the chain again and
 *  puts the right time on at once. Android 5+ (before: the half-hour widget update does it). */
@TargetApi(21)
public class Heal extends JobService {
    private static final int ID = 7101;

    /** asks for the job once (again after a restart: persisted) */
    static void ensure(Context c) {
        if (android.os.Build.VERSION.SDK_INT < 21) return;
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == ID) return;
            js.schedule(new JobInfo.Builder(ID, new ComponentName(c, Heal.class))
                    .setPeriodic(15 * 60 * 1000L)
                    .setPersisted(true)
                    .build());
        } catch (Throwable ignored) {}
    }

    static void cancel(Context c) {
        if (android.os.Build.VERSION.SDK_INT < 21) return;
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js != null) js.cancel(ID);
        } catch (Throwable ignored) {}
    }

    @Override public boolean onStartJob(JobParameters p) {
        ClockWidget.heal(this);
        return false;
    }

    @Override public boolean onStopJob(JobParameters p) { return false; }
}
