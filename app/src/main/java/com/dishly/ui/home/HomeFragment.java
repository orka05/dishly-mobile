package com.dishly.ui.home;

import android.os.Bundle;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.dishly.R;
import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.service.HomeFeed.Section;
import com.dishly.ui.NavigationViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class HomeFragment extends Fragment {
    private static final Section[] TABS = {Section.POPULAR, Section.NEWEST, Section.AVAILABLE};
    private static final int[] ICONS = {R.drawable.home_home, R.drawable.home_plan,
            R.drawable.home_groceries, R.drawable.home_favorites, R.drawable.home_account};
    private static final int[] LABELS = {R.string.home_tab, R.string.home_plan,
            R.string.home_groceries, R.string.profile_favorites, R.string.home_account};

    private HomeViewModel model;
    private NavigationViewModel navigation;
    private int gridWidth;
    private boolean selecting;

    public HomeFragment() { super(R.layout.fragment_home); }

    @Override public void onViewCreated(@NonNull View root, Bundle state) {
        navigation = new ViewModelProvider(requireActivity()).get(NavigationViewModel.class);
        model = new ViewModelProvider(this).get(HomeViewModel.class);
        model.section = navigation.homeSection;
        gridWidth = 0;
        root.findViewById(R.id.search_query).setOnClickListener(v -> navigation.openSearch(false));
        root.findViewById(R.id.search_filters).setOnClickListener(v -> navigation.openSearch(true));
        root.findViewById(R.id.home_history).setOnClickListener(this::history);
        root.findViewById(R.id.home_retry).setOnClickListener(v -> {
            model.stop();
            model.start();
        });
        TabLayout tabs = root.findViewById(R.id.home_tabs);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                if (!selecting) select(TABS[tab.getPosition()]);
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        LinearLayout nav = root.findViewById(R.id.home_navigation);
        for (int i = 0; i < ICONS.length; i++) {
            View item = getLayoutInflater().inflate(R.layout.home_navigation_item, nav, false);
            ((ImageView) item.findViewById(R.id.home_nav_icon)).setImageResource(ICONS[i]);
            ((TextView) item.findViewById(R.id.home_nav_text)).setText(LABELS[i]);
            int index = i;
            item.setOnClickListener(v -> navigate(index));
            nav.addView(item);
        }
        GridLayout grid = root.findViewById(R.id.home_grid);
        grid.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (gridWidth == r - l || r == l) return;
            gridWidth = r - l;
            grid.post(() -> {
                if (getView() != root || model.rows.getValue() == null) return;
                cards(grid, model.rows.getValue());
                NestedScrollView scroll = root.findViewById(R.id.home_scroll);
                scroll.post(() -> {
                    if (getView() == root) scroll.scrollTo(0, navigation.homeScroll);
                });
            });
        });
        model.rows.observe(getViewLifecycleOwner(), rows -> render(root, rows));
    }

    @Override public void onStart() {
        super.onStart();
        model.start();
    }

    @Override public void onStop() {
        navigation.homeScroll = requireView().findViewById(R.id.home_scroll).getScrollY();
        model.stop();
        super.onStop();
    }

    private void select(Section section) {
        navigation.homeSection = section;
        navigation.homeScroll = 0;
        model.select(section);
        requireView().findViewById(R.id.home_scroll).scrollTo(0, 0);
    }

    private void navigate(int index) {
        switch (index) {
            case 0: select(Section.POPULAR); break;
            case 1: select(Section.PLAN); break;
            case 2:
                if (!getChildFragmentManager().isStateSaved()
                        && getChildFragmentManager().findFragmentByTag("pantry") == null)
                    new IngredientsDialog().showNow(getChildFragmentManager(), "pantry");
                break;
            case 3: select(Section.FAVORITES); break;
            case 4: navigation.openAccount(); break;
        }
    }

    void ingredientsSaved() { select(Section.AVAILABLE); }

    private void history(View button) {
        PopupMenu menu = new PopupMenu(requireContext(), button);
        menu.getMenu().add(R.string.home_viewed).setOnMenuItemClickListener(item -> {
            select(Section.VIEWED);
            return true;
        });
        menu.getMenu().add(R.string.home_prepared).setOnMenuItemClickListener(item -> {
            select(Section.PREPARED);
            return true;
        });
        menu.show();
    }

    private void render(View root, List<HomeRecipe> rows) {
        Section section = model.section;
        int title = R.string.home_title;
        int hint = R.string.home_month;
        int empty = R.string.home_empty;
        int active = 0;
        switch (section) {
            case NEWEST: hint = R.string.home_added; break;
            case AVAILABLE:
                hint = R.string.home_ready;
                empty = model.pantry.isEmpty() ? R.string.home_empty_pantry : R.string.home_empty_available;
                break;
            case VIEWED:
                title = R.string.home_viewed;
                hint = R.string.home_week;
                empty = R.string.home_empty_viewed;
                break;
            case PREPARED:
                title = R.string.home_prepared;
                hint = R.string.home_started;
                empty = R.string.home_empty_prepared;
                break;
            case PLAN:
                title = R.string.home_plan;
                hint = R.string.home_plan_hint;
                empty = R.string.home_empty_plan;
                active = 1;
                break;
            case FAVORITES:
                title = R.string.profile_favorites;
                hint = R.string.home_favorites_hint;
                empty = R.string.home_empty_favorites;
                active = 3;
                break;
            default: break;
        }
        ((TextView) root.findViewById(R.id.home_heading)).setText(title);
        ((TextView) root.findViewById(R.id.home_hint)).setText(hint);
        TextView message = root.findViewById(R.id.home_empty);
        message.setText(empty);
        message.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.home_failure).setVisibility(model.hasErrors() ? View.VISIBLE : View.GONE);
        TabLayout tabs = root.findViewById(R.id.home_tabs);
        tabs.setVisibility(title == R.string.home_title ? View.VISIBLE : View.GONE);
        if (title == R.string.home_title && tabs.getSelectedTabPosition() != section.ordinal()) {
            selecting = true;
            tabs.selectTab(tabs.getTabAt(section.ordinal()));
            selecting = false;
        }
        LinearLayout nav = root.findViewById(R.id.home_navigation);
        for (int i = 0; i < nav.getChildCount(); i++) {
            View item = nav.getChildAt(i);
            boolean selected = i == active;
            item.setSelected(selected);
            ImageView icon = item.findViewById(R.id.home_nav_icon);
            icon.setBackgroundResource(selected ? R.drawable.home_badge : 0);
            icon.setColorFilter(requireContext().getColor(selected ? R.color.profile_accent : R.color.home_ink));
            TextView label = item.findViewById(R.id.home_nav_text);
            label.setTextColor(requireContext().getColor(selected ? R.color.profile_accent : R.color.home_muted));
            label.setTypeface(label.getTypeface(), selected ? android.graphics.Typeface.BOLD
                    : android.graphics.Typeface.NORMAL);
        }
        boolean chips = section == Section.AVAILABLE && !model.pantry.isEmpty();
        root.findViewById(R.id.home_chips_scroll).setVisibility(chips ? View.VISIBLE : View.GONE);
        if (chips) {
            LinearLayout group = root.findViewById(R.id.home_chips);
            group.removeAllViews();
            List<String> names = new ArrayList<>();
            for (String id : model.pantry)
                if (model.ingredients.containsKey(id)) names.add(model.ingredients.get(id));
            names.sort(Collator.getInstance());
            for (String name : names) {
                TextView chip = (TextView) getLayoutInflater().inflate(R.layout.home_chip, group, false);
                chip.setText(name);
                group.addView(chip);
            }
        }
        if (gridWidth > 0) cards(root.findViewById(R.id.home_grid), rows);
    }

    private void showInfo(HomeRecipe recipe) {
        String allergens = recipe.allergens.isEmpty() ? getString(R.string.home_allergens_unknown)
                : android.text.TextUtils.join(", ", recipe.allergens);
        String details = android.text.TextUtils.join("\n", new String[]{
                getString(R.string.home_chef, recipe.author), recipe.meal, recipe.dish, recipe.diet,
                getString(R.string.home_allergens, allergens),
                getString(R.string.home_servings, recipe.servings),
                getString(R.string.home_minutes, recipe.minutes)});
        new MaterialAlertDialogBuilder(requireContext()).setTitle(recipe.name).setMessage(details)
                .setPositiveButton(R.string.action_close, null).show();
    }

    private void cards(GridLayout grid, List<HomeRecipe> rows) {
        float density = getResources().getDisplayMetrics().density;
        int columns = Math.max(1, Math.min(5, (int) (gridWidth / density / 150)));
        if (grid.getColumnCount() != columns) {
            grid.removeAllViews();
            grid.setColumnCount(columns);
        }
        while (grid.getChildCount() > rows.size()) grid.removeViewAt(grid.getChildCount() - 1);
        for (int i = 0; i < rows.size(); i++) {
            HomeRecipe recipe = rows.get(i);
            if (i == grid.getChildCount())
                getLayoutInflater().inflate(R.layout.home_card, grid, true);
            View card = grid.getChildAt(i);
            GridLayout.LayoutParams params = (GridLayout.LayoutParams) card.getLayoutParams();
            params.width = gridWidth / columns - params.leftMargin - params.rightMargin;
            card.setLayoutParams(params);
            ImageView photo = card.findViewById(R.id.home_photo);
            boolean showCover = model.showCover(recipe);
            photo.setVisibility(showCover ? View.VISIBLE : View.INVISIBLE);
            if (showCover) Glide.with(this).load(recipe.photo).centerCrop().into(photo);
            else Glide.with(this).clear(photo);
            ((TextView) card.findViewById(R.id.home_name)).setText(recipe.name);
            ((TextView) card.findViewById(R.id.home_time)).setText(getString(R.string.home_minutes, recipe.minutes));
            double rating = model.rating(recipe);
            TextView score = card.findViewById(R.id.home_score);
            score.setText(rating == 0 ? getString(R.string.home_unrated) : String.format(Locale.getDefault(), "%.1f", rating));
            score.setContentDescription(rating == 0 ? getString(R.string.home_no_ratings)
                    : getString(R.string.home_rating, score.getText()));
            TextView rank = card.findViewById(R.id.home_rank);
            rank.setVisibility(model.section == Section.POPULAR && i < 3 && rating > 0 ? View.VISIBLE : View.GONE);
            rank.setText(getString(R.string.home_rank, i + 1));
            boolean planned = model.planned.contains(recipe.id);
            View toggle = card.findViewById(R.id.home_toggle);
            toggle.setContentDescription(getString(planned ? R.string.home_remove : R.string.home_add, recipe.name));
            card.findViewById(R.id.home_add_icon).setRotation(planned ? 45 : 0);
            toggle.setOnClickListener(v -> {
                model.togglePlan(recipe.id);
                Toast.makeText(requireContext(), planned ? R.string.home_plan_removed : R.string.home_plan_saved,
                        Toast.LENGTH_SHORT).show();
            });
            card.setOnClickListener(v -> navigation.openRecipe(recipe.id));
            card.setOnLongClickListener(v -> {
                showInfo(recipe);
                return true;
            });
            ViewCompat.replaceAccessibilityAction(card, AccessibilityActionCompat.ACTION_LONG_CLICK,
                    getString(R.string.home_recipe_info), (view, args) -> view.performLongClick());
        }
    }
}
