package com.dishly.domain.repository;

import com.dishly.domain.model.CatalogItem;
import com.dishly.domain.model.CategoryRequest;
import com.dishly.domain.repository.CatalogRepository.Result;

import java.util.List;

public interface CategoryRequestRepository {
    Subscription observe(boolean admin, Callback<List<CategoryRequest>> callback);
    void submit(String ingredientId, String name, String detail, Callback<Result> callback);
    void categories(Callback<List<CatalogItem>> callback);
    void reject(CategoryRequest request, Callback<Result> callback);
    void suggestExisting(CategoryRequest request, CatalogItem category, Callback<Result> callback);
}
