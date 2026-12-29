package com.dishly.domain.repository;

import com.dishly.domain.model.CatalogItem;
import com.dishly.domain.model.Suggestion;
import java.util.List;

public interface CatalogRepository {
    enum Result {
        SAVED, INVALID, DUPLICATE, ARCHIVED, STALE
    }

    interface Observer {
        void items(List<CatalogItem> items);

        void suggestions(List<Suggestion> suggestions);

        void failed(Callback.Failure error);
    }

    Subscription observe(Observer observer);

    Subscription observeActive(Callback<List<CatalogItem>> callback);

    void save(CatalogItem original, CatalogItem.Group group, String name, boolean active,
            Suggestion source, Callback<Result> callback);
}