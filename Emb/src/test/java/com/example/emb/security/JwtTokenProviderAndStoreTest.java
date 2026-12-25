package com.example.emb.security;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtTokenProviderAndStoreTest {

    private static final String TEST_SECRET =
            "test-jwt-secret-key-at-least-32-bytes-long-for-hs256-signing";

    @Test
    void jwtTokenProviderCreatesAndParsesValidToken() {
        JwtTokenProvider provider = new JwtTokenProvider(TEST_SECRET, 3600);

        String token = provider.createToken("teacher01", Role.TEACHER, "jti-123");
        JwtClaims claims = provider.parseToken(token);

        assertEquals("teacher01", claims.userId());
        assertEquals(Role.TEACHER, claims.role());
        assertEquals("ROLE_TEACHER", claims.role().authority());
        assertEquals("jti-123", claims.jti());
        assertNotNull(claims.issuedAt());
        assertNotNull(claims.expiresAt());
        assertTrue(provider.isValid(token));
    }

    @Test
    void jwtTokenProviderRejectsTamperedOrWrongKeyToken() {
        JwtTokenProvider issuer = new JwtTokenProvider(TEST_SECRET, 3600);
        JwtTokenProvider other = new JwtTokenProvider(
                "another-completely-different-secret-key-32-bytes-plus", 3600);

        String token = issuer.createToken("admin", Role.ADMIN);

        assertFalse(other.isValid(token));
        assertThrows(JwtException.class, () -> other.parseToken(token));
    }

    @Test
    void jwtTokenProviderRejectsExpiredToken() {
        JwtTokenProvider expiredProvider = new JwtTokenProvider(TEST_SECRET, -10);

        String token = expiredProvider.createToken("stu1", Role.STUDENT);

        assertFalse(expiredProvider.isValid(token));
        assertThrows(JwtException.class, () -> expiredProvider.parseToken(token));
    }

    @Test
    @SuppressWarnings("unchecked")
    void redisTokenStoreSupportsInstantSingleAndUserWideRevocation() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        SetOperations<String, String> setOps = mock(SetOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(redisTemplate.opsForSet()).thenReturn(setOps);

        RedisTokenStore store = new RedisTokenStore(redisTemplate);
        Duration ttl = Duration.ofHours(1);

        store.storeToken("jti-1", "user-42", Role.STUDENT, ttl);

        verify(valueOps).set("emb:auth:token:jti-1", "user-42:STUDENT", ttl);
        verify(setOps).add("emb:auth:user-tokens:user-42", "jti-1");
        verify(redisTemplate).expire("emb:auth:user-tokens:user-42", ttl);

        when(redisTemplate.hasKey("emb:auth:token:jti-1")).thenReturn(true);
        assertTrue(store.isTokenActive("jti-1"));

        // Single-token revocation
        when(valueOps.get("emb:auth:token:jti-1")).thenReturn("user-42:STUDENT");
        store.revokeToken("jti-1");
        verify(redisTemplate).delete("emb:auth:token:jti-1");
        verify(setOps).remove("emb:auth:user-tokens:user-42", "jti-1");

        when(redisTemplate.hasKey("emb:auth:token:jti-1")).thenReturn(false);
        assertFalse(store.isTokenActive("jti-1"));

        // User-wide revocation
        when(setOps.members("emb:auth:user-tokens:user-42")).thenReturn(Set.of("jti-a", "jti-b"));
        store.revokeAllForUser("user-42");

        verify(redisTemplate).delete(argThat((Collection<String> keys) ->
                keys != null && keys.size() == 2
                        && keys.contains("emb:auth:token:jti-a")
                        && keys.contains("emb:auth:token:jti-b")));
        verify(redisTemplate).delete("emb:auth:user-tokens:user-42");
    }

    @Test
    void inMemoryTokenStoreHandlesExpirySingleRevocationAndUserWideRevocation() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        Clock mutableClock = new Clock() {
            @Override
            public java.time.ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now.get();
            }
        };

        InMemoryTokenStore store = new InMemoryTokenStore(mutableClock);

        store.storeToken("jti-1", "u1", Role.STUDENT, Duration.ofSeconds(60));
        store.storeToken("jti-2", "u1", Role.STUDENT, Duration.ofSeconds(120));
        store.storeToken("jti-3", "u2", Role.TEACHER, Duration.ofSeconds(120));

        assertTrue(store.isTokenActive("jti-1"));
        assertTrue(store.isTokenActive("jti-2"));
        assertTrue(store.isTokenActive("jti-3"));

        // Revoke single token
        store.revokeToken("jti-1");
        assertFalse(store.isTokenActive("jti-1"));
        assertTrue(store.isTokenActive("jti-2"));

        // Revoke all for u1
        store.revokeAllForUser("u1");
        assertFalse(store.isTokenActive("jti-2"));
        assertTrue(store.isTokenActive("jti-3"));

        // Advance clock past u2's TTL
        now.set(now.get().plusSeconds(121));
        assertFalse(store.isTokenActive("jti-3"));
    }
}
