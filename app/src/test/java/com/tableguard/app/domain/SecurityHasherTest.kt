package com.tableguard.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityHasherTest {

    @Test
    fun `hashing same password twice produces unique salts and hashes`() {
        val first = SecurityHasher.hashPassword("4829")
        val second = SecurityHasher.hashPassword("4829")

        assertNotEquals(first.salt, second.salt)
        assertNotEquals(first.hash, second.hash)
        assertTrue(SecurityHasher.verifyPassword("4829", first.hash, first.salt))
        assertTrue(SecurityHasher.verifyPassword("4829", second.hash, second.salt))
    }

    @Test
    fun `valid alphanumeric password verifies and wrong passwords fail`() {
        val hashed = SecurityHasher.hashPassword("BroPass99")

        assertTrue(SecurityHasher.verifyPassword("BroPass99", hashed.hash, hashed.salt))
        assertFalse(SecurityHasher.verifyPassword("bropass99", hashed.hash, hashed.salt))
        assertFalse(SecurityHasher.verifyPassword("BroPass98", hashed.hash, hashed.salt))
        assertFalse(SecurityHasher.verifyPassword("BroPass99 ", hashed.hash, hashed.salt))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `hashPassword rejects empty password`() {
        SecurityHasher.hashPassword("")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `hashPassword rejects whitespace-only password`() {
        SecurityHasher.hashPassword("   ")
    }

    @Test
    fun `verifyPassword handles empty or malformed inputs safely`() {
        val hashed = SecurityHasher.hashPassword("1234")

        assertFalse(SecurityHasher.verifyPassword("", hashed.hash, hashed.salt))
        assertFalse(SecurityHasher.verifyPassword("1234", "", hashed.salt))
        assertFalse(SecurityHasher.verifyPassword("1234", hashed.hash, ""))
        assertFalse(SecurityHasher.verifyPassword("1234", "!!!not-base64!!!", hashed.salt))
        assertFalse(SecurityHasher.verifyPassword("1234", hashed.hash, "!!!not-base64!!!"))
    }
}
