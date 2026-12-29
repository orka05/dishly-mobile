package com.dishly.ui.home;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.dishly.R;
import com.dishly.domain.service.HomeFeed.Section;

import java.util.function.Consumer;

public final class HomeNavigation {
    public static final int ACCOUNT = 3;

    private HomeNavigation() {
    }

    public static void bind(View root, Consumer<Section> select, Runnable pantry, Runnable account) {
        LinearLayout bar = root.findViewById(R.id.home_navigation);
        add(bar, R.drawable.home_home, R.string.home_tab, () -> select.accept(Section.POPULAR));
        add(bar, R.drawable.home_map, R.string.home_map,
                () -> Toast.makeText(root.getContext(), R.string.home_map_pending, Toast.LENGTH_SHORT).show());
        add(bar, R.drawable.home_groceries, R.string.home_groceries, pantry);
        add(bar, R.drawable.home_account, R.string.home_account, account);
    }

    private static void add(LinearLayout bar, int icon, int label, Runnable action) {
        View item = LayoutInflater.from(bar.getContext()).inflate(R.layout.home_navigation_item, bar, false);
        ((ImageView) item.findViewById(R.id.home_nav_icon)).setImageResource(icon);
        ((TextView) item.findViewById(R.id.home_nav_text)).setText(label);
        item.setOnClickListener(button -> action.run());
        bar.addView(item);
    }

    public static void highlight(View root, int active) {
        LinearLayout bar = root.findViewById(R.id.home_navigation);
        for (int index = 0; index < bar.getChildCount(); index++) {
            View item = bar.getChildAt(index);
            boolean selected = index == active;
            item.setSelected(selected);
            ImageView icon = item.findViewById(R.id.home_nav_icon);
            icon.setBackgroundResource(selected ? R.drawable.home_badge : 0);
            icon.setColorFilter(root.getContext().getColor(selected ? R.color.profile_accent : R.color.home_ink));
            TextView label = item.findViewById(R.id.home_nav_text);
            label.setTextColor(root.getContext().getColor(selected ? R.color.profile_accent : R.color.home_muted));
            label.setTypeface(label.getTypeface(), selected ? Typeface.BOLD : Typeface.NORMAL);
        }
    }
}