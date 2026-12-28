package com.dishly.ui.recipe;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import com.dishly.R;
import com.bumptech.glide.Glide;
import com.dishly.domain.model.HomeRecipe;

import java.util.Map;

final class RecipePage {
    static final int INK = 0xff1b1918, ORANGE = 0xffb84d00, MUTED = 0xff665d56;
    final ScrollView scroll;
    final LinearLayout body;
    final TextView average;
    private final Context context;

    RecipePage(Context context, Runnable goBack, Runnable account, RecipeViewModel model) {
        HomeRecipe recipe = model.recipe;
        this.context = context;
        scroll = new ScrollView(context);
        scroll.setBackgroundColor(0xfffbf7f2);
        LinearLayout page = column(null);
        scroll.addView(page);
        LinearLayout header = row(page);
        header.setBackgroundColor(0xfffffdfa);
        header.setPadding(dp(16), 0, dp(16), 0);
        header.setMinimumHeight(dp(60));
        icon(header, R.drawable.catalog_logo, 94, 33);
        space(header);

        body = column(page);
        body.setPadding(dp(17), 0, dp(17), dp(48));
        LinearLayout back = row(body);
        icon(back, R.drawable.recipe_back, 18, 18);
        action(back, context.getString(R.string.home_back), goBack);
        back.setOnClickListener(v -> goBack.run());
        space(back);
        action(back, context.getString(R.string.home_account), account);
        ImageView hero = icon(body, 0, -1, 220);
        int cover = recipe.photo == R.drawable.home_chicken ? R.drawable.recipe_chicken : recipe.photo;
        Glide.with(context).load(cover).centerCrop().into(hero);
        text(body, recipe.name, 34, INK, true);
        text(body, context.getString(R.string.home_chef, recipe.author), 14, MUTED, false);
        LinearLayout stats = row(body);
        icon(stats, R.drawable.recipe_star, 17, 17);
        average = text(stats, "...", 14, MUTED, false);
        space(stats);
        icon(stats, R.drawable.recipe_clock, 17, 17);
        text(stats, context.getString(R.string.home_minutes, recipe.minutes), 14, MUTED, false);
        space(stats);
        icon(stats, R.drawable.recipe_people, 17, 17);
        String servings = context.getString(R.string.home_servings, recipe.servings);
        text(stats, servings, 14, MUTED, false);
        text(body, android.text.TextUtils.join(" · ", new String[]{recipe.meal, recipe.dish, recipe.diet}), 14, MUTED, false);
        String allergens = recipe.allergens.isEmpty() ? context.getString(R.string.home_allergens_unknown)
                : android.text.TextUtils.join(", ", recipe.allergens);
        text(body, context.getString(R.string.home_allergens, allergens), 14, MUTED, false);
        text(body, recipe.story, 16, MUTED, false);
        LinearLayout controls = row(body);
        controls.setPadding(dp(12), dp(8), dp(12), dp(14));
        LinearLayout start = row(controls);
        start.setLayoutParams(new LinearLayout.LayoutParams(0, dp(48), 1));
        start.setGravity(Gravity.CENTER);
        start.setBackground(box(ORANGE));
        FrameLayout pot = new FrameLayout(context);
        start.addView(pot);
        icon(pot, R.drawable.recipe_cook, 18, 18);
        icon(pot, R.drawable.recipe_pot, 20, 20);
        text(start, context.getString(R.string.home_start), 16, 0xffffffff, true);
        ImageView heart = icon(controls, R.drawable.recipe_heart, 48, 48);
        heart.setBackground(box(0xfffffdfa));
        heart.setPadding(dp(12), dp(12), dp(12), dp(12));
        heart.setContentDescription(context.getString(R.string.profile_favorites));
        heart.setSelected(model.favorite());
        heart.setBackground(box(heart.isSelected() ? 0xffffd6bc : 0xfffffdfa));
        heart.setOnClickListener(v -> {
            v.setSelected(!v.isSelected());
            model.setFavorite(v.isSelected());
            v.setBackground(box(v.isSelected() ? 0xffffd6bc : 0xfffffdfa));
        });
        LinearLayout ingredients = card(body);
        LinearLayout heading = row(ingredients);
        text(heading, context.getString(R.string.home_ingredients), 24, INK, true);
        space(heading);
        text(heading, servings, 13, ORANGE, true);
        for (Map.Entry<String, String> entry : recipe.ingredients.entrySet()) {
            LinearLayout line = row(ingredients);
            line.setMinimumHeight(dp(42));
            text(line, "\u2022", 20, ORANGE, true);
            TextView ingredient = text(line, entry.getValue(), 15, INK, false);
            ingredient.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            text(line, recipe.amounts.get(entry.getKey()), 15, INK, true);
        }
        start.setOnClickListener(v -> {
            model.startPreparing();
            scroll.smoothScrollTo(0, ingredients.getTop() + body.getTop());
        });
        text(body, context.getString(R.string.home_instructions), 25, INK, true);
        int number = 1;
        for (Map.Entry<String, String> entry : recipe.steps.entrySet())
            step(String.valueOf(number++), entry.getKey(), entry.getValue());
    }

    private void step(String number, String title, String description) {
        LinearLayout line = row(body);
        line.setGravity(Gravity.TOP);
        TextView badge = text(line, number, 16, ORANGE, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(box(0xffffead0));
        badge.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        LinearLayout info = column(line);
        info.setPadding(dp(10), 0, 0, dp(12));
        text(info, title, 18, INK, true);
        text(info, description, 16, MUTED, false);
    }

    int dp(int n) {
        return Math.round(n * context.getResources().getDisplayMetrics().density);
    }

    GradientDrawable box(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(16));
        shape.setStroke(dp(1), 0xffebdfd5);
        return shape;
    }

    LinearLayout column(ViewGroup parent) {
        LinearLayout group = new LinearLayout(context);
        group.setOrientation(LinearLayout.VERTICAL);
        if (parent != null)
            parent.addView(group, -1, -2);
        return group;
    }

    LinearLayout card(ViewGroup parent) {
        LinearLayout card = column(parent);
        card.setBackground(box(0xfffffdfa));
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        return card;
    }

    LinearLayout row(ViewGroup parent) {
        LinearLayout line = column(parent);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        return line;
    }

    void space(LinearLayout row) {
        row.addView(new Space(context), new LinearLayout.LayoutParams(0, 1, 1));
    }

    ImageView icon(ViewGroup parent, int resource, int width, int height) {
        ImageView icon = new ImageView(context);
        icon.setImageResource(resource);
        parent.addView(icon, width < 0 ? -1 : dp(width), dp(height));
        return icon;
    }

    TextView text(ViewGroup parent, String value, int size, int color, boolean bold) {
        TextView label = new TextView(context);
        label.setText(value);
        label.setTextColor(color);
        label.setTextSize(size);
        label.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(context,
                size >= 24 ? R.font.nunito_extra_bold : bold ? R.font.dm_sans_bold : R.font.dm_sans_regular));
        label.setPadding(dp(5), dp(size >= 24 ? 14 : 6), dp(5), dp(6));
        parent.addView(label, -2, -2);
        return label;
    }

    TextView action(ViewGroup parent, String title, Runnable click) {
        TextView link = text(parent, title, 15, ORANGE, true);
        link.setMinHeight(dp(48));
        link.setGravity(Gravity.CENTER);
        link.setOnClickListener(v -> click.run());
        return link;
    }
}
