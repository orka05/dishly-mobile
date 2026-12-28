package com.dishly.data.repository;

import com.dishly.domain.model.Profile;
import org.junit.Test;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class ProfileRepositoryTest {
    @Test public void registrationOnlyNeedsUsername() {
        Profile profile = ProfileRepositoryImpl.map(Collections.singletonMap("username", "ana"));
        assertEquals("A", profile.initial());
        assertEquals("", profile.location);
        assertEquals("", profile.bio);
        assertEquals("", profile.photoUrl);
        assertEquals(0, profile.recipeCount);
    }

    @Test public void readsPublishedProfileFields() {
        Map<String, Object> fields = new HashMap<>();
        fields.put("username", "ana");
        fields.put("location", "Novi Sad");
        fields.put("bio", "Home cook");
        fields.put("recipeCount", 3L);
        fields.put("photoUrl", "https://example.org/photo.jpg");
        Profile profile = ProfileRepositoryImpl.map(fields);
        assertEquals("ana", profile.username);
        assertEquals("Novi Sad", profile.location);
        assertEquals("Home cook", profile.bio);
        assertEquals(3, profile.recipeCount);
        assertEquals("https://example.org/photo.jpg", profile.photoUrl);
    }

    @Test public void missingProfileIsNotAnEmptyAccount() {
        assertNull(ProfileRepositoryImpl.map(null));
        assertNull(ProfileRepositoryImpl.map(Collections.emptyMap()));
    }
}