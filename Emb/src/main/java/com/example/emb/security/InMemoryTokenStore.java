package com.example.emb.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory {@link TokenStore} for local development and tests without Redis.
 */
@Component
@ConditionalOnProperty(name = "app.auth.token-store", havingValue = "memory")
public class InMemoryTokenStore implements TokenStore {

    private record TokenEntry(String userId, Role role, Instant expiresAt) {
    }

    private final ConcurrentHashMap<String, TokenEntry> tokens = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Set<String>> userTokens = new ConcurrentHashMap<>();
    private final Clock clock;

    public InMemoryTokenStore() {
        this(Clock.systemUTC());
    }

    public InMemoryTokenStore(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void storeToken(String jti, String userId, Role role, Duration ttl) {
        if (jti == null || jti.isBlank() || userId == null || userId.isBlank() || role == null) {
            throw new IllegalArgumentException("jti, userId, and role must not be null or blank");
        }
        Instant expiresAt = clock.instant().plus(ttl);
        tokens.put(jti, new TokenEntry(userId, role, expiresAt));
        userTokens.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(jti);
    }

    @Override
    public boolean isTokenActive(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        TokenEntry entry = tokens.get(jti);
        if (entry == null) {
            return false;
        }
        if (!entry.expiresAt().isAfter(clock.instant())) {
            revokeToken(jti);
            return false;
        }
        return true;
    }

    @Override
    public void revokeToken(String jti) {
        if (jti == null || jti.isBlank()) {
            return;
        }
        TokenEntry removed = tokens.remove(jti);
        if (removed != null) {
            Set<String> set = userTokens.get(removed.userId());
            if (set != null) {
                set.remove(jti);
            }
        }
    }

    @Override
    public void revokeAllForUser(String userId) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        Set<String> jtis = userTokens.remove(userId);
        if (jtis != null) {
            for (String jti : jtis) {
                tokens.remove(jti);
            }
        }
    }
}
