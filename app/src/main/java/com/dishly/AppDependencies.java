package com.dishly;

import android.content.Context;
import com.dishly.data.repository.AuthRepositoryImpl;
import com.dishly.data.repository.CatalogRepositoryImpl;
import com.dishly.data.repository.ProfileRepositoryImpl;
import com.dishly.data.repository.HomeRepositoryImpl;
import com.dishly.domain.repository.HomeRepository;
import com.dishly.data.repository.RecipeRepositoryImpl;
import com.dishly.domain.repository.AuthRepository;
import com.dishly.domain.repository.CatalogRepository;
import com.dishly.domain.repository.ProfileRepository;
import com.dishly.domain.repository.RecipeRepository;

public final class AppDependencies {
    private AppDependencies() {}

    public static AuthRepository auth() { return new AuthRepositoryImpl(); }
    public static CatalogRepository catalog() { return new CatalogRepositoryImpl(); }
    public static ProfileRepository profile() { return new ProfileRepositoryImpl(); }
    public static HomeRepository home(Context context) { return new HomeRepositoryImpl(context); }
    public static RecipeRepository recipe(Context context, String recipeId) {
        return new RecipeRepositoryImpl(context.getApplicationContext(), recipeId);
    }
}