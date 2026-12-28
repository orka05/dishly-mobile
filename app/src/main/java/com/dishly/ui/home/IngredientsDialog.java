package com.dishly.ui.home;

import android.app.Dialog;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.dishly.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class IngredientsDialog extends DialogFragment {
    private final Set<String> selected = new HashSet<>();

    @NonNull @Override public Dialog onCreateDialog(Bundle state) {
        HomeFragment home = (HomeFragment) requireParentFragment();
        HomeViewModel model = new ViewModelProvider(home).get(HomeViewModel.class);
        if (state == null) selected.addAll(model.pantry);
        else selected.addAll(state.getStringArrayList("selected"));
        List<String> ids = new ArrayList<>(model.ingredients.keySet());
        Collator collator = Collator.getInstance();
        ids.sort((a, b) -> collator.compare(model.ingredients.get(a), model.ingredients.get(b)));
        String[] labels = new String[ids.size()];
        boolean[] checked = new boolean[ids.size()];
        for (int i = 0; i < ids.size(); i++) {
            labels[i] = model.ingredients.get(ids.get(i));
            checked[i] = selected.contains(ids.get(i));
        }
        return new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.home_pantry_title)
                .setMultiChoiceItems(labels, checked, (dialog, index, on) -> {
                    if (on) selected.add(ids.get(index));
                    else selected.remove(ids.get(index));
                })
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.home_pantry_save, (dialog, which) -> {
                    model.setIngredients(selected);
                    home.ingredientsSaved();
                }).create();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putStringArrayList("selected", new ArrayList<>(selected));
    }
}
