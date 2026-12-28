package com.dishly.ui.recipe;

import androidx.fragment.app.FragmentActivity;
import android.util.DisplayMetrics;
import android.widget.ImageView;
import androidx.appcompat.app.AlertDialog;
import com.bumptech.glide.Glide;
import com.dishly.R;
import com.dishly.domain.model.Report;

final class PhotoPreview {
    private PhotoPreview() {}

    static AlertDialog show(FragmentActivity activity, byte[] photo, Report.Target target, Runnable report) {
        ImageView image = new ImageView(activity);
        image.setId(R.id.photo_preview);
        image.setAdjustViewBounds(true);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        DisplayMetrics screen = activity.getResources().getDisplayMetrics();
        int height = Math.round(screen.heightPixels * 0.65f);
        image.setMaxHeight(height);

        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setView(image).setPositiveButton(R.string.report_close, null);
        if (target != null) {
            builder.setNegativeButton(target.type == Report.Type.PROFILE_PHOTO
                    ? R.string.report_avatar : R.string.report_photo, (d, which) -> report.run());
        }
        AlertDialog dialog = builder.create();
        com.bumptech.glide.RequestManager loader = Glide.with(activity);
        dialog.setOnDismissListener(d -> loader.clear(image));
        dialog.show();
        // The dialog measures its content before the image has intrinsic dimensions.
        loader.load(photo).override(screen.widthPixels, height).fitCenter()
                .error(android.R.drawable.ic_dialog_alert).into(image);
        return dialog;
    }
}
