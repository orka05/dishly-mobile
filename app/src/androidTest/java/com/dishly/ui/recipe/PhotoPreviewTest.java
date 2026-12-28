package com.dishly.ui.recipe;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.Rect;
import androidx.test.platform.app.InstrumentationRegistry;
import android.widget.ImageView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.dishly.MainActivity;
import com.dishly.R;
import com.dishly.domain.model.Report;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class PhotoPreviewTest {
    @Test public void commentPhotoIsVisibleAndCanBeReported() throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.GREEN);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out);
        byte[] photo = out.toByteArray();
        CountDownLatch visible = new CountDownLatch(1);
        Rect bounds = new Rect();
        AtomicBoolean reported = new AtomicBoolean();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                Report.Target target = new Report.Target(Report.Type.COMMENT_PHOTO, "a", "c", "Chef", photo);
                androidx.appcompat.app.AlertDialog dialog = PhotoPreview.show(activity, photo, target,
                        () -> reported.set(true));
                ImageView image = dialog.findViewById(R.id.photo_preview);
                image.getViewTreeObserver().addOnPreDrawListener(() -> {
                    if (image.getWidth() > 0 && image.getHeight() > 0
                            && image.getDrawable() instanceof BitmapDrawable
                            && image.getGlobalVisibleRect(bounds)) {
                        int[] location = new int[2];
                        image.getLocationOnScreen(location);
                        bounds.offsetTo(location[0], location[1]);
                        visible.countDown();
                    }
                    return true;
                });
            });
            assertTrue("Photo was not displayed", visible.await(8, TimeUnit.SECONDS));
            boolean green = false;
            for (int attempt = 0; attempt < 10 && !green; attempt++) {
                Bitmap screen = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
                int pixel = screen.getPixel(bounds.centerX(), bounds.centerY());
                green = Color.green(pixel) > 200 && Color.red(pixel) < 50 && Color.blue(pixel) < 50;
                screen.recycle();
            }
            assertTrue("Expected the green JPEG in the center of the preview", green);
            onView(withText(R.string.report_photo)).inRoot(isDialog()).perform(click());
            assertTrue(reported.get());
        }
    }
}
