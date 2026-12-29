package com.dishly.ui.home;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.dishly.R;
import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.service.HomeFeed;
import com.dishly.domain.service.RecipeSearch;
import com.dishly.domain.service.RecipeSearch.Category;
import com.dishly.domain.service.RecipeSearch.Filters;
import com.dishly.domain.service.RecipeSearch.Source;
import com.dishly.ui.NavigationViewModel;
import com.google.android.material.chip.Chip;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

public final class SearchFragment extends Fragment {
    private NavigationViewModel navigation;
    private HomeViewModel model;
    private RecipeSearch search;
    private SearchFiltersSheet sheet;
    private boolean restore;

    public SearchFragment() { super(R.layout.fragment_search); }

    @Override public void onViewCreated(@NonNull View root, Bundle state) {
        navigation = new ViewModelProvider(requireActivity()).get(NavigationViewModel.class);
        model = new ViewModelProvider(this).get(HomeViewModel.class);
        model.section = HomeFeed.Section.NEWEST;
        search = navigation.search;
        restore = true;
        root.findViewById(R.id.search_back).setOnClickListener(v -> navigation.back());
        root.findViewById(R.id.search_filters).setOnClickListener(v -> openFilters());
        EditText query = root.findViewById(R.id.search_query);
        query.setFocusable(true);
        query.setFocusableInTouchMode(true);
        query.setCursorVisible(true);
        query.setText(search.query);
        query.setSelection(query.length());
        watch(query, () -> {
            search.query = query.getText().toString();
            restart();
        });
        query.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            hideKeyboard();
            return true;
        });
        Spinner sort = root.findViewById(R.id.search_sort);
        sort.setSelection(search.sort.ordinal());
        select(sort, index -> {
            if (index == search.sort.ordinal()) return;
            search.sort = RecipeSearch.Sort.values()[index];
            restart();
        });
        tags();
        model.rows.observe(getViewLifecycleOwner(), rows -> render());
        root.post(() -> {
            if (getView() != root) return;
            if (navigation.showFilters) {
                navigation.showFilters = false;
                openFilters();
            } else if (navigation.focusSearch) {
                navigation.focusSearch = false;
                query.requestFocus();
                WindowCompat.getInsetsController(requireActivity().getWindow(), query)
                        .show(WindowInsetsCompat.Type.ime());
            }
        });
    }

    @Override public void onStart() {
        super.onStart();
        model.start();
    }

    @Override public void onStop() {
        if (!restore) navigation.searchScroll = requireView().findViewById(R.id.search_scroll).getScrollY();
        model.stop();
        super.onStop();
    }

    @Override public void onDestroyView() {
        if (sheet != null) sheet.dismiss();
        super.onDestroyView();
    }

    private void hideKeyboard() {
        WindowCompat.getInsetsController(requireActivity().getWindow(), requireView())
                .hide(WindowInsetsCompat.Type.ime());
    }

    private void openFilters() {
        if (sheet != null) return;
        hideKeyboard();
        sheet = new SearchFiltersSheet(requireContext(), model, search.filters,
                draft -> results(draft).size(), this::apply);
        sheet.setOnDismissListener(dialog -> sheet = null);
        sheet.show();
    }

    private List<HomeRecipe> results(Filters filters) {
        List<HomeRecipe> rows = model.rows.getValue();
        return rows == null ? Collections.emptyList() : search.results(rows, model.pantry, model::rating, filters);
    }

    private void apply(Filters filters) {
        search.filters = filters;
        tags();
        restart();
    }

    private void restart() {
        restore = false;
        requireView().findViewById(R.id.search_scroll).scrollTo(0, 0);
        render();
    }

    private void tags() {
        View root = requireView();
        LinearLayout tags = root.findViewById(R.id.search_tags);
        tags.removeAllViews();
        Filters f = search.filters;
        for (Category category : Category.values()) {
            for (String label : f.selected.get(category)) {
                tag(tags, category == Category.ALLERGEN ? getString(R.string.search_without, label) : label,
                        () -> f.selected.get(category).remove(label));
            }
        }
        String[] units = getResources().getStringArray(R.array.search_units);
        if (f.min != null) tag(tags, getString(R.string.search_from, f.min, units[f.minHours ? 1 : 0]),
                () -> f.min = null);
        if (f.max != null) tag(tags, getString(R.string.search_to, f.max, units[f.maxHours ? 1 : 0]),
                () -> f.max = null);
        if (f.source != Source.OFF) {
            String source = getString(f.source == Source.MANUAL ? R.string.search_manual : R.string.search_pantry);
            tag(tags, getString(R.string.search_ingredient_tag, source, f.maxMissing), () -> {
                f.source = Source.OFF;
                f.manual.clear();
                f.maxMissing = 0;
            });
        }
        int count = tags.getChildCount();
        TextView button = root.findViewById(R.id.search_filters);
        button.setText(count == 0 ? "" : " " + count);
        button.setContentDescription(getString(R.string.search_filters) + " " + count);
        root.findViewById(R.id.search_active).setVisibility(count == 0 ? View.GONE : View.VISIBLE);
        if (count > 0) {
            Chip clear = new Chip(requireContext());
            clear.setText(R.string.search_clear);
            clear.setOnClickListener(v -> apply(new Filters()));
            tags.addView(clear, 0);
        }
    }

    private void tag(LinearLayout tags, String label, Runnable remove) {
        Chip chip = new Chip(requireContext());
        chip.setText(label);
        chip.setCloseIconVisible(true);
        chip.setCloseIconContentDescription(getString(R.string.search_remove, label));
        View.OnClickListener listener = v -> {
            remove.run();
            apply(search.filters);
        };
        chip.setOnCloseIconClickListener(listener);
        chip.setOnClickListener(listener);
        tags.addView(chip);
    }

    private void render() {
        View root = requireView();
        if (sheet != null) sheet.updateCount();
        if (!model.loaded()) return;
        root.findViewById(R.id.search_progress).setVisibility(View.GONE);
        root.findViewById(R.id.search_error).setVisibility(model.hasErrors() ? View.VISIBLE : View.GONE);
        List<HomeRecipe> matches = results(search.filters);
        text(root, R.id.search_count, getString(R.string.search_count, matches.size()));
        LinearLayout list = root.findViewById(R.id.search_results);
        if (matches.isEmpty()) {
            list.removeAllViews();
            getLayoutInflater().inflate(R.layout.search_empty, list);
            list.findViewById(R.id.search_clear).setOnClickListener(v -> {
                ((EditText) root.findViewById(R.id.search_query)).setText("");
                apply(new Filters());
            });
        } else {
            if (list.findViewById(R.id.search_clear) != null) list.removeAllViews();
            while (list.getChildCount() > matches.size()) list.removeViewAt(list.getChildCount() - 1);
            for (int i = 0; i < matches.size(); i++) {
                if (i == list.getChildCount()) getLayoutInflater().inflate(R.layout.search_result, list);
                bind(list.getChildAt(i), matches.get(i));
            }
        }
        if (restore) list.post(() -> {
            if (getView() != root || !restore) return;
            root.findViewById(R.id.search_scroll).scrollTo(0, navigation.searchScroll);
            restore = false;
        });
    }

    private void bind(View card, HomeRecipe recipe) {
        ImageView photo = card.findViewById(R.id.home_photo);
        boolean visible = model.showCover(recipe);
        photo.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible) Glide.with(this).load(recipe.photo).centerCrop().into(photo);
        else Glide.with(this).clear(photo);
        text(card, R.id.home_name, recipe.name);
        text(card, R.id.search_author, getString(R.string.home_chef, recipe.author));
        text(card, R.id.search_meta, getString(R.string.search_meta, recipe.meal, recipe.dish, recipe.diet));
        text(card, R.id.search_allergens, getString(R.string.home_allergens, recipe.allergens.isEmpty()
                ? getString(R.string.home_allergens_unknown) : TextUtils.join(", ", recipe.allergens)));
        text(card, R.id.search_details, getString(R.string.search_details,
                getString(R.string.home_minutes, recipe.minutes), getString(R.string.home_servings, recipe.servings)));
        TextView status = card.findViewById(R.id.search_status);
        boolean checkIngredients = search.filters.source != Source.OFF;
        status.setVisibility(checkIngredients ? View.VISIBLE : View.GONE);
        if (checkIngredients) {
            List<String> missing = search.filters.missing(recipe, model.pantry);
            status.setText(missing.isEmpty() ? getString(R.string.search_ready)
                    : getString(R.string.search_missing, missing.size(), TextUtils.join(", ", missing)));
            status.setTextColor(requireContext().getColor(missing.isEmpty()
                    ? R.color.search_ready : R.color.profile_accent));
        }
        double rating = model.rating(recipe);
        text(card, R.id.home_score, rating == 0 ? getString(R.string.home_no_ratings)
                : String.format(Locale.getDefault(), "★ %.1f", rating));
        card.setOnClickListener(v -> {
            hideKeyboard();
            navigation.openRecipe(recipe.id);
        });
    }

    private static void text(View view, int id, String value) {
        ((TextView) view.findViewById(id)).setText(value);
    }

    static void watch(EditText field, Runnable change) {
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable text) { change.run(); }
        });
    }

    static void select(Spinner spinner, IntConsumer change) {
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onNothingSelected(AdapterView<?> parent) {}
            @Override public void onItemSelected(AdapterView<?> parent, View view, int index, long id) {
                change.accept(index);
            }
        });
    }
}
