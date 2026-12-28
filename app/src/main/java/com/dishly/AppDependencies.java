package com.dishly;

import android.content.Context;
import com.dishly.data.repository.AuthRepositoryImpl;
import com.dishly.data.repository.CatalogRepositoryImpl;
import com.dishly.data.repository.RecipeRepositoryImpl;
import com.dishly.domain.repository.AuthRepository;
import com.dishly.domain.repository.CatalogRepository;
import com.dishly.domain.repository.RecipeRepository;

public final class AppDependencies {
    private AppDependencies() {}

    public static AuthRepository auth() { return new AuthRepositoryImpl(); }
    public static CatalogRepository catalog() { return new CatalogRepositoryImpl(); }
    public static RecipeRepository recipe(Context context) {
        return new RecipeRepositoryImpl(context.getApplicationContext());
    }
}