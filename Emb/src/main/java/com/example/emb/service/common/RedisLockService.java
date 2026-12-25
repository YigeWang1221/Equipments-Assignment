package com.example.emb.service.common;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.UUID;

/**
 * Distributed lock on Redis.
 *
 * <p>Acquire: {@code SET key token NX PX ttl}, so only one holder wins and a crashed holder's lock
 * expires on its own. Release: a Lua compare-and-delete, so a client can only release a lock it still
 * owns (never one that expired and was taken by someone else).</p>
 *
 * <p>Replaces the former in-process {@code ReentrantReadWriteLock} for group homework editing, which
 * was one lock for the whole JVM (every group blocked every other group) and could not coordinate
 * more than one server instance.</p>
 */
@Service
public class RedisLockService {

    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final StringRedisTemplate redisTemplate;

    public RedisLockService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * Tries once to acquire the lock.
     *
     * @return an owner token to pass to {@link #unlock}, or {@code null} if another client holds the lock
     */
    public String tryLock(String key, Duration ttl) {
        String token = UUID.randomUUID().toString();
        Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, token, ttl);
        return Boolean.TRUE.equals(acquired) ? token : null;
    }

    /** Releases the lock only if {@code token} still owns it. Returns whether a lock was released. */
    public boolean unlock(String key, String token) {
        if (token == null) {
            return false;
        }
        Long released = redisTemplate.execute(RELEASE_SCRIPT, Collections.singletonList(key), token);
        return released != null && released > 0;
    }

    /** Lock key for editing one group homework document. */
    public static String groupWorkKey(int workId) {
        return "emb:lock:group-work:" + workId;
    }
}
