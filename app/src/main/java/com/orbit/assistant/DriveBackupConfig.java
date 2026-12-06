package com.orbit.assistant;

/** Staging-only endpoint. Never point this configuration at Production. */
public final class DriveBackupConfig {
    public static final String WORKER_URL =
            "https://jarvis-drive-backup-staging.sakib468932.workers.dev";

    private DriveBackupConfig() {}
}
