package com.dishly.ui.report;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import com.dishly.AppDependencies;
import com.dishly.R;
import com.dishly.domain.model.Report;
import com.dishly.domain.repository.ReportRepository;
import com.dishly.domain.repository.Subscription;

import java.util.List;

public final class MyReportsViewModel extends AndroidViewModel {
    private final ReportRepository repository = AppDependencies.reports();
    private final SharedPreferences seen;
    private Subscription subscription;
    private boolean signedIn;
    final MutableLiveData<List<Report>> rows = new MutableLiveData<>();
    final MutableLiveData<Boolean> failed = new MutableLiveData<>(false);
    public final MutableLiveData<String> notifications = new MutableLiveData<>();

    public MyReportsViewModel(Application app) {
        super(app);
        seen = app.getSharedPreferences("report_decisions", Context.MODE_PRIVATE);
    }

    public void setSignedIn(boolean active) {
        if (signedIn == active) return;
        signedIn = active;
        if (active) {
            repository.publishExistingAvatar();
            retry();
        } else {
            stop();
            notifications.setValue(null);
            rows.setValue(null);
            failed.setValue(false);
        }
    }

    void retry() {
        if (!signedIn) return;
        stop();
        failed.setValue(false);
        subscription = repository.observe((list, error) -> {
            if (!signedIn) return;
            rows.setValue(list);
            failed.setValue(error != null);
            if (list == null) return;
            Context context = getApplication();
            int count = 0;
            String message = null;
            SharedPreferences.Editor changes = seen.edit();
            for (Report report : list) {
                if (!report.decided() || seen.contains(report.id)) continue;
                changes.putBoolean(report.id, true);
                count++;
                message = context.getString(R.string.report_decision,
                        context.getString(R.string.my_reports),
                        context.getString(ReportLabels.type(report.type)),
                        context.getString(ReportLabels.status(report.status)));
            }
            if (count > 0) {
                changes.apply();
                notifications.setValue(count == 1 ? message :
                        context.getString(R.string.report_updates));
            }
        });
    }

    void withdraw(String id) {
        repository.withdraw(id, (ok, error) -> {
            if (!signedIn) return;
            if (error != null || !ok) notifications.setValue(getApplication().getString(
                    error != null ? R.string.report_failed : R.string.report_changed));
        });
    }

    private void stop() {
        if (subscription != null) subscription.remove();
        subscription = null;
    }

    @Override protected void onCleared() { stop(); }
}
