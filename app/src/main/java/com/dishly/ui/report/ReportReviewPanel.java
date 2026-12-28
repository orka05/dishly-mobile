package com.dishly.ui.report;

import android.content.Context;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import com.bumptech.glide.Glide;
import com.dishly.R;
import com.dishly.domain.model.Report;
import com.dishly.domain.model.ReportReview;
import com.dishly.ui.recipe.RecipePage;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.text.DateFormat;
import java.util.Date;

final class ReportReviewPanel {
    private final View panel;
    private final Context context;
    private final ManageReportsViewModel model;
    private final ImageView image;
    private AlertDialog dialog;
    private ReportReview displayed;

    ReportReviewPanel(View panel, ManageReportsViewModel model) {
        this.panel = panel;
        this.context = panel.getContext();
        this.model = model;
        image = panel.findViewById(R.id.review_image);
    }

    void dismiss() {
        if (dialog != null) dialog.dismiss();
        dialog = null;
    }

    private void show(int id, boolean visible) {
        panel.findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void text(int id, String value) {
        TextView field = panel.findViewById(id);
        field.setText(value);
        show(id, value != null && !value.isEmpty());
    }

    private String date(Date date) {
        return date == null ? "" : DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(date);
    }

    void render() {
        ReportReview item = model.selected;
        if (displayed != item) {
            dismiss();
            displayed = item;
            panel.scrollTo(0, 0);
            Glide.with(image).clear(image);
        }
        panel.setVisibility(item == null ? View.GONE : View.VISIBLE);
        if (item == null) return;
        Report report = item.report;
        text(R.id.review_status, context.getString(R.string.report_meta,
                context.getString(ReportLabels.status(report.status)), date(report.created)));
        text(R.id.review_reporter, context.getString(R.string.mod_reporter, item.reporter));
        text(R.id.review_content, report.preview);
        text(R.id.review_reason, context.getString(ReportLabels.reason(report.reason)));
        text(R.id.review_description, item.description);
        text(R.id.review_date, item.resolved == null ? null :
                context.getString(R.string.mod_resolved, date(item.resolved)));
        show(R.id.review_rejected, report.status == Report.Status.REJECTED);
        text(R.id.review_decision, item.removed ? context.getString(R.string.mod_removed) : report.rejection);
        ReportReview.Content content = model.content;
        boolean available = content != null && content.available && !item.removed;
        boolean loading = !item.removed && content == null && !model.previewFailed;
        boolean pending = report.status == Report.Status.NEW;
        show(R.id.review_progress, loading || model.saving);
        String extra = null;
        if (!item.removed && !loading) {
            if (model.previewFailed) extra = context.getString(R.string.mod_preview_error);
            else if (!available) extra = context.getString(R.string.mod_unavailable);
            else if (report.type == Report.Type.COMMENT || report.type == Report.Type.COMMENT_PHOTO)
                extra = content.text;
        }
        text(R.id.review_context, extra);
        panel.findViewById(R.id.review_context).setOnClickListener(model.previewFailed
                ? v -> model.select(item) : null);
        boolean cover = report.type == Report.Type.RECIPE_PHOTO;
        show(R.id.review_image, available && (cover || content.photo != null));
        if (available && (cover || content.photo != null)) {
            image.setContentDescription(report.preview);
            Object source = cover ? RecipePage.coverPhoto(RecipePage.find(context, item.recipeId)) : content.photo;
            Glide.with(image).load(source).override(1200, 1200).fitCenter().into(image);
        }
        show(R.id.review_open, available && report.type == Report.Type.RECIPE);
        panel.findViewById(R.id.review_open).setOnClickListener(v ->
                dialog = new MaterialAlertDialogBuilder(context).setView(RecipePage.preview(context, item.recipeId))
                        .setPositiveButton(R.string.report_close, null).show());
        show(R.id.review_accept, pending);
        show(R.id.review_reject, pending);
        View accept = panel.findViewById(R.id.review_accept);
        View reject = panel.findViewById(R.id.review_reject);
        accept.setEnabled(!model.saving && !loading && !model.previewFailed);
        reject.setEnabled(!model.saving);
        accept.setOnClickListener(v -> confirm(item, available));
        reject.setOnClickListener(v -> reject(item));
    }

    private void confirm(ReportReview item, boolean available) {
        int removal = R.string.mod_remove;
        if (item.report.type == Report.Type.COMMENT) removal = R.string.mod_remove_comment;
        if (item.report.type == Report.Type.RECIPE) removal = R.string.mod_remove_recipe;
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.mod_accept)
                .setNegativeButton(android.R.string.cancel, null);
        if (available) {
            builder.setMultiChoiceItems(new String[]{context.getString(removal)}, new boolean[]{false},
                    (d, which, checked) -> ((AlertDialog) d).getButton(AlertDialog.BUTTON_POSITIVE)
                            .setText(checked ? R.string.mod_accept_remove : R.string.mod_keep));
        } else builder.setMessage(R.string.mod_changed);
        dialog = builder.setPositiveButton(R.string.mod_keep, (d, which) ->
                model.decide(item, null, available && ((AlertDialog) d).getListView().isItemChecked(0))).show();
    }

    private void reject(ReportReview item) {
        EditText input = new EditText(context);
        input.setHint(R.string.mod_reject_hint);
        input.setMinLines(2);
        input.setMaxLines(6);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(500)});
        int space = Math.round(context.getResources().getDisplayMetrics().density * 24);
        FrameLayout field = new FrameLayout(context);
        field.setPadding(space, 0, space, 0);
        field.addView(input);
        dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.mod_reject)
                .setMessage(R.string.mod_reject_info)
                .setView(field)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.mod_reject_send, null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String reason = input.getText().toString().trim();
            if (!ReportReview.validRejection(reason)) {
                input.setError(context.getString(R.string.mod_reject_hint));
                return;
            }
            dismiss();
            model.decide(item, reason, false);
        });
    }
}
