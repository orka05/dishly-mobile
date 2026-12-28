package com.dishly.ui.report;

import com.dishly.R;
import com.dishly.domain.model.Report;

final class ReportLabels {
    private ReportLabels() {}

    static int title(Report.Type type) {
        switch (type) {
            case RECIPE: return R.string.report_recipe;
            case COMMENT: return R.string.report_comment;
            case PROFILE_PHOTO: return R.string.report_avatar;
            default: return R.string.report_photo;
        }
    }

    static int type(Report.Type type) {
        switch (type) {
            case RECIPE: return R.string.report_recipe_type;
            case COMMENT: return R.string.report_comment_type;
            case PROFILE_PHOTO: return R.string.report_avatar_type;
            case RECIPE_PHOTO: return R.string.report_cover_type;
            case COMMENT_PHOTO: return R.string.report_attachment_type;
            default: throw new IllegalArgumentException();
        }
    }

    static int status(Report.Status status) {
        switch (status) {
            case NEW: return R.string.report_new;
            case ACCEPTED: return R.string.report_accepted;
            case REJECTED: return R.string.report_rejected;
            case WITHDRAWN: return R.string.report_withdrawn;
            default: throw new IllegalArgumentException();
        }
    }

    static int reason(Report.Reason reason) {
        switch (reason) {
            case MISLEADING: return R.string.report_misleading;
            case DANGEROUS: return R.string.report_dangerous;
            case DUPLICATE: return R.string.report_duplicate_reason;
            case SPAM: return R.string.report_spam;
            case INAPPROPRIATE: return R.string.report_inappropriate;
            case OFFENSIVE: return R.string.report_offensive;
            case HARASSMENT: return R.string.report_harassment;
            case HATE: return R.string.report_hate;
            case UNRELATED: return R.string.report_unrelated;
            case COPYRIGHT: return R.string.report_copyright;
            case OTHER: return R.string.report_other;
            default: throw new IllegalArgumentException();
        }
    }
}
