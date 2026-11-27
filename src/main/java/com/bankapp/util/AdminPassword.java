package com.bankapp.util;

import java.io.Console;
import java.util.Arrays;

public final class AdminPassword {
    private AdminPassword() {}

    public static void main(String[] args) {
        Console terminal = System.console();
        if (terminal == null) {
            throw new IllegalStateException("Run this command from a terminal.");
        }
        char[] password = terminal.readPassword("Administrator password (10–128 characters): ");
        if (password == null) return;
        try {
            String entered = new String(password);
            if (entered.isBlank() || password.length < 10 || password.length > 128) {
                throw new IllegalArgumentException("Enter 10–128 characters.");
            }
            System.out.println(Passwords.hash(entered));
        } finally {
            Arrays.fill(password, '\0');
        }
    }
}
