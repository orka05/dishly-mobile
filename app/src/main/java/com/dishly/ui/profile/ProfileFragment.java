package com.dishly.ui.profile;

import android.os.Bundle;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.Space;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.PopupMenu;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.dishly.R;
import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.model.Profile;
import com.dishly.ui.NavigationViewModel;
import com.dishly.ui.auth.AuthViewModel;
import com.dishly.ui.common.AdminAccess;
import com.dishly.ui.home.HomeNavigation;
import com.google.android.material.tabs.TabLayout;

public final class ProfileFragment extends Fragment {
    private static final String SELECTED_TAB = "profileTab";

    public ProfileFragment() {
        super(R.layout.profile_screen);
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle state) {
        ProfileViewModel model = new ViewModelProvider(this).get(ProfileViewModel.class);
        ViewModelProvider activity = new ViewModelProvider(requireActivity());
        AuthViewModel auth = activity.get(AuthViewModel.class);
        NavigationViewModel navigation = activity.get(NavigationViewModel.class);
        HomeNavigation.bind(view, section -> navigation.openHome(section, false),
                () -> navigation.openHome(navigation.homeSection, true), navigation::openAccount);
        HomeNavigation.highlight(view, model.visiting ? -1 : HomeNavigation.ACCOUNT);
        if (model.visiting) {
            view.findViewById(R.id.profile_owner_actions).setVisibility(View.GONE);
            view.findViewById(R.id.profile_options).setVisibility(View.GONE);
            view.findViewById(R.id.my_reports).setVisibility(View.GONE);
            view.findViewById(R.id.my_requests).setVisibility(View.GONE);
            view.findViewById(R.id.profile_tabs).setVisibility(View.GONE);
            view.findViewById(R.id.profile_new_recipe).setVisibility(View.GONE);
            TextView heading = view.findViewById(R.id.profile_author_recipes);
            heading.setText(getString(R.string.profile_author_recipes, requireArguments().getString("authorName")));
            heading.setVisibility(View.VISIBLE);
        } else {
            bindOwnerActions(view, model, auth, navigation);
        }
        bindRecipes(view, model, navigation, state);
    }

    private void bindOwnerActions(View view, ProfileViewModel model, AuthViewModel auth,
            NavigationViewModel navigation) {
        view.findViewById(R.id.profile_logout).setOnClickListener(button -> auth.logout());
        view.findViewById(R.id.my_reports).setOnClickListener(v -> navigation.openReports());
        view.findViewById(R.id.my_requests).setOnClickListener(v -> navigation.openRequests(false));
        View options = view.findViewById(R.id.profile_options);
        model.access.observe(getViewLifecycleOwner(),
                access -> options.setVisibility(access == AdminAccess.State.ALLOWED ? View.VISIBLE : View.GONE));
        options.setOnClickListener(anchor -> {
            PopupMenu menu = new PopupMenu(requireContext(), anchor);
            menu.getMenu().add(R.string.catalog_title).setOnMenuItemClickListener(item -> {
                navigation.openCatalog();
                return true;
            });
            menu.getMenu().add(R.string.manage_reports).setOnMenuItemClickListener(item -> {
                navigation.openModeration();
                return true;
            });
            menu.show();
        });
        View edit = view.findViewById(R.id.profile_edit);
        edit.setOnClickListener(button -> {
            if (!getChildFragmentManager().isStateSaved()
                    && getChildFragmentManager().findFragmentByTag("edit") == null)
                new EditProfileDialog().showNow(getChildFragmentManager(), "edit");
        });

    }

    private void bindRecipes(View view, ProfileViewModel model, NavigationViewModel navigation, Bundle state) {
        View edit = view.findViewById(R.id.profile_edit);
        View retry = view.findViewById(R.id.profile_retry);
        View loading = view.findViewById(R.id.profile_loading);
        retry.setOnClickListener(button -> {
            retry.setVisibility(View.GONE);
            loading.setVisibility(View.VISIBLE);
            model.retry();
        });
        GridLayout grid = view.findViewById(R.id.profile_recipes);
        TextView message = view.findViewById(R.id.profile_recipes_message);
        TextView count = view.findViewById(R.id.profile_recipe_count);
        TabLayout tabs = view.findViewById(R.id.profile_tabs);
        View newRecipe = view.findViewById(R.id.profile_new_recipe);
        Runnable renderTab = () -> {
            boolean saved = !model.visiting && tabs.getSelectedTabPosition() == 1;
            java.util.List<HomeRecipe> recipes = (saved ? model.favorites : model.recipes).getValue();
            grid.removeAllViews();
            if (!model.visiting && !saved)
                grid.addView(newRecipe);
            message.setVisibility(View.GONE);
            if (recipes == null) {
                completeRow(grid);
                if (model.recipeError() || (saved && model.favoritesFailed)) {
                    message.setText(
                            saved && model.favoritesFailed ? R.string.favorite_error : R.string.profile_recipes_error);
                    message.setVisibility(View.VISIBLE);
                    retry.setVisibility(View.VISIBLE);
                }
                return;
            }
            if (recipes.isEmpty()) {
                message.setText(model.visiting ? R.string.profile_author_empty
                        : saved ? R.string.home_empty_favorites : R.string.profile_recipes_empty);
                message.setVisibility(View.VISIBLE);
            }
            for (HomeRecipe recipe : recipes) {
                View card = getLayoutInflater().inflate(R.layout.profile_recipe_card, grid, false);
                ImageView cover = card.findViewById(R.id.home_photo);
                if (model.showCover(recipe))
                    Glide.with(this).load(recipe.photo).centerCrop().into(cover);
                ((TextView) card.findViewById(R.id.home_name)).setText(recipe.name);
                ((TextView) card.findViewById(R.id.home_time))
                        .setText(getString(R.string.home_minutes, recipe.minutes));
                card.setOnClickListener(button -> navigation.openRecipe(recipe.id));
                if (!model.visiting) {
                    java.util.Set<String> ids = model.favoriteIds.getValue();
                    boolean favorite = saved || (ids != null && ids.contains(recipe.id));
                    View toggle = card.findViewById(R.id.profile_favorite_toggle);
                    toggle.setVisibility(View.VISIBLE);
                    toggle.setEnabled(ids != null);
                    toggle.setContentDescription(
                            getString(favorite ? R.string.home_remove : R.string.home_add, recipe.name));
                    card.findViewById(R.id.home_add_icon).setRotation(favorite ? 45 : 0);
                    toggle.setOnClickListener(button -> model.setFavorite(recipe, !favorite));
                }
                grid.addView(card);
            }
            completeRow(grid);
        };
        model.recipes.observe(getViewLifecycleOwner(), recipes -> {
            if (recipes != null)
                count.setText(getResources().getQuantityString(R.plurals.profile_recipe_count,
                        recipes.size(), recipes.size()));
            if (model.visiting || tabs.getSelectedTabPosition() == 0)
                renderTab.run();
        });
        if (!model.visiting)
            model.favorites.observe(getViewLifecycleOwner(), favorites -> {
                if (tabs.getSelectedTabPosition() == 1)
                    renderTab.run();
            });
        model.profile.observe(getViewLifecycleOwner(), profile -> {
            edit.setEnabled(!model.visiting && profile != null);
            loading.setVisibility(View.GONE);
            retry.setVisibility(profile == null ? View.VISIBLE : View.GONE);
            if (profile == null) {
                TextView bio = view.findViewById(R.id.profile_bio);
                bio.setText(R.string.profile_error);
            } else {
                render(view, profile);
                if (model.recipes.getValue() == null)
                    count.setText(getResources().getQuantityString(
                            R.plurals.profile_recipe_count, profile.recipeCount, profile.recipeCount));
            }
            model.loadRecipes(requireContext(), profile == null ? null : profile.username);
        });

        if (model.visiting)
            return;
        model.favoriteIds.observe(getViewLifecycleOwner(), ids -> {
            if (tabs.getSelectedTabPosition() == 0)
                renderTab.run();
        });
        model.favoriteChangeFailed.observe(getViewLifecycleOwner(), failed -> {
            if (!Boolean.TRUE.equals(failed))
                return;
            android.widget.Toast.makeText(requireContext(), R.string.favorite_error, android.widget.Toast.LENGTH_SHORT)
                    .show();
            model.favoriteChangeFailed.setValue(false);
        });
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                navigation.profileFavorites = tab.getPosition() == 1;
                renderTab.run();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
        if (state != null)
            tabs.selectTab(tabs.getTabAt(state.getInt(SELECTED_TAB)));
        else if (navigation.profileFavorites)
            tabs.selectTab(tabs.getTabAt(1));
    }

    private static void completeRow(GridLayout grid) {
        int count = grid.getChildCount();
        if (count % grid.getColumnCount() == 0)
            return;
        GridLayout.LayoutParams card = (GridLayout.LayoutParams) grid.getChildAt(count - 1).getLayoutParams();
        GridLayout.LayoutParams space = new GridLayout.LayoutParams();
        space.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        space.width = 0;
        space.height = 0;
        space.setMargins(card.leftMargin, 0, card.rightMargin, 0);
        grid.addView(new Space(grid.getContext()), space);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (getView() != null) {
            TabLayout tabs = requireView().findViewById(R.id.profile_tabs);
            outState.putInt(SELECTED_TAB, tabs.getSelectedTabPosition());
        }
    }

    private void render(View view, Profile profile) {
        TextView username = view.findViewById(R.id.profile_username);
        TextView initial = view.findViewById(R.id.profile_initial);
        TextView location = view.findViewById(R.id.profile_location);
        TextView bio = view.findViewById(R.id.profile_bio);
        ImageView photo = view.findViewById(R.id.profile_photo);
        username.setText(profile.username);
        initial.setText(profile.initial());
        location.setText(profile.location.isEmpty() ? getString(R.string.profile_no_location) : profile.location);
        bio.setText(profile.bio.isEmpty() ? getString(R.string.profile_no_bio) : profile.bio);
        if (profile.photo == null && profile.photoUrl.isEmpty()) {
            Glide.with(this).clear(photo);
            photo.setImageDrawable(null);
        } else {
            Glide.with(this).load(profile.photo != null ? profile.photo : profile.photoUrl).circleCrop().into(photo);
        }
    }
}