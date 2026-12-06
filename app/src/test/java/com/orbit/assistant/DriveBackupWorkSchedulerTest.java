package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.work.Configuration;
import androidx.work.WorkInfo;
import androidx.work.NetworkType;
import androidx.work.WorkManager;
import androidx.work.testing.WorkManagerTestInitHelper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE)
public final class DriveBackupWorkSchedulerTest {
    @Test public void enableSchedulesOneImmediateAndOneDailyBackupWork() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        Configuration configuration = new Configuration.Builder()
                .setMinimumLoggingLevel(android.util.Log.ERROR)
                .build();
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration);

        DriveBackupPassphraseStore.clear(context);
        assertFalse("Automatic backup must be opt-in", DriveBackupPassphraseStore.isEnabled(context));
        assertFalse(DriveBackupPassphraseStore.load(context) != null);

        assertEquals(NetworkType.CONNECTED, DriveBackupWorkScheduler.backupConstraints().getRequiredNetworkType());
        assertTrue(DriveBackupWorkScheduler.backupConstraints().requiresBatteryNotLow());

        DriveBackupWorkScheduler.enable(context);
        WorkManager manager = WorkManager.getInstance(context);

        List<WorkInfo> initial = manager.getWorkInfosForUniqueWork("jarvis_drive_backup_initial")
                .get(10, TimeUnit.SECONDS);
        List<WorkInfo> daily = manager.getWorkInfosForUniqueWork("jarvis_drive_backup_daily")
                .get(10, TimeUnit.SECONDS);

        assertEquals(1, initial.size());
        assertEquals(1, daily.size());
        assertEquals(WorkInfo.State.ENQUEUED, initial.get(0).getState());
        assertEquals(WorkInfo.State.ENQUEUED, daily.get(0).getState());
        assertFalse(initial.get(0).getTags().isEmpty());
        assertFalse(daily.get(0).getTags().isEmpty());
    }
}
