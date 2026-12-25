package com.example.emb.borrow;

import com.example.emb.entity.Browtable;
import com.example.emb.entity.Mettable;
import com.example.emb.mapper.BrowtableMapper;
import com.example.emb.mapper.MettableMapper;
import com.example.emb.service.common.CacheInvalidator;
import com.example.emb.service.exception.LeftNotEnoughException;
import com.example.emb.websocket.RealtimeEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BorrowStateMachineServiceTest {

    private BrowtableMapper browtableMapper;
    private MettableMapper mettableMapper;
    private CacheInvalidator cacheInvalidator;
    private RealtimeEventPublisher eventPublisher;
    private BorrowStateMachineService service;

    @BeforeEach
    void setUp() {
        browtableMapper = mock(BrowtableMapper.class);
        mettableMapper = mock(MettableMapper.class);
        cacheInvalidator = mock(CacheInvalidator.class);
        eventPublisher = mock(RealtimeEventPublisher.class);
        service = new BorrowStateMachineService(
                browtableMapper, mettableMapper, cacheInvalidator, eventPublisher);
    }

    @Test
    void stateTransitionMatrixEnforcesValidAndInvalidTransitions() {
        assertTrue(BorrowStatus.PENDING.canTransitionTo(BorrowStatus.APPROVED));
        assertTrue(BorrowStatus.PENDING.canTransitionTo(BorrowStatus.REJECTED));
        assertTrue(BorrowStatus.PENDING.canTransitionTo(BorrowStatus.CANCELLED));
        assertTrue(BorrowStatus.PENDING.canTransitionTo(BorrowStatus.EXPIRED));
        assertFalse(BorrowStatus.PENDING.canTransitionTo(BorrowStatus.RETURNED));
        assertFalse(BorrowStatus.PENDING.canTransitionTo(BorrowStatus.OVERDUE));

        assertTrue(BorrowStatus.APPROVED.canTransitionTo(BorrowStatus.RETURNED));
        assertTrue(BorrowStatus.APPROVED.canTransitionTo(BorrowStatus.OVERDUE));
        assertFalse(BorrowStatus.APPROVED.canTransitionTo(BorrowStatus.CANCELLED));

        assertTrue(BorrowStatus.OVERDUE.canTransitionTo(BorrowStatus.RETURNED));
        assertFalse(BorrowStatus.RETURNED.canTransitionTo(BorrowStatus.APPROVED));
        assertFalse(BorrowStatus.REJECTED.canTransitionTo(BorrowStatus.APPROVED));
    }

    @Test
    void submitBorrowInsertsPendingRecordAndPublishesEvent() {
        Mettable equip = new Mettable().setId(10).setName("Oscilloscope").setNumber(5).setUsed(1);
        when(mettableMapper.selectById(10)).thenReturn(equip);
        when(browtableMapper.insert(any(Browtable.class))).thenAnswer(inv -> {
            Browtable b = inv.getArgument(0);
            b.setId(99);
            return 1;
        });

        Browtable created = service.submitBorrow(10, 20230001L, 2);

        assertEquals(99, created.getId());
        assertEquals(BorrowStatus.PENDING.getCode(), created.getIsReturned());
        assertEquals(2, created.getBroNum());
        verify(eventPublisher).publishBorrowEvent(
                eq("BORROW_SUBMITTED"), eq(99), eq("PENDING"), anyMap());
    }

    @Test
    void approveBorrowReservesStockAtomicallyEvictsCacheAndPublishesEvents() {
        Browtable pending = new Browtable()
                .setId(1)
                .setMId(10)
                .setStuId(20230001L)
                .setBroNum(3)
                .setIsReturned(BorrowStatus.PENDING.getCode());
        when(browtableMapper.selectById(1)).thenReturn(pending);
        when(browtableMapper.transitionStatusAtomically(1, 0, 1)).thenReturn(1);
        when(mettableMapper.reserveStockAtomically(10, 3)).thenReturn(1);

        Browtable approved = service.approveBorrow(1);

        assertEquals(BorrowStatus.APPROVED.getCode(), approved.getIsReturned());
        verify(mettableMapper).reserveStockAtomically(10, 3);
        verify(cacheInvalidator).evictEquipment();
        verify(eventPublisher).publishBorrowEvent(
                eq("BORROW_APPROVED"), eq(1), eq("APPROVED"), anyMap());
        verify(eventPublisher).publishEquipmentEvent(
                eq("EQUIPMENT_STOCK_RESERVED"), eq(10), eq("RESERVED"), anyMap());
    }

    @Test
    void approveBorrowThrowsLeftNotEnoughExceptionWhenAtomicStockReserveFails() {
        Browtable pending = new Browtable()
                .setId(2)
                .setMId(10)
                .setStuId(20230001L)
                .setBroNum(5)
                .setIsReturned(BorrowStatus.PENDING.getCode());
        when(browtableMapper.selectById(2)).thenReturn(pending);
        when(browtableMapper.transitionStatusAtomically(2, 0, 1)).thenReturn(1);
        when(mettableMapper.reserveStockAtomically(10, 5)).thenReturn(0);

        assertThrows(LeftNotEnoughException.class, () -> service.approveBorrow(2));

        verify(cacheInvalidator, never()).evictEquipment();
        verify(eventPublisher, never()).publishBorrowEvent(any(), any(), any(), any());
    }

    @Test
    void approveBorrowRejectsInvalidStateTransition() {
        Browtable returned = new Browtable()
                .setId(3)
                .setMId(10)
                .setStuId(20230001L)
                .setBroNum(1)
                .setIsReturned(BorrowStatus.RETURNED.getCode());
        when(browtableMapper.selectById(3)).thenReturn(returned);

        assertThrows(IllegalStateException.class, () -> service.approveBorrow(3));
        verify(browtableMapper, never()).transitionStatusAtomically(anyInt(), anyInt(), anyInt());
        verify(mettableMapper, never()).reserveStockAtomically(anyInt(), anyInt());
    }

    @Test
    void returnBorrowFromOverdueReleasesStockAndPublishesEvents() {
        Browtable overdue = new Browtable()
                .setId(4)
                .setMId(10)
                .setStuId(20230001L)
                .setBroNum(2)
                .setIsReturned(BorrowStatus.OVERDUE.getCode());
        when(browtableMapper.selectById(4)).thenReturn(overdue);
        when(browtableMapper.transitionStatusAtomically(4, 6, 2)).thenReturn(1);
        when(mettableMapper.releaseStockAtomically(10, 2)).thenReturn(1);

        Browtable returned = service.returnBorrow(4);

        assertEquals(BorrowStatus.RETURNED.getCode(), returned.getIsReturned());
        verify(mettableMapper).releaseStockAtomically(10, 2);
        verify(cacheInvalidator).evictEquipment();
        verify(eventPublisher).publishBorrowEvent(
                eq("BORROW_RETURNED"), eq(4), eq("RETURNED"), any(Map.class));
        verify(eventPublisher).publishEquipmentEvent(
                eq("EQUIPMENT_STOCK_RELEASED"), eq(10), eq("RELEASED"), any(Map.class));
    }
}
