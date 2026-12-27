package com.dishly.auth.data;

import org.junit.Test;

import static org.junit.Assert.*;

public class AccountInputTest {
    @Test
    public void namesAreCaseInsensitiveAndSafeDocumentIds() {
        assertEquals("ana.3_", AccountInput.key(" Ana.3_ "));
        assertTrue(AccountInput.validName("Ana"));
        assertFalse(AccountInput.validName("ab"));
        assertFalse(AccountInput.validName("a/b"));
        assertFalse(AccountInput.validName("__reserved__"));
        assertFalse(AccountInput.validName("1234567890123456789012345678901"));
    }

    @Test
    public void passwordRequiresLengthLetterAndDigit() {
        assertTrue(AccountInput.validPassword("abcd1234"));
        assertFalse(AccountInput.validPassword("abc1234"));
        assertFalse(AccountInput.validPassword("abcdefgh"));
        assertFalse(AccountInput.validPassword("12345678"));
        assertFalse(AccountInput.validPassword(new String(new char[72]).replace('\0', 'a') + "1"));
    }
}