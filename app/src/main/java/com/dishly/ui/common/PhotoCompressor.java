package com.dishly.ui.common;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

public final class PhotoCompressor {
    private PhotoCompressor() {
    }

    // Bound decode memory before compressing to fit three images in one document.
    public static byte[] compress(ContentResolver resolver, Uri uri) throws IOException {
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
        if (bitmap == null)
            throw new IOException();
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            for (int quality = 85; quality >= 25; quality -= 15) {
                out.reset();
                if (bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out) && out.size() <= 200000)
                    return out.toByteArray();
            }
            throw new IOException();
        } finally {
            bitmap.recycle();
        }
    }
}
