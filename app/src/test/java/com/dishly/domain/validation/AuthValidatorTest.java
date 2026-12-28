package com.dishly.domain.validation;

import org.junit.Test;

import static org.junit.Assert.*;

public class AuthValidatorTest {
    @Test
    public void namesAreCaseInsensitiveAndSafeDocumentIds() {
        assertEquals("ana.3_", AuthValidator.key(" Ana.3_ "));
        assertTrue(AuthValidator.validName("Ana"));
        assertFalse(AuthValidator.validName("ab"));
        assertFalse(AuthValidator.validName("a/b"));
        assertFalse(AuthValidator.validName("__reserved__"));
        assertFalse(AuthValidator.validName("1234567890123456789012345678901"));
    }

    @Test
    public void passwordRequiresLengthLetterAndDigit() {
        assertTrue(AuthValidator.validPassword("abcd1234"));
        assertFalse(AuthValidator.validPassword("abc1234"));
        assertFalse(AuthValidator.validPassword("abcdefgh"));
        assertFalse(AuthValidator.validPassword("12345678"));
        assertFalse(AuthValidator.validPassword(new String(new char[72]).replace('\0', 'a') + "1"));
    }
}