package com.example.emb.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Redis-backed {@link TokenStore} supporting instant single-token and user-wide revocation.
 *
 * <p>Stores individual tokens under {@code emb:auth:token:<jti>} with a TTL matching the JWT
 * expiration, and tracks active token IDs per user in the Redis Set
 * {@code emb:auth:user-tokens:<userId>}.</p>
 */
@Component
@ConditionalOnProperty(name = "app.auth.token-store", havingValue = "redis", matchIfMissing = true)
public class RedisTokenStore implements TokenStore {

    public static final String TOKEN_KEY_PREFIX = "emb:auth:token:";
    public static final String USER_TOKENS_KEY_PREFIX = "emb:auth:user-tokens:";

    private final StringRedisTemplate redisTemplate;

    public RedisTokenStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void storeToken(String jti, String userId, Role role, Duration ttl) {
        if (jti == null || jti.isBlank() || userId == null || userId.isBlank() || role == null) {
            throw new IllegalArgumentException("jti, userId, and role must not be null or blank");
        }
        String value = userId + ":" + role.name();
        redisTemplate.opsForValue().set(tokenKey(jti), value, ttl);
        String userKey = userTokensKey(userId);
        redisTemplate.opsForSet().add(userKey, jti);
        redisTemplate.expire(userKey, ttl);
    }

    @Override
    public boolean isTokenActive(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        return Boolean.TRUE.equals(redisTemplate.hasKey(tokenKey(jti)));
    }

    @Override
    public void revokeToken(String jti) {
        if (jti == null || jti.isBlank()) {
            return;
        }
        String key = tokenKey(jti);
        String value = redisTemplate.opsForValue().get(key);
        redisTemplate.delete(key);
        if (value != null) {
            int sep = value.lastIndexOf(':');
            if (sep > 0) {
                String userId = value.substring(0, sep);
                redisTemplate.opsForSet().remove(userTokensKey(userId), jti);
            }
        }
    }

    @Override
    public void revokeAllForUser(String userId) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        String userKey = userTokensKey(userId);
        Set<String> jtis = redisTemplate.opsForSet().members(userKey);
        if (jtis != null && !jtis.isEmpty()) {
            List<String> keys = jtis.stream()
                    .map(RedisTokenStore::tokenKey)
                    .collect(Collectors.toList());
            redisTemplate.delete(keys);
        }
        redisTemplate.delete(userKey);
    }

    public static String tokenKey(String jti) {
        return TOKEN_KEY_PREFIX + jti;
    }

    public static String userTokensKey(String userId) {
        return USER_TOKENS_KEY_PREFIX + userId;
    }
}
