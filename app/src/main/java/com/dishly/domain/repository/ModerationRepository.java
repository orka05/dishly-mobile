package com.dishly.domain.repository;

import com.dishly.domain.model.ReportReview;
import java.util.List;

public interface ModerationRepository {
    enum Result { SAVED, CLOSED, CHANGED }
    Subscription observe(Callback<List<ReportReview>> callback);
    void inspect(ReportReview review, Callback<ReportReview.Content> callback);
    void decide(ReportReview review, String rejection, boolean remove, Callback<Result> callback);
}
