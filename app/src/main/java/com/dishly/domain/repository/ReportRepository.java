package com.dishly.domain.repository;

import com.dishly.domain.model.Report;
import java.util.List;

public interface ReportRepository {
    Subscription observe(Callback<List<Report>> callback);
    Subscription avatar(String uid, Callback<byte[]> callback);
    void publishExistingAvatar();
    void submit(Report.Target target, Report.Reason reason, String details, Callback<Boolean> created);
    void withdraw(String id, Callback<Boolean> withdrawn);
}
