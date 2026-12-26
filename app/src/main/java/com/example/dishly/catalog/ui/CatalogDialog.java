package com.example.dishly.catalog.ui;

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.example.dishly.R;
import com.example.dishly.catalog.data.CatalogItem.Group;
import com.example.dishly.catalog.ui.CatalogViewModel.Action;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

final class CatalogDialog {
    private final CatalogActivity activity;
    private final CatalogViewModel model;
    private AlertDialog dialog;
    private View form;
    private int submitText;

    CatalogDialog(CatalogActivity activity, CatalogViewModel model) {
        this.activity = activity;
        this.model = model;
    }

    void render() {
        if (model.action == null) {
            dismiss();
            return;
        }
        if (dialog == null) create();
        dialog.setCancelable(!model.saving);
        for (int id : new int[]{R.id.name, R.id.group, R.id.close, R.id.cancel, R.id.save}) {
            form.findViewById(id).setEnabled(!model.saving);
        }
        ((Button) form.findViewById(R.id.save)).setText(model.saving ? R.string.catalog_saving : submitText);
        TextView error = form.findViewById(R.id.error);
        error.setVisibility(model.error == 0 ? View.GONE : View.VISIBLE);
        if (model.error != 0) error.setText(model.error);
    }

    private void create() {
        form = activity.getLayoutInflater().inflate(R.layout.dialog_catalog,
                activity.findViewById(android.R.id.content), false);
        TextView title = form.findViewById(R.id.title);
        TextView detail = form.findViewById(R.id.detail);
        TextView notice = form.findViewById(R.id.notice);
        Button save = form.findViewById(R.id.save);
        boolean pickGroup = model.action == Action.ADD && model.source == null
                && model.section == CatalogViewModel.Section.TYPES;
        Spinner groups = form.findViewById(R.id.group);
        groups.setVisibility(pickGroup ? View.VISIBLE : View.GONE);
        form.findViewById(R.id.group_label).setVisibility(groups.getVisibility());
        if (pickGroup) {
            CatalogActivity.setup(groups, new String[]{activity.getString(R.string.catalog_meal),
                    activity.getString(R.string.catalog_dish), activity.getString(R.string.catalog_diet)},
                    i -> model.group = Group.values()[i]);
            groups.setSelection(model.group.ordinal());
        }
        boolean input = model.action == Action.ADD || model.action == Action.EDIT;
        form.findViewById(R.id.input).setVisibility(input ? View.VISIBLE : View.GONE);
        notice.setVisibility(model.action == Action.EDIT ? View.VISIBLE : View.GONE);
        switch (model.action) {
            case ADD:
                title.setText(CatalogActivity.ADD[CatalogViewModel.sectionOf(model.group).ordinal()]);
                detail.setText(R.string.catalog_unique);
                submitText = R.string.catalog_save;
                if (model.source != null) {
                    String group = activity.getString(CatalogActivity.GROUPS[model.group.ordinal()]);
                    detail.setText(model.source.detail == null ? group : group + " · " + model.source.detail);
                    submitText = R.string.catalog_accept;
                }
                break;
            case EDIT:
                title.setText(activity.getString(R.string.catalog_edit, model.original.name));
                detail.setText(CatalogActivity.GROUPS[model.group.ordinal()]);
                notice.setText(R.string.catalog_linked);
                if (model.original.usageCount != null) {
                    notice.append("\n" + activity.getString(R.string.catalog_linked_count, model.original.usageCount));
                }
                submitText = R.string.catalog_changes;
                break;
            case DELETE:
                title.setCompoundDrawablesWithIntrinsicBounds(R.drawable.catalog_warningcircle, 0, 0, 0);
                title.setText(activity.getString(R.string.catalog_delete_title, model.original.name));
                detail.setText(R.string.catalog_delete_body);
                save.setBackgroundTintList(ColorStateList.valueOf(activity.getColor(R.color.catalog_delete)));
                submitText = R.string.catalog_delete;
                break;
            case RESTORE:
                title.setText(activity.getString(R.string.catalog_restore_title, model.original.name));
                detail.setText(R.string.catalog_restore_body);
                submitText = R.string.catalog_undelete;
                break;
        }
        EditText name = form.findViewById(R.id.name);
        name.setText(model.draft);
        name.setSelection(name.length());
        CatalogActivity.watch(name, value -> model.draft = value);
        name.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId != EditorInfo.IME_ACTION_DONE) return false;
            model.submit();
            return true;
        });
        save.setOnClickListener(v -> model.submit());
        form.findViewById(R.id.close).setOnClickListener(v -> dialog.cancel());
        form.findViewById(R.id.cancel).setOnClickListener(v -> dialog.cancel());
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(activity.getColor(R.color.white));
        surface.setCornerRadius(16 * activity.getResources().getDisplayMetrics().density);
        dialog = new MaterialAlertDialogBuilder(activity)
                .setBackground(surface)
                .setView(form)
                .setOnCancelListener(ignored -> {
                    model.action = null;
                    dismiss();
                }).show();

    }

    void dismiss() {
        if (dialog != null) dialog.dismiss();
        dialog = null;
        form = null;
    }
}
