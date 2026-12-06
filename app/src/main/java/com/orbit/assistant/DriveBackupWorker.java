package com.orbit.assistant;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONObject;

import java.util.Arrays;

/** Performs one encrypted snapshot upload; WorkManager handles network and retry scheduling. */
public final class DriveBackupWorker extends Worker {
    public DriveBackupWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        String session = DriveSessionStore.load(context);
        char[] passphrase = DriveBackupPassphraseStore.load(context);
        if (session == null || passphrase == null) {
            if (passphrase != null) Arrays.fill(passphrase, Character.MIN_VALUE);
            return Result.failure();
        }
        try {
            DriveBackupApi api = new DriveBackupApi(DriveBackupConfig.WORKER_URL);
            // Refresh the 30-day session expiry before uploading. This never extends a revoked session.
            api.renewSession(session);
            if (isStopped()) return Result.failure();
            JSONObject envelope = OrbitBackupManager.createEncryptedBackup(context, passphrase);
            if (isStopped()) return Result.failure();
            api.uploadEncryptedBackup(session, envelope);
            return Result.success();
        } catch (DriveBackupApi.ApiException e) {
            if (e.statusCode == 400 || e.statusCode == 401 || e.statusCode == 403 ||
                    e.statusCode == 404 || e.statusCode == 409 || e.statusCode == 413)
                return Result.failure();
            return Result.retry();
        } catch (IllegalArgumentException e) {
            // Invalid or oversized local data cannot be repaired by a network retry.
            return Result.failure();
        } catch (Exception e) {
            return Result.retry();
        } finally {
            Arrays.fill(passphrase, Character.MIN_VALUE);
        }
    }
}
