package com.greenloop.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    @DisplayName("同一密码与同一盐产生相同哈希")
    void hash_sameSalt_isDeterministic() {
        String salt = hasher.newSalt();
        assertEquals(hasher.hash("Passw0rd2026", salt), hasher.hash("Passw0rd2026", salt));
    }

    @Test
    @DisplayName("不同盐使同一密码产生不同哈希")
    void hash_differentSalt_differs() {
        assertNotEquals(hasher.hash("Passw0rd2026", hasher.newSalt()),
                hasher.hash("Passw0rd2026", hasher.newSalt()));
    }

    @Test
    @DisplayName("只有正确密码能通过校验")
    void matches_onlyCorrectPassword() {
        String salt = hasher.newSalt();
        String hash = hasher.hash("Passw0rd2026", salt);
        assertTrue(hasher.matches("Passw0rd2026", salt, hash));
        assertFalse(hasher.matches("passw0rd2026", salt, hash));
        assertFalse(hasher.matches("Passw0rd202", salt, hash));
    }

    @Test
    @DisplayName("哈希结果不包含明文，且长度为 64 位十六进制")
    void hash_neverContainsPlaintext() {
        String hash = hasher.hash("Passw0rd2026", hasher.newSalt());
        assertFalse(hash.contains("Passw0rd2026"));
        assertEquals(64, hash.length());
    }
}
