package com.orbit.assistant;

import android.app.Activity;
import android.os.CancellationSignal;

import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

import java.util.concurrent.Executor;

/** Obtains a short-lived Google ID token for a user-initiated Drive authorization/session exchange. */
public final class GoogleDriveIdentityAuth {
    private static final String WEB_CLIENT_ID =
            "1069137741889-46urtaod4ki1mo8fil5p33mkudvf3jjq.apps.googleusercontent.com";

    private GoogleDriveIdentityAuth() {}

    public interface Callback {
        void onToken(String idToken);
        void onError(String message);
    }

    public static void requestIdToken(Activity activity, Callback callback) {
        CredentialManager manager = CredentialManager.create(activity);
        GetSignInWithGoogleOption option = new GetSignInWithGoogleOption.Builder(WEB_CLIENT_ID).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build();
        Executor executor = ContextCompat.getMainExecutor(activity);
        manager.getCredentialAsync(activity, request, new CancellationSignal(), executor,
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override public void onResult(GetCredentialResponse response) {
                        Credential credential = response.getCredential();
                        if (!(credential instanceof CustomCredential) ||
                                !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
                            callback.onError("Google returned an unsupported sign-in credential.");
                            return;
                        }
                        try {
                            GoogleIdTokenCredential google = GoogleIdTokenCredential.createFrom(
                                    ((CustomCredential) credential).getData());
                            String token = google.getIdToken();
                            if (token == null || token.trim().isEmpty()) {
                                callback.onError("Google did not provide a valid identity token.");
                                return;
                            }
                            callback.onToken(token);
                        } catch (RuntimeException e) {
                            callback.onError("Google sign-in returned an invalid identity token.");
                        }
                    }

                    @Override public void onError(GetCredentialException error) {
                        String message = error == null ? null : error.getMessage();
                        callback.onError(message == null || message.trim().isEmpty()
                                ? "Google sign-in was cancelled or could not complete." : message);
                    }
                });
    }
}
