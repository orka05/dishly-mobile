package com.dishly.ui.home;

import android.app.Dialog;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public final class IngredientsDialog extends DialogFragment {
    private final Set<String> selected = new HashSet<>();

    @NonNull @Override public Dialog onCreateDialog(Bundle state) {
        HomeFragment home = (HomeFragment) requireParentFragment();
        HomeViewModel model = new ViewModelProvider(home).get(HomeViewModel.class);
        if (state == null) selected.addAll(model.pantry);
        else selected.addAll(state.getStringArrayList("selected"));
        return IngredientPicker.create(requireContext(), model.ingredients, selected, true, () -> {
            model.setIngredients(selected);
            home.ingredientsSaved();
        });
    }

    @Override public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putStringArrayList("selected", new ArrayList<>(selected));
    }
}
