package com.dishly.domain.repository;

import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.model.RatingSummary;
import com.dishly.domain.service.HomeFeed.Section;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface HomeRepository {
    List<HomeRecipe> recipes();

    Subscription ratings(String recipeId, Callback<RatingSummary> callback);

    RatingSummary initialRatings(String recipeId);

    Map<String, Long> history(Section section);

    Subscription observePantry(Callback<Void> callback);

    void record(Section section, String recipeId);

    Subscription favorites(Callback<Set<String>> callback);

    void setFavorite(String recipeId, boolean selected, Callback<Void> callback);

    Set<String> ingredients();

    void setIngredients(Set<String> ids);
}
