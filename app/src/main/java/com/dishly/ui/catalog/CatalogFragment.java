package com.dishly.ui.catalog;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.annotation.NonNull;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.dishly.R;
import com.dishly.ui.common.AdminAccess;
import com.dishly.ui.NavigationViewModel;
import com.dishly.domain.model.CatalogItem;
import com.dishly.domain.model.CatalogItem.Group;
import com.dishly.domain.model.Suggestion;
import com.dishly.ui.catalog.CatalogViewModel.Action;
import com.dishly.ui.catalog.CatalogViewModel.Section;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public final class CatalogFragment extends Fragment {
    private static final int[] CARDS = { R.id.types, R.id.categories, R.id.allergens };
    private static final int[] COUNTS = { R.id.types_count, R.id.categories_count, R.id.allergens_count };
    private static final int[] TITLES = { R.string.catalog_types, R.string.catalog_categories,
            R.string.catalog_allergens };
    static final int[] ADD = { R.string.catalog_add_type, R.string.catalog_add_category,
            R.string.catalog_add_allergen };
    static final int[] GROUPS = { R.string.catalog_meal, R.string.catalog_dish, R.string.catalog_diet,
            R.string.catalog_ingredient, R.string.catalog_allergen };
    private static final int[] LIMITS = { 8, 16, 32 };

    private CatalogViewModel model;
    private CatalogDialog editor;
    private AlertDialog choices;
    private Spinner filter;
    private EditText search;
    private CheckBox deleted;
    private boolean allowed;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup parent, Bundle state) {
        ContextThemeWrapper theme = new ContextThemeWrapper(requireContext(), R.style.Theme_Dishly_Catalog);
        return inflater.cloneInContext(theme).inflate(R.layout.fragment_catalog, parent, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle state) {
        NavigationViewModel navigation = new ViewModelProvider(requireActivity()).get(NavigationViewModel.class);
        model = new ViewModelProvider(this).get(CatalogViewModel.class);
        editor = new CatalogDialog(view.getContext(), model);
        findViewById(R.id.back).setOnClickListener(v -> navigation.back());
        findViewById(R.id.retry).setOnClickListener(v -> model.access.check(true));
        findViewById(R.id.review_requests).setOnClickListener(v -> navigation.openRequests(true));
        bindControls();
        model.access.observe(getViewLifecycleOwner(), access -> {
            allowed = access == AdminAccess.State.ALLOWED;
            if (allowed) {
                model.start();
                render();
            } else {
                model.stop();
                dismissDialogs();
                show(R.id.content, false);
                show(R.id.loading, access == AdminAccess.State.CHECKING);
                show(R.id.retry, access == AdminAccess.State.ERROR);
                show(R.id.failure, access == AdminAccess.State.ERROR);
                label(R.id.failure, R.string.catalog_failure);
                if (access == AdminAccess.State.DENIED) {
                    Toast.makeText(requireContext(), R.string.catalog_denied, Toast.LENGTH_SHORT).show();
                    navigation.back();
                }
            }
        });
        model.changes.observe(getViewLifecycleOwner(), ignored -> render());
    }

    private <T extends View> T findViewById(int id) {
        return requireView().findViewById(id);
    }

    private void bindControls() {
        for (Section tab : Section.values()) {
            findViewById(CARDS[tab.ordinal()]).setOnClickListener(v -> {
                model.select(tab);
                resetControls();
                render();
            });
        }
        search = findViewById(R.id.search);
        deleted = findViewById(R.id.deleted);
        filter = findViewById(R.id.filter);
        setup(filter, new String[] { getString(R.string.catalog_all), getString(GROUPS[0]),
                getString(GROUPS[1]), getString(GROUPS[2]) }, index -> {
                    Group next = index == 0 ? null : Group.values()[index - 1];
                    if (model.section != Section.TYPES || next == model.filter)
                        return;
                    model.filter = next;
                    model.page = 0;
                    renderRows();
                });
        Spinner limit = findViewById(R.id.limit);
        setup(limit, new String[] { "8", "16", "32" }, index -> {
            if (model.limit == LIMITS[index])
                return;
            model.limit = LIMITS[index];
            model.page = 0;
            renderRows();
        });
        for (int i = 0; i < LIMITS.length; i++) {
            if (LIMITS[i] == model.limit)
                limit.setSelection(i);
        }
        resetControls();
        watch(search, query -> {
            if (model.search.equals(query))
                return;
            model.search = query;
            model.page = 0;
            renderRows();
        });
        deleted.setOnCheckedChangeListener((v, checked) -> {
            model.deleted = checked;
            model.page = 0;
            renderRows();
        });
        findViewById(R.id.sort).setOnClickListener(v -> {
            model.descending = !model.descending;
            model.page = 0;
            renderRows();
        });
        findViewById(R.id.next).setOnClickListener(v -> {
            model.page++;
            renderRows();
        });
        findViewById(R.id.previous).setOnClickListener(v -> {
            model.page = Math.max(0, model.page - 1);
            renderRows();
        });
        findViewById(R.id.add).setOnClickListener(v -> model.open(Action.ADD, null, null));
        findViewById(R.id.suggestions).setOnClickListener(v -> chooseSuggestion());
    }

    private void resetControls() {
        search.setText(model.search);
        deleted.setChecked(model.deleted);
        filter.setSelection(model.filter == null ? 0 : model.filter.ordinal() + 1);
    }

    private void render() {
        if (!allowed)
            return;
        show(R.id.loading, model.loading);
        show(R.id.failure, model.failure != 0);
        show(R.id.retry, model.failure != 0);
        if (model.failure != 0)
            label(R.id.failure, model.failure);
        show(R.id.content, !model.loading && model.failure == 0);
        if (model.loading || model.failure != 0) {
            dismissDialogs();
            return;
        }
        if (model.saved) {
            model.saved = false;
            resetControls();
            Toast.makeText(requireContext(), R.string.catalog_saved, Toast.LENGTH_SHORT).show();
        }
        for (Section tab : Section.values()) {
            int index = tab.ordinal();
            MaterialCardView card = findViewById(CARDS[index]);
            boolean selected = model.section == tab;
            card.setSelected(selected);
            card.setStrokeColor(requireContext().getColor(selected ? R.color.catalog_action : R.color.catalog_line));
            card.setStrokeWidth(Math.round(getResources().getDisplayMetrics().density * (selected ? 2 : 1)));
            label(COUNTS[index], String.valueOf(model.count(tab)));
        }
        label(R.id.section, TITLES[model.section.ordinal()]);
        label(R.id.add, ADD[model.section.ordinal()]);
        show(R.id.filter, model.section == Section.TYPES);
        show(R.id.suggestions, !model.suggestions.isEmpty());
        label(R.id.suggestions, getString(R.string.catalog_pending, model.suggestions.size()));
        renderRows();
        editor.render();
        if (model.choosing && choices == null)
            chooseSuggestion();
    }

    private void renderRows() {
        if (!allowed)
            return;
        label(R.id.sort, model.descending ? R.string.catalog_reverse : R.string.catalog_sort);
        LinearLayout rows = findViewById(R.id.rows);
        rows.removeAllViews();
        List<CatalogItem> data = model.filtered();
        int start = model.page * model.limit;
        int end = Math.min(start + model.limit, data.size());
        show(R.id.empty, data.isEmpty());
        show(R.id.pager, !data.isEmpty());
        findViewById(R.id.previous).setEnabled(start > 0);
        findViewById(R.id.next).setEnabled(end < data.size());
        label(R.id.page, getString(R.string.catalog_page, start + 1, end, data.size()));
        DateFormat date = android.text.format.DateFormat.getDateFormat(requireContext());
        for (int i = start; i < end; i++) {
            CatalogItem item = data.get(i);
            View row = LayoutInflater.from(rows.getContext()).inflate(R.layout.catalog_row, rows, false);
            ((TextView) row.findViewById(R.id.item_name)).setText(item.name);
            List<String> info = new ArrayList<>();
            if (model.section == Section.TYPES)
                info.add(getString(GROUPS[item.group.ordinal()]));
            if (item.examples != null)
                info.add(item.examples);
            if (item.usageCount != null)
                info.add(getString(R.string.catalog_linked_count, item.usageCount));
            TextView detail = row.findViewById(R.id.item_detail);
            detail.setVisibility(info.isEmpty() ? View.INVISIBLE : View.VISIBLE);
            detail.setText(android.text.TextUtils.join(" · ", info));
            TextView updated = row.findViewById(R.id.item_updated);
            if (item.updatedAt != null) {
                updated.setText(getString(R.string.catalog_updated, date.format(item.updatedAt)));
            }
            action(row, R.id.edit, R.string.catalog_edit, Action.EDIT, item);
            action(row, R.id.remove, R.string.catalog_remove, Action.DELETE, item);
            action(row, R.id.restore, R.string.catalog_restore, Action.RESTORE, item);
            rows.addView(row);
        }
    }

    private void action(View row, int id, int description, Action action, CatalogItem item) {
        View button = row.findViewById(id);
        button.setVisibility((action == Action.RESTORE) == item.active ? View.GONE : View.VISIBLE);
        button.setContentDescription(getString(description, item.name));
        button.setOnClickListener(v -> model.open(action, item, null));
    }

    private void chooseSuggestion() {
        List<Suggestion> options = new ArrayList<>(model.suggestions);
        if (options.isEmpty())
            return;
        model.choosing = true;
        String[] names = new String[options.size()];
        for (int i = 0; i < options.size(); i++) {
            Suggestion option = options.get(i);
            names[i] = option.name + " · " + getString(GROUPS[option.group.ordinal()]);
        }
        choices = new MaterialAlertDialogBuilder(requireView().getContext())
                .setTitle(R.string.catalog_suggestions)
                .setItems(names, (dialog, which) -> {
                    model.choosing = false;
                    model.open(Action.ADD, null, options.get(which));
                })
                .setNegativeButton(R.string.catalog_cancel, (dialog, which) -> model.choosing = false)
                .setOnCancelListener(dialog -> model.choosing = false)
                .setOnDismissListener(dialog -> choices = null).show();
    }

    static void setup(Spinner spinner, String[] entries, IntConsumer select) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(spinner.getContext(),
                android.R.layout.simple_spinner_item, entries);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int i, long id) {
                select.accept(i);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    static void watch(EditText field, Consumer<String> change) {
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable text) {
                change.accept(text.toString());
            }
        });
    }

    private void show(int id, boolean visible) {
        findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void label(int id, int text) {
        ((TextView) findViewById(id)).setText(text);
    }

    private void label(int id, String text) {
        ((TextView) findViewById(id)).setText(text);
    }

    private void dismissDialogs() {
        editor.dismiss();
        if (choices != null)
            choices.dismiss();
    }

    @Override
    public void onStop() {
        allowed = false;
        show(R.id.content, false);
        model.stop();
        dismissDialogs();
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        editor = null;
        choices = null;
        filter = null;
        search = null;
        deleted = null;
        super.onDestroyView();
    }
}
