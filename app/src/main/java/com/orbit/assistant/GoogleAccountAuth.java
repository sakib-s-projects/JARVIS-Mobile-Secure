package com.orbit.assistant;

import android.app.Activity;
import android.os.CancellationSignal;
import android.util.Base64;

import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException;

import java.security.SecureRandom;
import java.util.concurrent.Executor;

/**
 * Google identity for the JARVIS app itself.
 *
 * <p>This is deliberately separate from AiProvider credentials. The Google ID token is consumed
 * only to complete the Credential Manager identity flow and is never persisted or sent to an AI
 * provider. The locally displayed account profile is encrypted by Android Keystore through
 * SecureStore. Drive authorization will use Google's separate AuthorizationClient consent flow.
 */
public final class GoogleAccountAuth {
    // The Web application client ID is the serverClientId expected by Credential Manager.
    // The Android OAuth client is configured in Google Cloud for package + signing certificate.
    private static final String WEB_CLIENT_ID =
            "1069137741889-1tab0en619hhjs7c56res4c95m0n7thl.apps.googleusercontent.com";

    private GoogleAccountAuth() {}

    public interface Callback {
        void onSuccess(SecureStore.GoogleAccount account);
        void onError(String message);
    }

    public static SecureStore.GoogleAccount current(Activity activity) {
        return SecureStore.loadGoogleAccount(activity);
    }

    public static void signIn(Activity activity, Callback callback) {
        CredentialManager manager = CredentialManager.create(activity);
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        String nonce = Base64.encodeToString(bytes,
                Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);

        GetSignInWithGoogleOption option = new GetSignInWithGoogleOption.Builder(WEB_CLIENT_ID)
                .setNonce(nonce)
                .build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build();
        Executor executor = ContextCompat.getMainExecutor(activity);

        manager.getCredentialAsync(activity, request, new CancellationSignal(), executor,
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override public void onResult(GetCredentialResponse response) {
                        Credential credential = response.getCredential();
                        if (!(credential instanceof CustomCredential)
                                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                                .equals(credential.getType())) {
                            callback.onError("Google returned an unsupported sign-in credential. Please try again.");
                            return;
                        }
                        try {
                            GoogleIdTokenCredential google =
                                    GoogleIdTokenCredential.createFrom(
                                            ((CustomCredential) credential).getData());
                            String email = google.getEmail();
                            String name = google.getDisplayName();
                            if (email == null || email.trim().isEmpty()) {
                                callback.onError("Google did not provide an account email.");
                                return;
                            }
                            if (!SecureStore.saveGoogleAccount(activity, email, name)) {
                                callback.onError("JARVIS could not securely save this Google account on the phone.");
                                return;
                            }
                            callback.onSuccess(SecureStore.loadGoogleAccount(activity));
                        } catch (GoogleIdTokenParsingException | RuntimeException e) {
                            callback.onError("Google sign-in returned an invalid credential. Please try again.");
                        }
                    }

                    @Override public void onError(GetCredentialException error) {
                        String message = error == null ? "" : error.getMessage();
                        callback.onError(message == null || message.trim().isEmpty()
                                ? "Google sign-in was cancelled or could not complete." : message);
                    }
                });
    }

    public static void signOut(Activity activity, Runnable onComplete, Callback callback) {
        CredentialManager manager = CredentialManager.create(activity);
        manager.clearCredentialStateAsync(new ClearCredentialStateRequest(),
                new CancellationSignal(), ContextCompat.getMainExecutor(activity),
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override public void onResult(Void result) {
                        SecureStore.clearGoogleAccount(activity);
                        onComplete.run();
                    }

                    @Override public void onError(ClearCredentialException error) {
                        // Clear the JARVIS local session even if a credential provider cannot clear
                        // its account-selection hint. This does not revoke Google account access.
                        SecureStore.clearGoogleAccount(activity);
                        onComplete.run();
                    }
                });
    }
}
