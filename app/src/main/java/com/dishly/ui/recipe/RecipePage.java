package com.dishly.ui.recipe;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import com.dishly.R;

public final class RecipePage {
    static final int INK = 0xff1b1918, ORANGE = 0xffb84d00, MUTED = 0xff665d56;
    final ScrollView scroll;
    final LinearLayout body;
    final FrameLayout cover;
    final TextView unavailable;
    final TextView average, reportCover, reportRecipe;
    private final Context context;

    public static View preview(Context context) {
        return new RecipePage(context, null, null).scroll;
    }

    RecipePage(Context context, Runnable account, RecipeViewModel model) {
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

        LinearLayout content = column(page);
        content.setPadding(dp(17), 0, dp(17), dp(48));
        LinearLayout back = row(content);
        icon(back, R.drawable.recipe_back, 18, 18);
        if (account != null) action(back, "Account", account);
        unavailable = text(content, "", 18, MUTED, true);
        body = column(content);
        body.setVisibility(View.GONE);
        cover = new FrameLayout(context);
        body.addView(cover, -1, -2);
        ImageView hero = icon(cover, R.drawable.recipe_chicken, -1, 220);
        hero.setScaleType(ImageView.ScaleType.FIT_XY);
        reportCover = more(cover, R.string.report_photo);
        FrameLayout.LayoutParams position = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END | Gravity.TOP);
        position.setMargins(dp(10), dp(10), dp(10), dp(10));
        reportCover.setLayoutParams(position);
        LinearLayout title = row(body);
        text(title, "Lemon Chicken\n& Orzo", 34, INK, true)
                .setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        reportRecipe = more(title, R.string.report_recipe);
        LinearLayout stats = row(body);
        ImageView star = icon(stats, R.drawable.recipe_star, 17, 17);
        average = text(stats, "...", 14, MUTED, false);
        space(stats);
        icon(stats, R.drawable.recipe_clock, 17, 17);
        text(stats, "30 min", 14, MUTED, false);
        space(stats);
        icon(stats, R.drawable.recipe_people, 17, 17);
        text(stats, "2 servings", 14, MUTED, false);
        text(body, "Golden chicken and tender orzo in a bright lemon sauce, finished with spinach and Parmesan.", 16,
                MUTED, false);
        if (model == null) {
            header.setVisibility(View.GONE);
            back.setVisibility(View.GONE);
            unavailable.setVisibility(View.GONE);
            reportRecipe.setVisibility(View.GONE);
            cover.setVisibility(View.GONE);
            average.setVisibility(View.GONE);
            star.setVisibility(View.GONE);
            body.setVisibility(View.VISIBLE);
            instructions();
            return;
        }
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
        text(start, "Start preparing", 16, 0xffffffff, true);
        ImageView heart = icon(controls, R.drawable.recipe_heart, 48, 48);
        heart.setBackground(box(0xfffffdfa));
        heart.setPadding(dp(12), dp(12), dp(12), dp(12));
        heart.setContentDescription("Favorite");
        heart.setSelected(model.favorite());
        heart.setBackground(box(heart.isSelected() ? 0xffffd6bc : 0xfffffdfa));
        heart.setOnClickListener(v -> {
            v.setSelected(!v.isSelected());
            model.setFavorite(v.isSelected());
            v.setBackground(box(v.isSelected() ? 0xffffd6bc : 0xfffffdfa));
        });
        LinearLayout ingredients = instructions();
        start.setOnClickListener(v -> scroll.smoothScrollTo(0, ingredients.getTop() + body.getTop() + content.getTop()));
    }

    private LinearLayout instructions() {
        LinearLayout ingredients = card(body);
        LinearLayout heading = row(ingredients);
        text(heading, "Ingredients", 24, INK, true);
        space(heading);
        text(heading, "2 servings", 13, ORANGE, true);
        String[] names = { "Boneless chicken breast", "Orzo", "Chicken stock", "Lemon", "Garlic", "Olive oil",
                "Parmesan", "Baby spinach" };
        String[] amounts = { "300 g", "150 g", "350 ml", "1", "2 cloves", "1 tbsp", "30 g", "50 g" };
        for (int i = 0; i < names.length; i++) {
            LinearLayout line = row(ingredients);
            line.setMinimumHeight(dp(42));
            text(line, "\u2022", 20, ORANGE, true);
            TextView ingredient = text(line, names[i], 15, INK, false);
            ingredient.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            text(line, amounts[i], 15, INK, true);
        }
        text(body, "Instructions", 25, INK, true);
        step("1", "Sear the chicken",
                "Season the chicken, then sear in olive oil until golden. Transfer it to a plate.");
        step("2", "Simmer the orzo",
                "Add garlic and orzo to the pan. Stir in the stock and lemon zest, then simmer until the orzo is tender.");
        step("3", "Finish and serve",
                "Return the chicken to the pan to finish cooking. Stir in the spinach, Parmesan and lemon juice before serving.");
        return ingredients;
    }

    private TextView more(ViewGroup parent, int description) {
        TextView menu = text(parent, "\u22ef", 20, INK, true);
        menu.setContentDescription(context.getString(description));
        menu.setGravity(Gravity.CENTER);
        menu.setMinWidth(dp(48));
        menu.setMinHeight(dp(48));
        menu.setBackground(box(0xfffffdfa));
        return menu;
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
