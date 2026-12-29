package com.dishly.ui.requests;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.dishly.R;
import com.dishly.domain.model.CatalogItem;
import com.dishly.domain.model.CategoryRequest;
import com.dishly.ui.requests.RequestsViewModel.Action;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

public final class RequestDialog extends DialogFragment {
    private RequestsViewModel model;
    private boolean creating;
    private boolean editable;
    private List<CatalogItem> displayed;

    @NonNull @Override public Dialog onCreateDialog(Bundle state) {
        RequestsFragment parent = (RequestsFragment) requireParentFragment();
        model = new ViewModelProvider(parent).get(RequestsViewModel.class);
        CategoryRequest row = model.selected;
        creating = row == null && !model.review;
        editable = creating || (model.review && row != null && row.status == CategoryRequest.Status.PENDING);
        ContextThemeWrapper theme = new ContextThemeWrapper(requireContext(), R.style.Theme_Dishly_Catalog);
        View content = LayoutInflater.from(theme).inflate(R.layout.dialog_request, null);
        TextView title = content.findViewById(R.id.request_title);
        TextView summary = content.findViewById(R.id.request_summary);
        EditText name = content.findViewById(R.id.request_name);
        EditText detail = content.findViewById(R.id.request_detail);
        Spinner ingredients = content.findViewById(R.id.request_ingredient);
        ingredients.setVisibility(creating ? View.VISIBLE : View.GONE);
        content.findViewById(R.id.request_detail_box).setVisibility(creating ? View.VISIBLE : View.GONE);
        if (creating) {
            title.setText(R.string.request_add);
            summary.setText(R.string.request_element);
            List<String> labels = new ArrayList<>();
            labels.add(getString(R.string.request_element));
            for (String id : model.ingredients) labels.add(model.names.get(id));
            choices(ingredients, labels);
        } else if (row != null) {
            title.setText(row.name);
            String explanation = row.detail.isEmpty() ? getString(R.string.request_no_detail) : row.detail;
            String action = editable ? getString(R.string.request_info) : RequestsFragment.result(theme, row);
            summary.setText(android.text.TextUtils.join("\n\n",
                    new String[]{parent.summary(row), explanation, action}));
            name.setText(row.name);
        }
        TextView submit = content.findViewById(R.id.request_submit);
        submit.setText(creating ? R.string.request_send : R.string.request_accept);
        submit.setOnClickListener(v -> {
            int index = ingredients.getSelectedItemPosition() - 1;
            model.submit(index < 0 ? null : model.ingredients.get(index),
                    name.getText().toString(), detail.getText().toString());
        });
        content.findViewById(R.id.request_reject).setOnClickListener(v -> model.choose(Action.REJECT));
        content.findViewById(R.id.request_other).setOnClickListener(v -> model.choose(Action.OTHER));
        Spinner categories = content.findViewById(R.id.request_alternatives);
        content.findViewById(R.id.request_confirm).setOnClickListener(v ->
                model.confirm(categories.getSelectedItemPosition()));
        TextView cancel = content.findViewById(R.id.request_cancel);
        if (!editable) cancel.setText(R.string.action_close);
        cancel.setOnClickListener(v -> {
            if (model.action == Action.NORMAL) dismiss();
            else model.choose(Action.NORMAL);
        });
        model.changes.observe(this, ignored -> render(content));
        render(content);
        return new MaterialAlertDialogBuilder(theme).setView(content).create();
    }

    private void choices(Spinner spinner, List<String> labels) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(spinner.getContext(),
                android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    private void render(View content) {
        if (model.saved || (!creating && model.selected == null)) {
            if (model.saved && getDialog() != null)
                Toast.makeText(requireContext(), R.string.request_saved, Toast.LENGTH_SHORT).show();
            if (getDialog() != null) dismissAllowingStateLoss();
            return;
        }
        setCancelable(!model.busy);
        boolean normal = model.action == Action.NORMAL;
        int show = editable && normal ? View.VISIBLE : View.GONE;
        content.findViewById(R.id.request_name_box).setVisibility(show);
        content.findViewById(R.id.request_submit).setVisibility(show);
        content.findViewById(R.id.request_reject).setVisibility(creating ? View.GONE : show);
        content.findViewById(R.id.request_other).setVisibility(creating ? View.GONE : show);
        TextView error = content.findViewById(R.id.request_error);
        error.setVisibility(model.error == 0 ? View.GONE : View.VISIBLE);
        if (model.error != 0) error.setText(model.error);
        content.findViewById(R.id.request_busy).setVisibility(model.busy ? View.VISIBLE : View.GONE);
        for (int id : new int[]{R.id.request_name, R.id.request_detail, R.id.request_ingredient,
                R.id.request_submit, R.id.request_reject, R.id.request_other, R.id.request_cancel,
                R.id.request_confirm, R.id.request_alternatives})
            content.findViewById(id).setEnabled(!model.busy);
        Spinner categories = content.findViewById(R.id.request_alternatives);
        boolean other = model.action == Action.OTHER;
        categories.setVisibility(other && !model.busy ? View.VISIBLE : View.GONE);
        if (other && displayed != model.alternatives) {
            displayed = model.alternatives;
            List<String> names = new ArrayList<>();
            for (CatalogItem item : displayed) names.add(item.name);
            choices(categories, names);
        }
        TextView confirm = content.findViewById(R.id.request_confirm);
        confirm.setVisibility(normal || model.busy ? View.GONE : View.VISIBLE);
        if (!other) {
            confirm.setText(R.string.request_confirm);
        } else {
            categories.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    confirm.setText(getString(R.string.request_selected, parent.getItemAtPosition(position)));
                }
                @Override public void onNothingSelected(AdapterView<?> parent) {}
            });
            if (categories.getSelectedItem() != null)
                confirm.setText(getString(R.string.request_selected, categories.getSelectedItem()));
        }
    }
}
