package com.dishly.domain.service;

import com.dishly.domain.model.HomeRecipe;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public final class HomeFeed {
    public enum Section {
        POPULAR, NEWEST, AVAILABLE, VIEWED, PREPARED, FAVORITES
    }

    private HomeFeed() {
    }

    public static long monthStart(long now) {
        Calendar start = Calendar.getInstance();
        start.setTimeInMillis(now);
        start.add(Calendar.MONTH, -1);
        return start.getTimeInMillis();
    }

    public static List<HomeRecipe> byAuthor(List<HomeRecipe> recipes, String username, long now) {
        return byAuthor(recipes, null, username, now);
    }

    public static List<HomeRecipe> byAuthor(List<HomeRecipe> recipes, String uid, String username, long now) {
        List<HomeRecipe> authored = new ArrayList<>();
        for (HomeRecipe recipe : recipes) {
            if (recipe.authorId == null ? username.equalsIgnoreCase(recipe.author) : recipe.authorId.equals(uid))
                authored.add(recipe);
        }
        return select(Section.NEWEST, authored, Collections.emptyMap(), Collections.emptySet(),
                Collections.emptyMap(), now);
    }

    public static boolean canPrepare(HomeRecipe recipe, Set<String> pantry) {
        return !recipe.ingredients.isEmpty() && pantry.containsAll(recipe.ingredients.keySet());
    }

    public static List<HomeRecipe> select(Section section, List<HomeRecipe> recipes,
            Map<String, Double> monthlyRatings, Set<String> pantry,
            Map<String, Long> history, long now) {
        List<HomeRecipe> result = new ArrayList<>();
        for (HomeRecipe recipe : recipes) {
            if (recipe.publishedAt > now)
                continue;
            Long timestamp = history.get(recipe.id);
            switch (section) {
                case AVAILABLE:
                    if (canPrepare(recipe, pantry))
                        result.add(recipe);
                    break;
                case VIEWED:
                    if (timestamp != null && timestamp >= now - TimeUnit.DAYS.toMillis(7) && timestamp <= now)
                        result.add(recipe);
                    break;
                case PREPARED:
                case FAVORITES:
                    if (timestamp != null && timestamp <= now)
                        result.add(recipe);
                    break;
                default:
                    result.add(recipe);
            }
        }
        Comparator<HomeRecipe> order = Comparator.comparingLong((HomeRecipe r) -> r.publishedAt)
                .reversed().thenComparing(r -> r.id);
        if (section == Section.POPULAR) {
            // Keep unrated recipes discoverable after the ranked ones.
            order = Comparator.comparingDouble((HomeRecipe r) -> monthlyRatings.getOrDefault(r.id, 0.0))
                    .reversed().thenComparing(order);
        } else if (section == Section.VIEWED || section == Section.PREPARED) {
            order = Comparator.comparingLong((HomeRecipe r) -> history.get(r.id)).reversed().thenComparing(order);
        }
        result.sort(order);
        return result;
    }
}
