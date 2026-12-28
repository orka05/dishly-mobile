package com.dishly.data.repository;

import com.dishly.domain.repository.AuthRepository;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.Subscription;
import com.dishly.domain.validation.AuthValidator;
import static com.dishly.data.remote.firebase.FirebaseResult.deliver;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import java.util.Collections;

public final class AuthRepositoryImpl implements AuthRepository {
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    @Override public String userId() { return auth.getUid(); }

    @Override public String email() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? null : user.getEmail();
    }

    @Override public boolean verified() {
        FirebaseUser user = auth.getCurrentUser();
        return user != null && user.isEmailVerified();
    }

    @Override public Subscription observeSession(Runnable onChange) {
        FirebaseAuth.IdTokenListener listener = ignored -> onChange.run();
        auth.addIdTokenListener(listener);
        return () -> auth.removeIdTokenListener(listener);
    }

    @Override public void checkAdmin(boolean refresh, Callback<Boolean> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.complete(false, null);
            return;
        }
        deliver(user.getIdToken(refresh), (token, failure) -> {
            if (auth.getCurrentUser() != user) return;
            boolean allowed = failure == null && Boolean.TRUE.equals(token.getClaims().get("admin"))
                    && Boolean.TRUE.equals(token.getClaims().get("email_verified"));
            callback.complete(allowed, failure);
        });
    }

    private DocumentReference loginEmail(String name) {
        return db.collection("loginEmails").document(AuthValidator.key(name));
    }

    @Override public void login(String identifier, String password, Callback<Void> callback) {
        if (identifier.contains("@")) {
            signIn(identifier, password, callback);
            return;
        }
        if (!AuthValidator.validName(identifier)) {
            callback.complete(null, Callback.Failure.CREDENTIALS);
            return;
        }
        deliver(loginEmail(identifier).get(Source.SERVER), (document, failure) -> {
            if (failure != null) {
                callback.complete(null, failure);
                return;
            }
            String email = document.getString("email");
            if (email == null || email.isEmpty()) callback.complete(null, Callback.Failure.CREDENTIALS);
            else signIn(email, password, callback);
        });
    }

    private void signIn(String email, String password, Callback<Void> callback) {
        deliver(auth.signInWithEmailAndPassword(email, password),
                (result, failure) -> callback.complete(null, failure));
    }

    @Override public void register(String name, String email, String password, Callback<Boolean> callback) {
        deliver(auth.createUserWithEmailAndPassword(email, password)
                .onSuccessTask(result -> reserve(result.getUser(), name)), callback);
    }

    private DocumentReference profile(FirebaseUser user) {
        return db.collection("profiles").document(user.getUid());
    }

    @Override public void username(Callback<String> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) callback.complete(null, Callback.Failure.INVALID_USER);
        else deliver(profile(user).get(), (document, failure) -> {
            String name = failure == null ? document.getString("username") : null;
            if (name != null && user.isEmailVerified() && user.getUid().equals(auth.getUid())) {
                syncLoginEmail(user, name);
            }
            callback.complete(name, failure);
        });
    }

    private void syncLoginEmail(FirebaseUser user, String name) {
        String email = user.getEmail();
        if (email == null || !AuthValidator.validName(name)) return;
        DocumentReference entry = loginEmail(name);
        entry.get(Source.SERVER).addOnSuccessListener(document -> {
            if (user.getUid().equals(auth.getUid()) && !email.equals(document.getString("email"))) {
                entry.set(Collections.singletonMap("email", email));
            }
        });
    }

    @Override public void reserve(String name, Callback<Boolean> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) callback.complete(null, Callback.Failure.INVALID_USER);
        else deliver(reserve(user, name), callback);
    }

    private Task<Boolean> reserve(FirebaseUser user, String name) {
        DocumentReference account = profile(user);
        DocumentReference key = db.collection("usernames").document(AuthValidator.key(name));
        return db.runTransaction(transaction -> {
            if (transaction.get(account).exists())
                return true;
            if (transaction.get(key).exists())
                return false;
            transaction.set(account, Collections.singletonMap("username", name));
            transaction.set(key, Collections.singletonMap("uid", user.getUid()));
            return true;
        });
    }

    @Override public void sendVerification(boolean serbian, Callback<Void> callback) {
        auth.setLanguageCode(serbian ? "sr" : "en");
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) callback.complete(null, Callback.Failure.INVALID_USER);
        else deliver(user.sendEmailVerification(), callback);
    }

    @Override public void refresh(Callback<Boolean> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) callback.complete(null, Callback.Failure.INVALID_USER);
        else deliver(user.reload().onSuccessTask(ignored -> user.getIdToken(true))
                .onSuccessTask(token -> Tasks.forResult(Boolean.TRUE.equals(token.getClaims().get("email_verified")))), callback);
    }

    @Override public void resetPassword(String email, boolean serbian, Callback<Void> callback) {
        auth.setLanguageCode(serbian ? "sr" : "en");
        deliver(auth.sendPasswordResetEmail(email), callback);
    }

    @Override public void verifyPassword(String password, Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getEmail() == null) callback.complete(null, Callback.Failure.INVALID_USER);
        else deliver(user.reauthenticate(EmailAuthProvider.getCredential(user.getEmail(), password)), callback);
    }

    @Override public void changePassword(String verifiedId, String password, Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || !user.getUid().equals(verifiedId)) callback.complete(null, Callback.Failure.EXPIRED);
        else deliver(user.updatePassword(password), callback);
    }

    @Override public void logout() {
        auth.signOut();
    }
}