package com.dishly.ui.profile;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.PopupMenu;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.dishly.R;
import com.dishly.domain.model.Profile;
import com.dishly.ui.NavigationViewModel;
import com.dishly.ui.auth.AuthViewModel;
import com.dishly.ui.common.AdminAccess;
import com.google.android.material.tabs.TabLayout;

public final class ProfileFragment extends Fragment {
    private static final String SELECTED_TAB = "profileTab";

    public ProfileFragment() {
        super(R.layout.fragment_profile);
    }

    @Override public void onViewCreated(@NonNull View view, Bundle state) {
        ProfileViewModel model = new ViewModelProvider(this).get(ProfileViewModel.class);
        ViewModelProvider activity = new ViewModelProvider(requireActivity());
        AuthViewModel auth = activity.get(AuthViewModel.class);
        NavigationViewModel navigation = activity.get(NavigationViewModel.class);
        view.findViewById(R.id.profile_logout).setOnClickListener(button -> auth.logout());
        view.findViewById(R.id.my_reports).setOnClickListener(v -> navigation.openReports());
        view.findViewById(R.id.my_requests).setOnClickListener(v -> navigation.openRequests(false));
        View options = view.findViewById(R.id.profile_options);
        model.access.observe(getViewLifecycleOwner(), access ->
                options.setVisibility(access == AdminAccess.State.ALLOWED ? View.VISIBLE : View.GONE));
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
            if (!getChildFragmentManager().isStateSaved() && getChildFragmentManager().findFragmentByTag("edit") == null)
                new EditProfileDialog().showNow(getChildFragmentManager(), "edit");
        });

        View retry = view.findViewById(R.id.profile_retry);
        View loading = view.findViewById(R.id.profile_loading);
        retry.setOnClickListener(button -> {
            retry.setVisibility(View.GONE);
            loading.setVisibility(View.VISIBLE);
            model.retry();
        });
        model.profile.observe(getViewLifecycleOwner(), profile -> {
            edit.setEnabled(profile != null);
            loading.setVisibility(View.GONE);
            retry.setVisibility(profile == null ? View.VISIBLE : View.GONE);
            if (profile == null) {
                TextView bio = view.findViewById(R.id.profile_bio);
                bio.setText(R.string.profile_error);
            } else {
                render(view, profile);
            }
        });

        TabLayout tabs = view.findViewById(R.id.profile_tabs);
        View newRecipe = view.findViewById(R.id.profile_new_recipe);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                newRecipe.setVisibility(tab.getPosition() == 0 ? View.VISIBLE : View.GONE);
            }

            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        if (state != null) tabs.selectTab(tabs.getTabAt(state.getInt(SELECTED_TAB)));
    }

    @Override public void onSaveInstanceState(@NonNull Bundle outState) {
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
        TextView count = view.findViewById(R.id.profile_recipe_count);
        TextView bio = view.findViewById(R.id.profile_bio);
        ImageView photo = view.findViewById(R.id.profile_photo);
        username.setText(profile.username);
        initial.setText(profile.initial());
        location.setText(profile.location.isEmpty() ? getString(R.string.profile_no_location) : profile.location);
        bio.setText(profile.bio.isEmpty() ? getString(R.string.profile_no_bio) : profile.bio);
        count.setText(getResources().getQuantityString(R.plurals.profile_recipe_count,
                profile.recipeCount, profile.recipeCount));
        if (profile.photo == null && profile.photoUrl.isEmpty()) {
            Glide.with(this).clear(photo);
            photo.setImageDrawable(null);
        } else {
            Glide.with(this).load(profile.photo != null ? profile.photo : profile.photoUrl).circleCrop().into(photo);
        }
    }
}