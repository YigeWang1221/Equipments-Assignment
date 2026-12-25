package com.example.emb.borrow;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.emb.entity.Browtable;
import com.example.emb.mapper.BrowtableMapper;
import com.example.emb.service.common.RedisLockService;
import com.example.emb.websocket.RealtimeEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BorrowSchedulerTest {

    private RedisLockService redisLockService;
    private BrowtableMapper browtableMapper;
    private RealtimeEventPublisher eventPublisher;
    private BorrowScheduler scheduler;

    @BeforeEach
    void setUp() {
        redisLockService = mock(RedisLockService.class);
        browtableMapper = mock(BrowtableMapper.class);
        eventPublisher = mock(RealtimeEventPublisher.class);
        scheduler = new BorrowScheduler(redisLockService, browtableMapper, eventPublisher, 48, 14);
    }

    @Test
    void expireStalePendingRequestsAcquiresLockTransitionsAndReleasesLock() {
        when(redisLockService.tryLock(eq(BorrowScheduler.LOCK_KEY_EXPIRE), any(Duration.class)))
                .thenReturn("lock-token-1");
        Browtable stale = new Browtable().setId(11).setMId(5).setStuId(100L).setBroNum(1).setIsReturned(0);
        when(browtableMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(stale));
        when(browtableMapper.transitionStatusAtomically(11, 0, 5)).thenReturn(1);

        int count = scheduler.expireStalePendingRequests();

        assertEquals(1, count);
        verify(browtableMapper).transitionStatusAtomically(11, 0, 5);
        verify(eventPublisher).publishBorrowEvent(eq("BORROW_EXPIRED"), eq(11), eq("EXPIRED"), anyMap());
        verify(redisLockService).unlock(BorrowScheduler.LOCK_KEY_EXPIRE, "lock-token-1");
    }

    @Test
    void expireStalePendingRequestsSkipsWhenLockHeldByAnotherNode() {
        when(redisLockService.tryLock(eq(BorrowScheduler.LOCK_KEY_EXPIRE), any(Duration.class)))
                .thenReturn(null);

        int count = scheduler.expireStalePendingRequests();

        assertEquals(0, count);
        verify(browtableMapper, never()).selectList(any());
        verify(browtableMapper, never()).transitionStatusAtomically(anyInt(), anyInt(), anyInt());
        verify(redisLockService, never()).unlock(any(), any());
    }

    @Test
    void markOverdueBorrowsTransitionsApprovedToOverdueAndReleasesLock() {
        when(redisLockService.tryLock(eq(BorrowScheduler.LOCK_KEY_OVERDUE), any(Duration.class)))
                .thenReturn("lock-token-2");
        Browtable active = new Browtable().setId(22).setMId(7).setStuId(200L).setBroNum(2).setIsReturned(1);
        when(browtableMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(active));
        when(browtableMapper.transitionStatusAtomically(22, 1, 6)).thenReturn(1);

        int count = scheduler.markOverdueBorrows();

        assertEquals(1, count);
        verify(browtableMapper).transitionStatusAtomically(22, 1, 6);
        verify(eventPublisher).publishBorrowEvent(eq("BORROW_OVERDUE"), eq(22), eq("OVERDUE"), anyMap());
        verify(redisLockService).unlock(BorrowScheduler.LOCK_KEY_OVERDUE, "lock-token-2");
    }

    @Test
    void schedulerAlwaysReleasesLockEvenWhenMapperThrows() {
        when(redisLockService.tryLock(eq(BorrowScheduler.LOCK_KEY_OVERDUE), any(Duration.class)))
                .thenReturn("lock-token-err");
        when(browtableMapper.selectList(any(QueryWrapper.class)))
                .thenThrow(new RuntimeException("DB unavailable"));

        assertThrows(RuntimeException.class, () -> scheduler.markOverdueBorrows());

        verify(redisLockService).unlock(BorrowScheduler.LOCK_KEY_OVERDUE, "lock-token-err");
    }
}
