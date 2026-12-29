package com.dishly;

import android.content.Context;
import com.dishly.data.repository.CategoryRequestRepositoryImpl;
import com.dishly.domain.repository.CategoryRequestRepository;
import com.dishly.data.repository.ModerationRepositoryImpl;
import com.dishly.domain.repository.ModerationRepository;
import com.dishly.data.repository.ReportRepositoryImpl;
import com.dishly.domain.repository.ReportRepository;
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

    public static ModerationRepository moderation() { return new ModerationRepositoryImpl(); }
    public static ReportRepository reports() { return new ReportRepositoryImpl(); }
    public static AuthRepository auth() { return new AuthRepositoryImpl(); }
    public static CategoryRequestRepository categoryRequests() {
        return new CategoryRequestRepositoryImpl();
    }
    public static CatalogRepository catalog() { return new CatalogRepositoryImpl(); }
    public static ProfileRepository profile() { return new ProfileRepositoryImpl(); }
    public static HomeRepository home(Context context) { return new HomeRepositoryImpl(context); }
    public static RecipeRepository recipe(Context context, String recipeId) {
        return new RecipeRepositoryImpl(context.getApplicationContext(), recipeId);
    }
}