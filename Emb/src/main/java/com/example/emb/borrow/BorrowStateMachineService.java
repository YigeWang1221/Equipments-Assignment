package com.example.emb.borrow;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.emb.entity.Browtable;
import com.example.emb.entity.Mettable;
import com.example.emb.mapper.BrowtableMapper;
import com.example.emb.mapper.MettableMapper;
import com.example.emb.service.common.CacheInvalidator;
import com.example.emb.service.exception.LeftNotEnoughException;
import com.example.emb.websocket.RealtimeEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Transactional state machine for equipment borrowing with atomic conditional SQL updates
 * to prevent double-approval and stock overselling under concurrency.
 */
@Service
public class BorrowStateMachineService {

    private final BrowtableMapper browtableMapper;
    private final MettableMapper mettableMapper;
    private final CacheInvalidator cacheInvalidator;
    private final RealtimeEventPublisher realtimeEventPublisher;

    public BorrowStateMachineService(
            BrowtableMapper browtableMapper,
            MettableMapper mettableMapper,
            CacheInvalidator cacheInvalidator,
            RealtimeEventPublisher realtimeEventPublisher) {
        this.browtableMapper = browtableMapper;
        this.mettableMapper = mettableMapper;
        this.cacheInvalidator = cacheInvalidator;
        this.realtimeEventPublisher = realtimeEventPublisher;
    }

    public Browtable submitBorrow(int equipmentId, long stuId, int qty) {
        if (qty <= 0) {
            throw new IllegalArgumentException("Borrow quantity must be positive");
        }
        Mettable equipment = mettableMapper.selectById(equipmentId);
        if (equipment == null) {
            throw new IllegalArgumentException("Equipment not found: " + equipmentId);
        }

        Browtable borrow = new Browtable()
                .setMId(equipmentId)
                .setStuId(stuId)
                .setBroNum(qty)
                .setIsReturned(BorrowStatus.PENDING.getCode())
                .setBrowTime(new Date());
        browtableMapper.insert(borrow);

        realtimeEventPublisher.publishBorrowEvent(
                "BORROW_SUBMITTED",
                borrow.getId(),
                BorrowStatus.PENDING.name(),
                borrowPayload(borrow));
        return borrow;
    }

    @Transactional(rollbackFor = Exception.class)
    public Browtable approveBorrow(int borrowId) {
        Browtable borrow = requireBorrow(borrowId);
        BorrowStatus current = BorrowStatus.fromCode(borrow.getIsReturned());
        if (!current.canTransitionTo(BorrowStatus.APPROVED)) {
            throw new IllegalStateException("Cannot transition borrow " + borrowId + " from " + current + " to APPROVED");
        }

        int transitioned = browtableMapper.transitionStatusAtomically(
                borrowId, current.getCode(), BorrowStatus.APPROVED.getCode());
        if (transitioned == 0) {
            throw new IllegalStateException("Concurrent state change detected for borrow " + borrowId);
        }

        int reserved = mettableMapper.reserveStockAtomically(borrow.getMId(), borrow.getBroNum());
        if (reserved == 0) {
            throw new LeftNotEnoughException(
                    "Insufficient stock for equipment " + borrow.getMId() + " (requested=" + borrow.getBroNum() + ")");
        }

        borrow.setIsReturned(BorrowStatus.APPROVED.getCode());
        cacheInvalidator.evictEquipment();

        realtimeEventPublisher.publishBorrowEvent(
                "BORROW_APPROVED",
                borrowId,
                BorrowStatus.APPROVED.name(),
                borrowPayload(borrow));
        realtimeEventPublisher.publishEquipmentEvent(
                "EQUIPMENT_STOCK_RESERVED",
                borrow.getMId(),
                "RESERVED",
                equipmentPayload(borrow.getMId(), borrow.getBroNum(), borrowId));
        return borrow;
    }

    @Transactional(rollbackFor = Exception.class)
    public Browtable rejectBorrow(int borrowId) {
        Browtable borrow = requireBorrow(borrowId);
        BorrowStatus current = BorrowStatus.fromCode(borrow.getIsReturned());
        if (!current.canTransitionTo(BorrowStatus.REJECTED)) {
            throw new IllegalStateException("Cannot transition borrow " + borrowId + " from " + current + " to REJECTED");
        }

        int transitioned = browtableMapper.transitionStatusAtomically(
                borrowId, current.getCode(), BorrowStatus.REJECTED.getCode());
        if (transitioned == 0) {
            throw new IllegalStateException("Concurrent state change detected for borrow " + borrowId);
        }

        borrow.setIsReturned(BorrowStatus.REJECTED.getCode());
        realtimeEventPublisher.publishBorrowEvent(
                "BORROW_REJECTED",
                borrowId,
                BorrowStatus.REJECTED.name(),
                borrowPayload(borrow));
        return borrow;
    }

    @Transactional(rollbackFor = Exception.class)
    public Browtable returnBorrow(int borrowId) {
        Browtable borrow = requireBorrow(borrowId);
        BorrowStatus current = BorrowStatus.fromCode(borrow.getIsReturned());
        if (!current.canTransitionTo(BorrowStatus.RETURNED)) {
            throw new IllegalStateException("Cannot transition borrow " + borrowId + " from " + current + " to RETURNED");
        }

        int transitioned = browtableMapper.transitionStatusAtomically(
                borrowId, current.getCode(), BorrowStatus.RETURNED.getCode());
        if (transitioned == 0) {
            throw new IllegalStateException("Concurrent state change detected for borrow " + borrowId);
        }

        mettableMapper.releaseStockAtomically(borrow.getMId(), borrow.getBroNum());
        borrow.setIsReturned(BorrowStatus.RETURNED.getCode());
        cacheInvalidator.evictEquipment();

        realtimeEventPublisher.publishBorrowEvent(
                "BORROW_RETURNED",
                borrowId,
                BorrowStatus.RETURNED.name(),
                borrowPayload(borrow));
        realtimeEventPublisher.publishEquipmentEvent(
                "EQUIPMENT_STOCK_RELEASED",
                borrow.getMId(),
                "RELEASED",
                equipmentPayload(borrow.getMId(), borrow.getBroNum(), borrowId));
        return borrow;
    }

    @Transactional(rollbackFor = Exception.class)
    public Browtable cancelBorrow(int borrowId) {
        Browtable borrow = requireBorrow(borrowId);
        BorrowStatus current = BorrowStatus.fromCode(borrow.getIsReturned());
        if (!current.canTransitionTo(BorrowStatus.CANCELLED)) {
            throw new IllegalStateException("Cannot transition borrow " + borrowId + " from " + current + " to CANCELLED");
        }

        int transitioned = browtableMapper.transitionStatusAtomically(
                borrowId, current.getCode(), BorrowStatus.CANCELLED.getCode());
        if (transitioned == 0) {
            throw new IllegalStateException("Concurrent state change detected for borrow " + borrowId);
        }

        borrow.setIsReturned(BorrowStatus.CANCELLED.getCode());
        realtimeEventPublisher.publishBorrowEvent(
                "BORROW_CANCELLED",
                borrowId,
                BorrowStatus.CANCELLED.name(),
                borrowPayload(borrow));
        return borrow;
    }

    public List<Browtable> listBorrows(Integer status, Long stuId) {
        QueryWrapper<Browtable> wrapper = new QueryWrapper<>();
        if (status != null) {
            wrapper.eq("isReturned", status);
        }
        if (stuId != null) {
            wrapper.eq("StuId", stuId);
        }
        wrapper.orderByDesc("id");
        return browtableMapper.selectList(wrapper);
    }

    private Browtable requireBorrow(int borrowId) {
        Browtable borrow = browtableMapper.selectById(borrowId);
        if (borrow == null) {
            throw new IllegalArgumentException("Borrow record not found: " + borrowId);
        }
        if (borrow.getIsReturned() == null) {
            throw new IllegalStateException("Borrow record " + borrowId + " has null status");
        }
        return borrow;
    }

    private static Map<String, Object> borrowPayload(Browtable borrow) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("borrowId", borrow.getId());
        payload.put("equipmentId", borrow.getMId());
        payload.put("stuId", borrow.getStuId());
        payload.put("qty", borrow.getBroNum());
        payload.put("statusCode", borrow.getIsReturned());
        return payload;
    }

    private static Map<String, Object> equipmentPayload(Integer equipmentId, int qty, Integer borrowId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("equipmentId", equipmentId);
        payload.put("qty", qty);
        payload.put("borrowId", borrowId);
        return payload;
    }
}
