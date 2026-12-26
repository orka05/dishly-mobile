package com.example.dishly.catalog.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;

import com.example.dishly.R;
import com.example.dishly.catalog.data.AdminAccess;
import com.example.dishly.catalog.data.CatalogItem;
import com.example.dishly.catalog.data.CatalogItem.Group;
import com.example.dishly.catalog.data.CatalogRepository;
import com.example.dishly.catalog.data.Suggestion;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class CatalogViewModel extends AndroidViewModel implements CatalogRepository.Observer {
    enum Section { TYPES, CATEGORIES, ALLERGENS }
    enum Action { ADD, EDIT, DELETE, RESTORE }

    final AdminAccess access;
    final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private CatalogRepository repository;
    private ListenerRegistration registration;
    private List<CatalogItem> items = Collections.emptyList();
    List<Suggestion> suggestions = Collections.emptyList();

    Section section = Section.TYPES;
    Group filter;
    String search = "";
    boolean deleted;
    boolean descending;
    int page;
    int limit = 8;
    boolean loading = true;
    int failure;

    Action action;
    CatalogItem original;
    Suggestion source;
    Group group;
    String draft;
    boolean saving;
    boolean saved;
    int error;
    boolean choosing;

    public CatalogViewModel(@NonNull Application application) {
        super(application);
        access = new AdminAccess(application);
    }

    void start() {
        if (registration != null) return;
        loading = true;
        failure = 0;
        if (repository == null) repository = new CatalogRepository();
        registration = repository.observe(this);
        notifyUi();
    }

    void stop() {
        if (registration != null) registration.remove();
        registration = null;
    }

    @Override
    protected void onCleared() {
        stop();
    }

    @Override
    public void items(List<CatalogItem> data) {
        loading = false;
        items = data;
        notifyUi();
    }

    @Override
    public void suggestions(List<Suggestion> data) {
        suggestions = data;
        notifyUi();
    }

    @Override
    public void failed(Exception exception) {
        stop();
        loading = false;
        failure = denied(exception) ? R.string.catalog_denied : R.string.catalog_failure;
        notifyUi();
    }

    private static boolean denied(Exception exception) {
        return exception instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) exception).getCode()
                == FirebaseFirestoreException.Code.PERMISSION_DENIED;
    }

    static Section sectionOf(Group group) {
        if (group == Group.INGREDIENT) return Section.CATEGORIES;
        if (group == Group.ALLERGEN) return Section.ALLERGENS;
        return Section.TYPES;
    }

    int count(Section tab) {
        int total = 0;
        for (CatalogItem item : items) {
            if (item.active && sectionOf(item.group) == tab) total++;
        }
        return total;
    }

    List<CatalogItem> filtered() {
        List<CatalogItem> result = new ArrayList<>();
        String query = CatalogItem.normalize(search).toLowerCase(Locale.ROOT);
        for (CatalogItem item : items) {
            if (item.active == deleted || sectionOf(item.group) != section) continue;
            if (filter != null && item.group != filter) continue;
            if (item.name.toLowerCase(Locale.ROOT).contains(query)) result.add(item);
        }
        Collator sort = Collator.getInstance();
        result.sort((a, b) -> descending ? sort.compare(b.name, a.name) : sort.compare(a.name, b.name));
        if (page * limit >= result.size()) page = Math.max(0, (result.size() - 1) / limit);
        return result;
    }

    void select(Section tab) {
        section = tab;
        filter = null;
        search = "";
        page = 0;
        deleted = false;
    }

    void open(Action mode, CatalogItem item, Suggestion suggestion) {
        action = mode;
        original = item;
        source = suggestion;
        error = 0;
        if (item != null) {
            group = item.group;
            draft = item.name;
        } else if (source != null) {
            group = source.group;
            draft = source.name;
        } else {
            draft = "";
            if (section == Section.TYPES) group = filter == null ? Group.MEAL : filter;
            else group = section == Section.CATEGORIES ? Group.INGREDIENT : Group.ALLERGEN;
        }
        notifyUi();
    }

    void submit() {
        if (saving || action == null || access.getValue() != AdminAccess.State.ALLOWED) return;
        if (!CatalogItem.validName(CatalogItem.normalize(draft))) {
            error = R.string.catalog_invalid;
            notifyUi();
            return;
        }
        saving = true;
        error = 0;
        notifyUi();
        repository.save(original, group, draft, action != Action.DELETE, source)
                .addOnCompleteListener(task -> {
                    saving = false;
                    if (!task.isSuccessful()) {
                        error = denied(task.getException()) ? R.string.catalog_denied
                                : R.string.catalog_write_error;
                    } else {
                        switch (task.getResult()) {
                            case INVALID: error = R.string.catalog_invalid; break;
                            case STALE: error = R.string.catalog_stale; break;
                            case DUPLICATE: error = R.string.catalog_duplicate; break;
                            case ARCHIVED: error = R.string.catalog_archived; break;
                            case SAVED:
                                if (action == Action.ADD) select(sectionOf(group));
                                action = null;
                                saved = true;
                                break;
                        }
                    }
                    notifyUi();
                });
    }

    private void notifyUi() {
        changes.setValue(changes.getValue() + 1);
    }
}
