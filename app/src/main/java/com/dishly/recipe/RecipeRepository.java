package com.dishly.recipe;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

final class RecipeRepository {
    private final DocumentReference recipe = FirebaseFirestore.getInstance()
            .document("recipes/lemon-chicken-orzo");
    final String uid = Objects.requireNonNull(FirebaseAuth.getInstance().getUid());
    final CollectionReference ratings = recipe.collection("ratings");
    final CollectionReference comments = recipe.collection("comments");

    Task<Void> rate(int stars) {
        return ratings.document(uid).set(Collections.singletonMap("stars", stars));
    }

    Task<Void> save(String editId, String parent, String author, String text, List<Blob> photos) {
        Map<String,Object> data = new HashMap<>();
        data.put("text", text);
        data.put("photos", new ArrayList<>(photos));
        if (editId != null) return comments.document(editId).update(data);
        data.put("uid", uid);
        data.put("author", author);
        data.put("parent", parent);
        data.put("created", FieldValue.serverTimestamp());
        return comments.document().set(data);
    }

    // Bound decode memory before compressing to fit three images in one document.
    static Blob compress(ContentResolver resolver, Uri uri) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream stream = resolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(stream, null, options);
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 1024)
            options.inSampleSize *= 2;
        Bitmap bitmap;
        try (InputStream stream = resolver.openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(stream, null, options);
        }
        if (bitmap == null) throw new IOException();
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            for (int quality = 85; quality >= 25; quality -= 15) {
                out.reset();
                if (bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out) && out.size() <= 200000)
                    return Blob.fromBytes(out.toByteArray());
            }
            throw new IOException();
        } finally {
            bitmap.recycle();
        }
    }
}
