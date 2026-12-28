package com.dishly.ui.report;

import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.dishly.AppDependencies;
import com.dishly.R;
import com.dishly.domain.model.Report;
import com.dishly.domain.model.ReportReview;
import com.dishly.domain.repository.ModerationRepository;
import com.dishly.domain.repository.Subscription;
import com.dishly.ui.common.AdminAccess;
import java.util.List;

public final class ManageReportsViewModel extends ViewModel {
    final AdminAccess access;
    private final ModerationRepository repository;

    public ManageReportsViewModel() {
        this(new AdminAccess(AppDependencies.auth()), AppDependencies.moderation());
    }

    ManageReportsViewModel(AdminAccess access, ModerationRepository repository) {
        this.access = access;
        this.repository = repository;
    }

    List<ReportReview> rows;
    private Subscription subscription;
    private int generation;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = () -> {
        if (rows == null) {
            failed = true;
            refresh();
        }
    };
    final MutableLiveData<Integer> changes = new MutableLiveData<>();
    final MutableLiveData<Integer> notice = new MutableLiveData<>();
    ReportReview selected;
    ReportReview.Content content;
    boolean processed, failed, previewFailed, saving;
    private int previewRequest;

    void start() {
        if (subscription != null || access.getValue() != AdminAccess.State.ALLOWED) return;
        int request = ++generation;
        failed = false;
        refresh();
        handler.postDelayed(timeout, 10000);
        subscription = repository.observe((reviews, error) -> {
            if (request != generation) return;
            handler.removeCallbacks(timeout);
            failed = error != null;
            rows = reviews;
            if (selected != null && !stillListed(selected)) {
                if (!saving && !failed) notice.setValue(R.string.report_changed);
                clearSelection();
            }
            refresh();
        });
    }

    private boolean stillListed(ReportReview item) {
        if (rows == null) return false;
        for (ReportReview row : rows)
            if (row.report.id.equals(item.report.id) && row.report.status == item.report.status)
                return true;
        return false;
    }

    void stop() {
        generation++;
        handler.removeCallbacks(timeout);
        if (subscription != null) subscription.remove();
        subscription = null;
        rows = null;
        failed = false;
        clearSelection();
        refresh();
    }

    void select(ReportReview item) {
        clearSelection();
        selected = item;
        refresh();
        if (item == null) return;
        int request = previewRequest;
        repository.inspect(item, (value, error) -> {
            if (request != previewRequest) return;
            content = value;
            previewFailed = error != null;
            refresh();
        });
    }

    private void clearSelection() {
        previewRequest++;
        selected = null;
        content = null;
        previewFailed = false;
    }

    void decide(ReportReview item, String rejection, boolean remove) {
        if (saving || item != selected || item.report.status != Report.Status.NEW
                || access.getValue() != AdminAccess.State.ALLOWED) return;
        saving = true;
        refresh();
        repository.decide(item, rejection, remove, (result, error) -> {
            saving = false;
            if (access.getValue() != AdminAccess.State.ALLOWED) return;
            if (error != null) notice.setValue(R.string.report_failed);
            else if (result == ModerationRepository.Result.CHANGED) {
                notice.setValue(R.string.mod_changed);
                if (selected == item) select(item);
            } else {
                notice.setValue(result == ModerationRepository.Result.SAVED
                        ? R.string.mod_saved : R.string.report_changed);
                if (selected == item) clearSelection();
            }
            refresh();
        });
    }

    private void refresh() { changes.setValue(generation); }

    @Override protected void onCleared() { stop(); }
}
