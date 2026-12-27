package com.dishly.auth.data;

import java.util.Locale;

public final class AccountInput {
    private AccountInput() {
    }

    public static boolean validName(String name) {
        return name.matches("[a-zA-Z0-9._]{3,30}") && !name.matches("__.*__");
    }

    public static String key(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean validPassword(String password) {
        return password.length() >= 8 && password.length() <= 72
                && password.matches("(?=.*[a-zA-Z])(?=.*[0-9]).*");
    }
}