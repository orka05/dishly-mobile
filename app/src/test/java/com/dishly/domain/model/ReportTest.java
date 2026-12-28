package com.dishly.domain.model;

import com.dishly.domain.model.Report.*;
import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

public class ReportTest {
    @Test public void photoKeyIdentifiesContentAndOwner() {
        byte[] bytes = {97, 98, 99};
        String key = new Target(Type.PROFILE_PHOTO, "a", "", "Alice", bytes).key();
        assertEquals("avatar-a-ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", key);
        assertNotEquals(key, new Target(Type.PROFILE_PHOTO, "b", "", "Bob", bytes).key());
        assertNotEquals(key, new Target(Type.PROFILE_PHOTO, "a", "", "Alice", new byte[]{1}).key());
        assertNotEquals(new Target(Type.COMMENT_PHOTO, "a", "c", "", bytes).key(),
                new Target(Type.COMMENT_PHOTO, "a", "d", "", bytes).key());
    }

    @Test public void reportsAreScopedToRecipeAndKeepExistingKeys() {
        Target first = new Target(Type.COMMENT, "alice", "same", "text", null);
        Target second = new Target("creamy-tomato-pasta", Type.COMMENT, "alice", "same", "text", null);
        assertEquals("comment-same", first.key());
        assertEquals("comment-creamy-tomato-pasta:same", second.key());
        assertEquals("cover-creamy-tomato-pasta-v1", new Target(second.recipeId, Type.RECIPE_PHOTO,
                "", "", "Creamy Tomato Pasta", null).key());
    }

    @Test public void validatesReasonsAndDetails() {
        for (Type type : Type.values()) assertTrue(Arrays.asList(type.reasons()).contains(Reason.OTHER));
        assertFalse(Arrays.asList(Type.COMMENT.reasons()).contains(Reason.DANGEROUS));
        assertFalse(Reason.OTHER.validDetails("  "));
        assertTrue(Reason.SPAM.validDetails(""));
        assertTrue(Reason.OTHER.validDetails("x".repeat(500)));
        assertFalse(Reason.OTHER.validDetails("x".repeat(501)));
    }

    @Test public void onlyPendingReportsCanBeWithdrawn() {
        for (Status status : Status.values()) {
            Report r = new Report("id", "", Type.RECIPE, Reason.SPAM, status, null, null);
            assertEquals(status == Status.NEW, r.canWithdraw());
            assertEquals(status == Status.REJECTED || status == Status.ACCEPTED, r.decided());
        }
    }
}
