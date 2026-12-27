package com.dishly.auth.data;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Collections;

public final class AuthRepository {
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public FirebaseUser current() {
        return auth.getCurrentUser();
    }

    public Task<Void> login(String email, String password) {
        return auth.signInWithEmailAndPassword(email, password).onSuccessTask(result -> Tasks.forResult(null));
    }

    public Task<Boolean> register(String name, String email, String password) {
        return auth.createUserWithEmailAndPassword(email, password)
                .onSuccessTask(result -> reserve(result.getUser(), name));
    }

    private DocumentReference profile(FirebaseUser user) {
        return db.collection("profiles").document(user.getUid());
    }

    public Task<String> username(FirebaseUser user) {
        return profile(user).get().onSuccessTask(doc -> Tasks.forResult(doc.getString("username")));
    }

    public Task<Boolean> reserve(FirebaseUser user, String name) {
        DocumentReference account = profile(user);
        DocumentReference key = db.collection("usernames").document(AccountInput.key(name));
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

    public Task<Void> sendVerification(boolean serbian) {
        auth.setLanguageCode(serbian ? "sr" : "en");
        return current().sendEmailVerification();
    }

    public Task<Boolean> refresh(FirebaseUser user) {
        return user.reload().onSuccessTask(ignored -> user.getIdToken(true))
                .onSuccessTask(token -> Tasks.forResult(Boolean.TRUE.equals(token.getClaims().get("email_verified"))));
    }

    public Task<Void> resetPassword(String email, boolean serbian) {
        auth.setLanguageCode(serbian ? "sr" : "en");
        return auth.sendPasswordResetEmail(email);
    }

    public Task<Void> verifyPassword(FirebaseUser user, String password) {
        return user.reauthenticate(EmailAuthProvider.getCredential(user.getEmail(), password));
    }

    public Task<Void> changePassword(FirebaseUser user, String password) {
        return user.updatePassword(password);
    }

    public void logout() {
        auth.signOut();
    }
}