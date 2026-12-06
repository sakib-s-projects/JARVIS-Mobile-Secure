package com.orbit.assistant;

/** Staging-only endpoint. The Worker is not deployed until separate Cloudflare approval. */
public final class DriveBackupConfig {
    public static final String WORKER_URL =
            "https://jarvis-drive-backup-staging.sakib468932.workers.dev";

    private DriveBackupConfig() {}
}
