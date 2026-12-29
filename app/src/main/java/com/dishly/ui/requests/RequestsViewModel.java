package com.dishly.ui.requests;

import android.app.Application;

import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;

import com.dishly.AppDependencies;
import com.dishly.R;
import com.dishly.domain.model.CatalogItem;
import com.dishly.domain.model.CategoryRequest;
import com.dishly.domain.model.CategoryRequest.Status;
import com.dishly.domain.model.HomeRecipe;
import com.dishly.domain.repository.Callback;
import com.dishly.domain.repository.CatalogRepository.Result;
import com.dishly.domain.repository.CategoryRequestRepository;
import com.dishly.domain.repository.Subscription;
import com.dishly.ui.common.AdminAccess;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class RequestsViewModel extends AndroidViewModel {
    enum Action { NORMAL, REJECT, OTHER }

    final AdminAccess access = new AdminAccess(AppDependencies.auth());
    private final CategoryRequestRepository repository = AppDependencies.categoryRequests();
    private Subscription listener;
    final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    final Map<String, String> names = new HashMap<>();
    final List<String> ingredients;
    List<CategoryRequest> rows = Collections.emptyList();
    boolean review, loading = true, failed, oldest;
    Status filter = Status.PENDING;
    String search = "";

    CategoryRequest selected;
    boolean busy, saved;
    Action action = Action.NORMAL;
    int error;
    List<CatalogItem> alternatives = Collections.emptyList();

    public RequestsViewModel(Application application) {
        super(application);
        for (HomeRecipe recipe : AppDependencies.home(application).recipes())
            names.putAll(recipe.ingredients);
        ingredients = new ArrayList<>(names.keySet());
        Collator collator = Collator.getInstance();
        ingredients.sort((a, b) -> collator.compare(names.get(a), names.get(b)));
    }

    private void changed() { changes.setValue(changes.getValue() + 1); }

    void load() {
        stop();
        loading = true;
        failed = false;
        changed();
        listener = repository.observe(review, (items, failure) -> {
            failed = failure != null;
            loading = false;
            rows = failed ? Collections.emptyList() : items;
            changed();
        });
    }

    void stop() {
        if (listener != null) listener.remove();
        listener = null;
    }

    @Override protected void onCleared() { stop(); }

    List<CategoryRequest> visible() {
        List<CategoryRequest> result = new ArrayList<>();
        for (CategoryRequest row : rows) {
            if ((!review || filter == row.status) && row.matches(search, ingredient(row)))
                result.add(row);
        }
        if (oldest) Collections.reverse(result);
        return result;
    }

    String ingredient(CategoryRequest row) {
        return names.getOrDefault(row.ingredientId, row.ingredientId);
    }

    void edit(CategoryRequest request) {
        selected = request;
        saved = false;
        error = 0;
        action = Action.NORMAL;
        alternatives = Collections.emptyList();
    }

    void submit(String ingredient, String input, String detail) {
        if (busy) return;
        String name = CatalogItem.normalize(input);
        if (selected == null && ingredient == null) {
            error = R.string.request_pick;
        } else if (!CatalogItem.validName(name)) {
            error = R.string.catalog_invalid;
        } else if (selected == null) {
            for (CategoryRequest row : rows) {
                if (row.isDuplicate(ingredient, name)) {
                    error = R.string.request_dup;
                    changed();
                    return;
                }
            }
            begin();
            repository.submit(ingredient, name, detail.trim(), this::complete);
            return;
        } else if (review) {
            begin();
            AppDependencies.catalog().save(null, CatalogItem.Group.INGREDIENT, name, true,
                    selected, this::complete);
            return;
        }
        changed();
    }

    private void begin() {
        busy = true;
        error = 0;
        changed();
    }

    void choose(Action next) {
        if (busy || !review || selected == null) return;
        error = 0;
        action = next;
        if (next == Action.OTHER) {
            begin();
            repository.categories((items, failure) -> {
                busy = false;
                if (failure != null || items.isEmpty()) {
                    error = failure == null ? R.string.request_no_options : R.string.request_failed;
                    action = Action.NORMAL;
                } else {
                    alternatives = items;
                }
                changed();
            });
        } else changed();
    }

    void confirm(int position) {
        if (busy || !review || selected == null) return;
        if (action == Action.REJECT) {
            begin();
            repository.reject(selected, this::complete);
        } else if (action == Action.OTHER && position >= 0 && position < alternatives.size()) {
            begin();
            repository.suggestExisting(selected, alternatives.get(position), this::complete);
        }
    }

    private void complete(Result result, Callback.Failure failure) {
        busy = false;
        saved = result == Result.SAVED;
        if (!saved) {
            if (result == Result.STALE) error = R.string.request_stale;
            else if (result == Result.DUPLICATE) error = R.string.catalog_duplicate;
            else if (result == Result.ARCHIVED) error = R.string.catalog_archived;
            else if (failure == Callback.Failure.DENIED && !review) error = R.string.request_reserved;
            else error = R.string.request_save_error;
        }
        changed();
    }
}
