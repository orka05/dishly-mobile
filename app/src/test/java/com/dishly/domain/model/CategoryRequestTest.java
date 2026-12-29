package com.dishly.domain.model;

import com.dishly.domain.model.CategoryRequest.Status;
import org.junit.Test;
import java.util.Date;
import static org.junit.Assert.*;

public final class CategoryRequestTest {
    private CategoryRequest request(Status status) {
        return new CategoryRequest("r", "Žitarice", "", "orzo", "owner", "Ana",
                new Date(1), status, null, null, null);
    }

    @Test public void onlyPendingRequestsForTheSameIngredientAndNameAreDuplicates() {
        CategoryRequest row = request(Status.PENDING);
        assertTrue(row.isDuplicate("orzo", "  žITARICE "));
        assertTrue(row.isDuplicate("orzo", "Z\u030Citarice"));
        assertFalse(row.isDuplicate("quinoa", "Žitarice"));
        assertFalse(row.isDuplicate("orzo", "Semenke"));
        assertFalse(request(Status.REJECTED).isDuplicate("orzo", "Žitarice"));
    }

    @Test public void searchUsesAuthorCategoryAndIngredient() {
        CategoryRequest row = request(Status.PENDING);
        assertTrue(row.matches(" ana ", "Orzo"));
        assertTrue(row.matches("ŽIT", "Orzo"));
        assertTrue(row.matches("ORZ", "Orzo"));
        assertFalse(row.matches("Pasta", "Orzo"));
    }

    @Test public void pendingNotifiesAdministratorsOnly() {
        assertTrue(request(Status.PENDING).notifyUser("other", true));
        assertFalse(request(Status.PENDING).notifyUser("owner", false));
    }

    @Test public void allThreeDecisionsOnlyNotifyTheAuthor() {
        for (Status status : new Status[]{Status.ACCEPTED, Status.REJECTED, Status.RECATEGORIZED}) {
            assertTrue(request(status).notifyUser("owner", false));
            assertFalse(request(status).notifyUser("other", false));
            assertFalse(request(status).notifyUser("other", true));
        }
    }
}
