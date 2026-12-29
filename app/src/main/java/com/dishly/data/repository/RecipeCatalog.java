package com.dishly.data.repository;

import android.content.res.Resources;
import android.util.Log;

import androidx.annotation.Keep;

import com.dishly.R;
import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.model.RatingSummary;
import com.dishly.domain.service.HomeFeed;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Blob;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class RecipeCatalog {
    private static List<Entry> catalog = Collections.emptyList();

    private RecipeCatalog() {
    }

    public static void load(Runnable ready, Runnable retry) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null)
            return;
        FirebaseFirestore.getInstance().collection("recipes").get().addOnCompleteListener(task -> {
            if (!uid.equals(FirebaseAuth.getInstance().getUid()))
                return;
            List<Entry> result = new ArrayList<>();
            if (task.isSuccessful()) {
                for (QueryDocumentSnapshot document : task.getResult()) {
                    try {
                        Entry entry = document.toObject(Entry.class);
                        entry.id = document.getId();
                        if (entry.coverBytes != null) {
                            entry.image = entry.coverBytes.toBytes();
                            entry.coverBytes = null;
                        }
                        if (entry.authorId != null && entry.author != null && entry.name != null
                                && entry.ingredients != null && entry.steps != null)
                            result.add(entry);
                    } catch (RuntimeException error) {
                        Log.w("RecipeCatalog", "Invalid recipe: " + document.getId(), error);
                    }
                }
            } else {
                Log.w("RecipeCatalog", "Recipe fetch failed", task.getException());
                retry.run();
                return;
            }
            if (result.size() != task.getResult().size()
                    || (result.isEmpty() && task.getResult().getMetadata().isFromCache())) {
                retry.run();
                return;
            }
            catalog = result;
            ready.run();
        });
    }

    public static List<HomeRecipe> read(Resources resources) {
        List<HomeRecipe> result = new ArrayList<>();
        for (Entry entry : catalog)
            result.add(entry.toRecipe(resources));
        return result;
    }

    static RatingSummary initialRatings(String id) {
        RatingSummary summary = new RatingSummary();
        long now = System.currentTimeMillis();
        long since = HomeFeed.monthStart(now);
        for (Entry entry : catalog) {
            if (!id.equals(entry.id) || entry.demoVotes == null || entry.demoRatedAt == null)
                continue;
            for (Long vote : entry.demoVotes)
                summary.addDated(vote.intValue(), false, entry.demoRatedAt.toDate().getTime(), since, now);
            break;
        }
        return summary;
    }

    @Keep
    public static final class Entry {
        public String id, name, author, authorId, photo, story, meal, dish, diet;
        public int minutes, servings;
        public long publishedAt;
        public List<Map<String, String>> ingredients, steps;
        public List<String> allergens;
        public List<Long> demoVotes;
        public Timestamp demoRatedAt;
        public Blob coverBytes;
        private byte[] image;

        private static int resource(Resources resources, String value, String type) {
            String prefix = "@" + type + "/";
            if (value == null || !value.startsWith(prefix))
                return 0;
            return resources.getIdentifier(value.substring(prefix.length()), type,
                    resources.getResourcePackageName(R.string.app_name));
        }

        private static String label(Resources resources, String value) {
            int key = resource(resources, value, "string");
            return key == 0 ? (value == null ? "" : value) : resources.getString(key);
        }

        HomeRecipe toRecipe(Resources resources) {
            HomeRecipe recipe = new HomeRecipe(id, name, minutes, publishedAt,
                    image != null ? image : resource(resources, photo, "drawable"));
            recipe.authorId = authorId;
            recipe.author = author;
            recipe.story = story;
            recipe.servings = servings;
            recipe.meal = label(resources, meal);
            recipe.dish = label(resources, dish);
            recipe.diet = label(resources, diet);
            for (Map<String, String> ingredient : ingredients) {
                recipe.ingredients.put(ingredient.get("id"), ingredient.get("name"));
                recipe.amounts.put(ingredient.get("id"), ingredient.get("amount"));
            }
            for (Map<String, String> step : steps) {
                String method = label(resources, step.get("method"));
                if (!recipe.preparations.contains(method))
                    recipe.preparations.add(method);
                recipe.steps.put(step.get("title"), step.get("body"));
            }
            if (allergens != null) {
                for (String allergen : allergens)
                    recipe.allergens.add(label(resources, allergen));
            }
            return recipe;
        }
    }
}