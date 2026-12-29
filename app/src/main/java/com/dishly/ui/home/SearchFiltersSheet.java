package com.dishly.ui.home;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.view.View;
import android.text.TextUtils;
import androidx.appcompat.app.AlertDialog;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import com.dishly.AppDependencies;
import com.dishly.R;
import com.dishly.domain.model.CatalogItem;
import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.repository.Subscription;
import com.dishly.domain.service.RecipeSearch;
import com.dishly.domain.service.RecipeSearch.Category;
import com.dishly.domain.service.RecipeSearch.Filters;
import com.dishly.domain.service.RecipeSearch.Source;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

final class SearchFiltersSheet extends BottomSheetDialog {
    private final View content;
    private final HomeViewModel model;
    private final ToIntFunction<Filters> count;
    private final TextView apply;
    private final ChipGroup sourceGroup;
    private AlertDialog picker;
    private int largestRecipe;
    private final EditText min, max;
    private final Spinner minUnit, maxUnit;
    private Filters draft;
    private List<CatalogItem> catalog = Collections.emptyList();
    private Subscription subscription;
    private final Map<String, String> translations = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    // Bundled recipes use resource labels, while catalog entries are free text.
    private void indexLabels(Context context, Locale locale) {
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(locale);
        Resources other = context.createConfigurationContext(config).getResources();
        int[] labels = { R.string.home_lunch, R.string.home_dinner, R.string.home_breakfast,
                R.string.home_soup, R.string.home_vegetable, R.string.home_pasta,
                R.string.home_sandwich, R.string.home_fish, R.string.home_non_fasting,
                R.string.home_vegetarian, R.string.home_pescatarian, R.string.home_vegan,
                R.string.home_milk, R.string.home_gluten, R.string.search_shellfish,
                R.string.home_dessert, R.string.home_salad, R.string.home_pizza, R.string.home_snack,
                R.string.home_eggs, R.string.home_sesame, R.string.home_soy, R.string.home_nuts };
        for (int id : labels) translations.put(other.getString(id), context.getString(id));
    }

    SearchFiltersSheet(Context context, HomeViewModel model, Filters filters,
                       ToIntFunction<Filters> count, Consumer<Filters> commit) {
        super(context);
        indexLabels(context, Locale.ENGLISH);
        indexLabels(context, Locale.forLanguageTag("sr"));
        this.model = model;
        this.count = count;
        content = getLayoutInflater().inflate(R.layout.search_sheet, null);
        setContentView(content);
        apply = content.findViewById(R.id.search_apply);
        sourceGroup = content.findViewById(R.id.search_source);
        for (HomeRecipe recipe : model.recipes())
            largestRecipe = Math.max(largestRecipe, recipe.ingredients.size());
        min = content.findViewById(R.id.search_min);
        max = content.findViewById(R.id.search_max);
        minUnit = content.findViewById(R.id.search_min_unit);
        maxUnit = content.findViewById(R.id.search_max_unit);
        content.findViewById(R.id.search_choose).setOnClickListener(v -> chooseIngredients());
        content.findViewById(R.id.search_less).setOnClickListener(v -> changeLimit(-1));
        content.findViewById(R.id.search_more).setOnClickListener(v -> changeLimit(1));
        content.findViewById(R.id.search_close).setOnClickListener(v -> dismiss());
        content.findViewById(R.id.search_reset).setOnClickListener(v -> populate(new Filters()));
        apply.setOnClickListener(v -> {
            commit.accept(draft);
            dismiss();
        });
        populate(new Filters(filters));
        sourceGroup.setOnCheckedStateChangeListener((group, checked) -> {
            int id = group.getCheckedChipId();
            draft.source = id == R.id.search_manual ? Source.MANUAL
                    : id == R.id.search_pantry ? Source.PANTRY : Source.OFF;
            showIngredients();
            updateCount();
        });
        SearchFragment.watch(min, this::updateCount);
        SearchFragment.watch(max, this::updateCount);
        SearchFragment.select(minUnit, index -> updateCount());
        SearchFragment.select(maxUnit, index -> updateCount());
    }

    @Override protected void onStart() {
        super.onStart();
        View panel = findViewById(com.google.android.material.R.id.design_bottom_sheet);
        panel.getLayoutParams().height = (int) (getContext().getResources().getDisplayMetrics().heightPixels * .9);
        getBehavior().setSkipCollapsed(true);
        getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        subscription = AppDependencies.catalog().observeActive((items, error) -> {
            content.findViewById(R.id.search_catalog_error).setVisibility(error == null ? View.GONE : View.VISIBLE);
            if (items != null) {
                catalog = items;
                options();
            }
        });
    }

    @Override protected void onStop() {
        if (picker != null) picker.dismiss();
        if (subscription != null) subscription.remove();
        super.onStop();
    }

    private void populate(Filters filters) {
        draft = filters;
        // Snapshot the fields before the individual controls trigger their listeners.
        String lo = filters.min == null ? "" : filters.min.toString();
        String hi = filters.max == null ? "" : filters.max.toString();
        boolean loHours = filters.minHours, hiHours = filters.maxHours;
        sourceGroup.check(filters.source == Source.MANUAL ? R.id.search_manual
                : filters.source == Source.PANTRY ? R.id.search_pantry : R.id.search_any);
        showIngredients();
        min.setText(lo);
        max.setText(hi);
        minUnit.setSelection(loHours ? 1 : 0);
        maxUnit.setSelection(hiHours ? 1 : 0);
        options();
        updateCount();
    }

    private void chooseIngredients() {
        boolean pantry = draft.source == Source.PANTRY;
        Set<String> selection = new LinkedHashSet<>(pantry ? model.pantry : draft.manual);
        picker = IngredientPicker.create(getContext(), model.ingredients, selection, pantry, () -> {
            if (pantry) {
                model.setIngredients(selection);
                model.select(model.section);
            } else {
                draft.manual.clear();
                draft.manual.addAll(selection);
            }
            showIngredients();
            updateCount();
        });
        picker.show();
    }

    private void changeLimit(int delta) {
        draft.maxMissing = Math.max(0, Math.min(largestRecipe, draft.maxMissing + delta));
        showIngredients();
        updateCount();
    }

    private void showIngredients() {
        boolean enabled = draft.source != Source.OFF;
        content.findViewById(R.id.search_inventory).setVisibility(enabled ? View.VISIBLE : View.GONE);
        if (!enabled) return;
        boolean pantry = draft.source == Source.PANTRY;
        List<String> names = new ArrayList<>();
        for (String id : pantry ? model.pantry : draft.manual) {
            String name = model.ingredients.get(id);
            if (name != null) names.add(name);
        }
        Collections.sort(names);
        TextView selected = content.findViewById(R.id.search_selected);
        selected.setText(names.isEmpty() ? getContext().getString(R.string.search_none)
                : TextUtils.join(", ", names));
        ((TextView) content.findViewById(R.id.search_choose))
                .setText(pantry ? R.string.search_edit : R.string.search_choose);
        ((TextView) content.findViewById(R.id.search_limit)).setText(String.valueOf(draft.maxMissing));
        content.findViewById(R.id.search_less).setEnabled(draft.maxMissing > 0);
        content.findViewById(R.id.search_more).setEnabled(draft.maxMissing < largestRecipe);
    }

    private void options() {
        group(R.id.search_meal, Category.MEAL, CatalogItem.Group.MEAL);
        group(R.id.search_dish, Category.DISH, CatalogItem.Group.DISH);
        group(R.id.search_diet, Category.DIET, CatalogItem.Group.DIET);
        group(R.id.search_method, Category.METHOD, null);
        group(R.id.search_allergen, Category.ALLERGEN, CatalogItem.Group.ALLERGEN);
    }

    private void group(int id, Category category, CatalogItem.Group source) {
        ChipGroup group = content.findViewById(id);
        group.removeAllViews();
        Set<String> choices = draft.selected.get(category);
        Set<String> labels = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (HomeRecipe recipe : model.recipes()) labels.addAll(RecipeSearch.values(recipe, category));
        for (CatalogItem item : catalog) {
            if (item.group == source) labels.add(translations.getOrDefault(item.name, item.name));
        }
        labels.addAll(choices);
        for (String label : labels) {
            Chip chip = new Chip(getContext());
            chip.setText(label);
            chip.setCheckable(true);
            chip.setChipBackgroundColor(new ColorStateList(
                    new int[][] { {android.R.attr.state_checked}, {} },
                    new int[] { getContext().getColor(R.color.dishly_primary),
                            getContext().getColor(R.color.profile_surface) }));
            chip.setTextColor(getContext().getColor(R.color.home_ink));
            chip.setChecked(choices.contains(label));
            chip.setOnCheckedChangeListener((button, checked) -> {
                if (checked) choices.add(label);
                else choices.remove(label);
                updateCount();
            });
            group.addView(chip);
        }
    }

    void updateCount() {
        draft.min = min.length() == 0 ? null : Integer.valueOf(min.getText().toString());
        draft.max = max.length() == 0 ? null : Integer.valueOf(max.getText().toString());
        draft.minHours = minUnit.getSelectedItemPosition() == 1;
        draft.maxHours = maxUnit.getSelectedItemPosition() == 1;
        content.findViewById(R.id.search_range).setVisibility(draft.valid() ? View.GONE : View.VISIBLE);
        boolean enabled = draft.valid() && model.loaded();
        apply.setEnabled(enabled);
        apply.setAlpha(enabled ? 1f : .45f);
        apply.setText(getContext().getString(R.string.search_apply, count.applyAsInt(draft)));
    }
}
