package com.dishly.ui.home;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckedTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.dishly.R;
import com.dishly.domain.service.RecipeSearch;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class IngredientPicker {
    private IngredientPicker() {}

    static AlertDialog create(Context context, Map<String, String> names, Set<String> selection,
                              boolean pantry, Runnable confirm) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context);
        LayoutInflater inflater = LayoutInflater.from(builder.getContext());
        View content = inflater.inflate(R.layout.ingredient_picker, null);
        LinearLayout list = content.findViewById(R.id.ingredient_choices);
        TextView count = content.findViewById(R.id.ingredient_count);
        count.setText(context.getString(R.string.search_ingredient_count, selection.size()));

        List<String> ids = new ArrayList<>(names.keySet());
        Collator collator = Collator.getInstance();
        ids.sort((a, b) -> {
            int selectedFirst = Boolean.compare(selection.contains(b), selection.contains(a));
            return selectedFirst != 0 ? selectedFirst : collator.compare(names.get(a), names.get(b));
        });
        for (String id : ids) {
            CheckedTextView row = (CheckedTextView) inflater.inflate(
                    android.R.layout.simple_list_item_multiple_choice, list, false);
            row.setText(names.get(id));
            row.setChecked(selection.contains(id));
            row.setOnClickListener(v -> {
                if (!selection.remove(id)) selection.add(id);
                row.setChecked(selection.contains(id));
                count.setText(context.getString(R.string.search_ingredient_count, selection.size()));
            });
            list.addView(row);
        }

        EditText query = content.findViewById(R.id.ingredient_query);
        ScrollView scroll = content.findViewById(R.id.ingredient_scroll);
        SearchFragment.watch(query, () -> {
            String term = query.getText().toString();
            boolean any = false;
            for (int i = 0; i < ids.size(); i++) {
                boolean match = RecipeSearch.ingredientMatches(names.get(ids.get(i)), term);
                list.getChildAt(i).setVisibility(match ? View.VISIBLE : View.GONE);
                any |= match;
            }
            content.findViewById(R.id.ingredient_empty).setVisibility(any ? View.GONE : View.VISIBLE);
            scroll.scrollTo(0, 0);
        });
        return builder.setTitle(pantry ? R.string.home_pantry_title : R.string.search_choose)
                .setView(content)
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(pantry ? R.string.home_pantry_save : R.string.search_use,
                        (dialog, which) -> confirm.run()).create();
    }
}
