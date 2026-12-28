package com.dishly.domain.repository;

import com.dishly.domain.model.RatingSummary;
import com.dishly.domain.model.RecipeComment;
import java.util.List;

public interface RecipeRepository {
    enum Visibility { VISIBLE, NO_COVER, REMOVED }

    Subscription visibility(Callback<Visibility> callback);

    boolean favorite();

    void setFavorite(boolean selected);

    Subscription observe(Callback<RatingSummary> ratings, Callback<List<RecipeComment>> comments);

    void rate(int stars, Callback<Void> callback);

    void delete(String id, Callback<Void> callback);

    void save(String editId, String parent, String author, String text, List<byte[]> photos,
            Callback<Void> callback);
}