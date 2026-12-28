package com.dishly.domain.service;

import com.dishly.domain.service.AuthService.Status;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class AuthServiceTest {
    @Test
    public void missingProfileTakesPriorityOverVerification() {
        assertEquals(Status.INCOMPLETE, AuthService.status(null, false));
        assertEquals(Status.INCOMPLETE, AuthService.status(null, true));
    }

    @Test
    public void completeProfileRequiresVerifiedEmail() {
        assertEquals(Status.UNVERIFIED, AuthService.status("Ana", false));
        assertEquals(Status.READY, AuthService.status("Ana", true));
    }
}