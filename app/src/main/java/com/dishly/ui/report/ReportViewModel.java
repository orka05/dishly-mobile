package com.dishly.ui.report;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.dishly.AppDependencies;
import com.dishly.R;
import com.dishly.domain.model.Report;

public final class ReportViewModel extends ViewModel {
    final MutableLiveData<Integer> result = new MutableLiveData<>();
    boolean busy;

    void submit(Report.Target target, Report.Reason reason, String details) {
        if (busy) return;
        busy = true;
        AppDependencies.reports().submit(target, reason, details, (created, error) -> {
            busy = false;
            result.setValue(error != null ? R.string.report_failed :
                    created ? R.string.report_success : R.string.report_duplicate);
        });
    }
}
