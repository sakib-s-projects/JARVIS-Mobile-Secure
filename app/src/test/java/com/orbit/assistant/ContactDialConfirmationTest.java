package com.orbit.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.Application;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.provider.ContactsContract;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowContentResolver;

import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;

/** Contact lookup must reveal the exact resolved number before a protected dial can proceed. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 35})
public final class ContactDialConfirmationTest {
    private Context context;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        EmergencyDialGuard.reset();
        Shadows.shadowOf((Application) context).grantPermissions(Manifest.permission.READ_CONTACTS);
        ShadowContentResolver.registerProviderInternal(ContactsContract.AUTHORITY,
                new FakeContactsProvider("911", "Emergency contact"));
    }

    @Test public void protectedContactIsResolvedAndNumberIsShownBeforeConfirmation() throws Exception {
        AssistantReply.Action contact = new AssistantReply.Action("DIAL_CONTACT",
                new JSONObject().put("name", "Emergency"), false);
        DeviceActionExecutor.Result direct = DeviceActionExecutor.executeDetailed(context, contact);
        assertFalse("a direct executor call cannot bypass the resolved-number guard", direct.success);
        assertNull("a direct contact dial without its own confirmation must not open a dialer",
                Shadows.shadowOf((Application) context).getNextStartedActivity());

        AtomicReference<AssistantReply.Action> preview = new AtomicReference<>();
        AtomicReference<AssistantReply.Action> reported = new AtomicReference<>();
        AtomicReference<DeviceActionExecutor.Result> result = new AtomicReference<>();

        OrbitActionEngine.execute(context, Collections.singletonList(contact),
                (action, onAllow, onCancel) -> {
                    preview.set(action);
                    onCancel.run();
                },
                new OrbitActionEngine.Listener() {
                    @Override public void onStep(AssistantReply.Action action,
                                                 DeviceActionExecutor.Result stepResult,
                                                 int index, int total) {
                        reported.set(action);
                        result.set(stepResult);
                    }
                    @Override public void onFinished(boolean all, int done, int total) {}
                });

        assertNotNull(preview.get());
        assertEquals("DIAL", preview.get().type);
        assertEquals("911", preview.get().params.optString("number"));
        assertTrue(preview.get().requiresConfirmation);
        assertEquals("DIAL_CONTACT", reported.get().type);
        assertEquals("Emergency", reported.get().params.optString("name"));
        assertEquals(DeviceActionExecutor.STATUS_CANCELLED, result.get().status);
        assertFalse(result.get().success);
        assertNull("declining the exact-number preview must not open a dialer",
                Shadows.shadowOf((Application) context).getNextStartedActivity());
        assertFalse(EmergencyDialGuard.hasArmedConfirmation());
    }

    private static final class FakeContactsProvider extends ContentProvider {
        private final String number;
        private final String name;

        FakeContactsProvider(String number, String name) {
            this.number = number;
            this.name = name;
        }

        @Override public boolean onCreate() { return true; }

        @Override public Cursor query(Uri uri, String[] projection, String selection,
                                      String[] selectionArgs, String sortOrder) {
            MatrixCursor cursor = new MatrixCursor(projection);
            Object[] row = new Object[projection.length];
            for (int i = 0; i < projection.length; i++) {
                if (ContactsContract.CommonDataKinds.Phone.NUMBER.equals(projection[i]))
                    row[i] = number;
                else if (ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME.equals(projection[i]))
                    row[i] = name;
            }
            cursor.addRow(row);
            return cursor;
        }

        @Override public Uri insert(Uri uri, ContentValues values) { return null; }
        @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }
        @Override public int update(Uri uri, ContentValues values, String selection,
                                    String[] selectionArgs) { return 0; }
        @Override public String getType(Uri uri) { return null; }
    }
}
