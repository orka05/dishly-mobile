package com.dishly.data.remote.firebase;

import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.Callback.Failure;
import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.firestore.FirebaseFirestoreException;

public final class FirebaseResult {
    private FirebaseResult() {
    }

    public static <T> void deliver(Task<T> request, Callback<T> callback) {
        request.addOnCompleteListener(task -> {
            if (task.isSuccessful())
                callback.complete(task.getResult(), null);
            else
                callback.complete(null, failure(task.getException()));
        });
    }

    public static Failure failure(Exception error) {
        if (error instanceof FirebaseFirestoreException) {
            switch (((FirebaseFirestoreException) error).getCode()) {
                case PERMISSION_DENIED:
                    return Failure.DENIED;
                case UNAVAILABLE:
                    return Failure.NETWORK;
            }
        }
        if (error instanceof FirebaseNetworkException)
            return Failure.NETWORK;
        if (error instanceof FirebaseTooManyRequestsException)
            return Failure.LIMIT;
        if (error instanceof FirebaseAuthUserCollisionException)
            return Failure.EMAIL_TAKEN;
        if (error instanceof FirebaseAuthWeakPasswordException)
            return Failure.WEAK_PASSWORD;
        if (error instanceof FirebaseAuthInvalidUserException)
            return Failure.INVALID_USER;
        if (error instanceof FirebaseAuthInvalidCredentialsException)
            return Failure.CREDENTIALS;
        if (error instanceof FirebaseAuthRecentLoginRequiredException)
            return Failure.EXPIRED;
        return Failure.OTHER;
    }
}