package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowContentResolver;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Exercises the exact empty schema-v1 shape exported by JARVIS 0.8.5.1 (823). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29})
public final class EmptySchemaOneBackupRestoreTest {
    private Context context;

    private static final String BACKUP =
            "{"
            + "\"format\":\"orbit-assistant-backup\","
            + "\"schemaVersion\":1,"
            + "\"orbitVersionName\":\"0.8.5.1\","
            + "\"orbitVersionCode\":823,"
            + "\"createdAtEpochMillis\":1796034900799,"
            + "\"createdAtUtc\":\"2026-11-30T10:35:00.799Z\","
            + "\"data\":{"
            + "\"preferences\":{"
            + "\"theme_id\":\"orbit.default\","
            + "\"theme_surface\":\"classic\","
            + "\"ai_default_model\":\"gpt-6-luna\","
            + "\"ai_default_strength\":\"medium\","
            + "\"theme_background\":\"classic\","
            + "\"theme_name\":\"Orbit Default\","
            + "\"reminder_app\":\"orbit\","
            + "\"overlay_style_beta2\":true,"
            + "\"theme_schema\":2},"
            + "\"conversations\":[],"
            + "\"actionResults\":{},"
            + "\"memories\":[],"
            + "\"routines\":[],"
            + "\"customCommands\":[],"
            + "\"routineTriggers\":[],"
            + "\"reminders\":[],"
            + "\"savedPlaces\":[],"
            + "\"appProfiles\":[],"
            + "\"notificationConfiguration\":{\"blockedPackages\":[],\"knownApps\":{}},"
            + "\"extensions\":[],\"vault\":[],\"vaultMedia\":[],\"attachments\":[]"
            + "}}";

    private static final class TestKeyStoreProvider extends java.security.Provider {
        TestKeyStoreProvider() {
            super("AndroidKeyStore", 1.0, "Test-only empty AndroidKeyStore");
            put("KeyStore.AndroidKeyStore", OrbitVaultBackupTest.FakeAndroidKeyStore.class.getName());
        }
    }

    @Before public void setUp() {
        if (java.security.Security.getProvider("AndroidKeyStore") == null) {
            java.security.Security.addProvider(new TestKeyStoreProvider());
        }
        context = RuntimeEnvironment.getApplication();
        MemoryStore.clear(context);
        ConversationStore.clear(context);
        context.getSharedPreferences("orbit_todo_v1", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @After public void tearDown() {
        java.security.Security.removeProvider("AndroidKeyStore");
    }

    @Test public void encryptedDriveRestorePreviewDoesNotModifyCurrentLocalData() throws Exception {
        MemoryStore.add(context, MemoryStore.CATEGORY_PREFERENCE, "keep this local memory");
        ConversationStore.save(context, "keep-this-chat", Arrays.asList(
                new AssistantClient.History("user", "keep this local chat")));
        String beforeMemories = MemoryStore.backupJson(context);
        String beforeConversations = ConversationStore.backupJson(context);
        TodoStore.Task localTask = TodoStore.add(context, "keep this local task", 0L);
        assertTrue(localTask != null);
        String beforeTodoTasks = TodoStore.backupJson(context);
        char[] passphrase = "test-only-preview-passphrase".toCharArray();
        try {
            JSONObject envelope = DriveBackupCrypto.encrypt(
                    BACKUP.getBytes(StandardCharsets.UTF_8), passphrase);
            OrbitBackupManager.PreparedRestore prepared =
                    OrbitBackupManager.prepareEncryptedRestore(envelope, passphrase);
            assertTrue(prepared.confirmationMessage().contains("0 chats"));
            assertTrue(prepared.confirmationMessage().contains("0 memories"));
            assertTrue(prepared.confirmationMessage().contains("0 to-do tasks"));
            assertEquals(beforeMemories, MemoryStore.backupJson(context));
            assertEquals(beforeConversations, ConversationStore.backupJson(context));
            assertEquals(beforeTodoTasks, TodoStore.backupJson(context));
        } finally {
            Arrays.fill(passphrase, Character.MIN_VALUE);
        }
    }

    @Test public void exportedFirstRunBackupImportsAndRestoresAsAnEmptySnapshot() throws Exception {
        MemoryStore.add(context, MemoryStore.CATEGORY_PREFERENCE, "temporary local memory");
        ConversationStore.save(context, "temporary-chat", Arrays.asList(
                new AssistantClient.History("user", "temporary chat")));

        Uri uri = Uri.parse("content://test/first-run-schema-one-backup");
        Shadows.shadowOf(context.getContentResolver()).registerInputStream(uri,
                new ByteArrayInputStream(BACKUP.getBytes(StandardCharsets.UTF_8)));

        OrbitBackupManager.PreparedRestore prepared = OrbitBackupManager.prepareRestore(context, uri);
        assertTrue(prepared.confirmationMessage().contains("0 chats"));
        assertTrue(prepared.confirmationMessage().contains("0 memories"));
        assertTrue(prepared.confirmationMessage().contains("0 routines"));
        assertTrue(prepared.confirmationMessage().contains("0 reminders"));
        assertTrue(prepared.confirmationMessage().contains("0 to-do tasks"));

        OrbitBackupManager.restore(context, prepared);

        assertEquals(0, new JSONArray(ConversationStore.backupJson(context)).length());
        assertEquals(0, new JSONArray(MemoryStore.backupJson(context)).length());
        assertEquals(0, TodoStore.list(context).size());
        JSONObject prefs = Prefs.backupSnapshot(context);
        assertEquals("orbit.default", prefs.getString("theme_id"));
        assertEquals("Orbit Default", prefs.getString("theme_name"));
        assertEquals("medium", prefs.getString("ai_default_strength"));
    }
}
