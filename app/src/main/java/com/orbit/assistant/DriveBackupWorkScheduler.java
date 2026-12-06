package com.orbit.assistant;

import android.content.Context;

import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

/** Schedules opt-in encrypted cloud backups without a foreground service or continuous polling. */
public final class DriveBackupWorkScheduler {
    private static final String PERIODIC_NAME = "jarvis_drive_backup_daily";
    private static final String INITIAL_NAME = "jarvis_drive_backup_initial";

    private DriveBackupWorkScheduler() {}

    static Constraints backupConstraints() {
        return new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build();
    }

    public static void enable(Context context) {
        Context app = context.getApplicationContext();
        Constraints constraints = backupConstraints();

        OneTimeWorkRequest initial = new OneTimeWorkRequest.Builder(DriveBackupWorker.class)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .build();
        WorkManager.getInstance(app).enqueueUniqueWork(INITIAL_NAME, ExistingWorkPolicy.KEEP, initial);

        PeriodicWorkRequest daily = new PeriodicWorkRequest.Builder(
                DriveBackupWorker.class, 24, TimeUnit.HOURS, 2, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .build();
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(
                PERIODIC_NAME, ExistingPeriodicWorkPolicy.UPDATE, daily);
    }

    public static void disable(Context context) {
        WorkManager manager = WorkManager.getInstance(context.getApplicationContext());
        manager.cancelUniqueWork(INITIAL_NAME);
        manager.cancelUniqueWork(PERIODIC_NAME);
    }
}
