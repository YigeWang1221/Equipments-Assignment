package com.example.emb.service.common;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisLockServiceTest {

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOps;
    private RedisLockService lockService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        lockService = new RedisLockService(redisTemplate);
    }

    @Test
    void tryLockReturnsTokenWhenKeyIsFree() {
        when(valueOps.setIfAbsent(eq("k"), anyString(), eq(Duration.ofSeconds(30)))).thenReturn(true);

        assertNotNull(lockService.tryLock("k", Duration.ofSeconds(30)));
    }

    @Test
    void tryLockReturnsNullWhenAnotherClientHoldsTheLock() {
        when(valueOps.setIfAbsent(eq("k"), anyString(), any(Duration.class))).thenReturn(false);

        assertNull(lockService.tryLock("k", Duration.ofSeconds(30)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void unlockDeletesOnlyForTheOwnerToken() {
        when(redisTemplate.execute(any(RedisScript.class), eq(Collections.singletonList("k")), eq("token-1")))
                .thenReturn(1L);

        assertTrue(lockService.unlock("k", "token-1"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void unlockReportsFalseWhenTheLockIsNotOwned() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(0L);

        assertFalse(lockService.unlock("k", "someone-else"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void unlockWithoutTokenDoesNotTouchRedis() {
        assertFalse(lockService.unlock("k", null));
        verify(redisTemplate, never()).execute(any(RedisScript.class), anyList(), any());
    }

    @Test
    void groupWorkKeyIsScopedToOneHomework() {
        assertEquals("emb:lock:group-work:42", RedisLockService.groupWorkKey(42));
    }
}
