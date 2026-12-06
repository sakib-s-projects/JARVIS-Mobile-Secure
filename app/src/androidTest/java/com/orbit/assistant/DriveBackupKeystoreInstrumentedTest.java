package com.orbit.assistant;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;

/** Runs on Android 10 emulator/device because AndroidKeyStore is not faithfully emulated by JVM tests. */
@RunWith(AndroidJUnit4.class)
public final class DriveBackupKeystoreInstrumentedTest {
    private Context context;

    @Before public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        DriveBackupPassphraseStore.clear(context);
        DriveSessionStore.clear(context);
    }

    @After public void tearDown() {
        DriveBackupPassphraseStore.clear(context);
        DriveSessionStore.clear(context);
    }

    @Test public void automaticBackupPassphraseIsOptInEncryptedAndRevocable() {
        assertFalse(DriveBackupPassphraseStore.isEnabled(context));
        assertNull(DriveBackupPassphraseStore.load(context));

        char[] passphrase = "private-site-backup-2026".toCharArray();
        try {
            assertTrue(DriveBackupPassphraseStore.save(context, passphrase));
            assertTrue(DriveBackupPassphraseStore.isEnabled(context));
            char[] restored = DriveBackupPassphraseStore.load(context);
            assertArrayEquals(passphrase, restored);
            Arrays.fill(restored, Character.MIN_VALUE);

            SharedPreferences prefs = context.getSharedPreferences(
                    "jarvis_drive_auto_backup", Context.MODE_PRIVATE);
            String ciphertext = prefs.getString("encrypted_passphrase", "");
            String iv = prefs.getString("passphrase_iv", "");
            assertFalse(ciphertext.isEmpty());
            assertFalse(iv.isEmpty());
            assertFalse(ciphertext.equals(new String(passphrase)));
            assertFalse(iv.equals(new String(passphrase)));
        } finally {
            Arrays.fill(passphrase, Character.MIN_VALUE);
        }

        DriveBackupPassphraseStore.clear(context);
        assertFalse(DriveBackupPassphraseStore.isEnabled(context));
        assertNull(DriveBackupPassphraseStore.load(context));
    }

    @Test public void corruptedPassphraseCiphertextFailsClosedAndClearsOptIn() {
        char[] passphrase = "private-site-backup-2026".toCharArray();
        try {
            assertTrue(DriveBackupPassphraseStore.save(context, passphrase));
        } finally {
            Arrays.fill(passphrase, Character.MIN_VALUE);
        }
        context.getSharedPreferences("jarvis_drive_auto_backup", Context.MODE_PRIVATE)
                .edit().putString("encrypted_passphrase", "tampered-ciphertext").commit();

        assertNull(DriveBackupPassphraseStore.load(context));
        assertFalse(DriveBackupPassphraseStore.isEnabled(context));
    }

    @Test public void sessionTokenIsEncryptedInPrivatePreferencesAndClearRemovesIt() {
        char[] tokenChars = new char[43];
        Arrays.fill(tokenChars, 'A');
        String token = new String(tokenChars);
        Arrays.fill(tokenChars, Character.MIN_VALUE);
        assertTrue(DriveSessionStore.save(context, token));
        assertEquals(token, DriveSessionStore.load(context));

        SharedPreferences prefs = context.getSharedPreferences("jarvis_drive_session", Context.MODE_PRIVATE);
        String ciphertext = prefs.getString("encrypted_session", "");
        assertFalse(ciphertext.isEmpty());
        assertFalse(ciphertext.equals(token));

        DriveSessionStore.clear(context);
        assertNull(DriveSessionStore.load(context));
        assertFalse(prefs.contains("encrypted_session"));
    }
}
