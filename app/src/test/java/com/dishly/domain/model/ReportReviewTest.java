package com.dishly.domain.model;

import org.junit.Test;

import static org.junit.Assert.*;

public class ReportReviewTest {
    private static ReportReview review(Report.Type type, String comment) {
        Report.Target target = new Report.Target(type, "alice", comment, "", new byte[]{1, 2});
        Report report = new Report("r", "", type, Report.Reason.SPAM,
                Report.Status.NEW, null, null);
        return new ReportReview(report, "bob", "", target.key(), target.owner,
                comment, null, false);
    }

    @Test public void replacementPhotoCannotMatchOriginalReport() {
        ReportReview avatar = review(Report.Type.PROFILE_PHOTO, "");
        assertTrue(avatar.matchesPhoto(new byte[]{1, 2}));
        assertFalse(avatar.matchesPhoto(new byte[]{2, 1}));
        assertFalse(avatar.matchesPhoto(null));
        assertEquals("avatar-alice", avatar.removalKey());
    }

    @Test public void commentAndAttachmentUseSameModerationDocumentButDifferentTargets() {
        ReportReview comment = review(Report.Type.COMMENT, "abc");
        ReportReview attachment = review(Report.Type.COMMENT_PHOTO, "abc");
        assertNotEquals(comment.key, attachment.key);
        assertEquals("comment-abc", attachment.removalKey());
        assertEquals(comment.removalKey(), attachment.removalKey());
        assertTrue(attachment.matchesPhoto(new byte[]{1, 2}));
        assertFalse(attachment.matchesPhoto(new byte[]{3}));
    }

    @Test public void rejectionMustBeNonblankAndWithinLimit() {
        assertFalse(ReportReview.validRejection(null));
        assertFalse(ReportReview.validRejection("  \n "));
        assertTrue(ReportReview.validRejection("a".repeat(500)));
        assertFalse(ReportReview.validRejection("a".repeat(501)));
    }
}
