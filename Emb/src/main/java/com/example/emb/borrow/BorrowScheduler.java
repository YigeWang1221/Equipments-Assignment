package com.example.emb.borrow;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.emb.entity.Browtable;
import com.example.emb.mapper.BrowtableMapper;
import com.example.emb.service.common.RedisLockService;
import com.example.emb.websocket.RealtimeEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Redis-locked scheduled jobs for automatic borrow request expiration and overdue detection.
 */
@Component
public class BorrowScheduler {

    private static final Logger log = LoggerFactory.getLogger(BorrowScheduler.class);

    public static final String LOCK_KEY_EXPIRE = "emb:lock:scheduler:borrow-expire";
    public static final String LOCK_KEY_OVERDUE = "emb:lock:scheduler:borrow-overdue";
    private static final Duration LOCK_TTL = Duration.ofMinutes(4);

    private final RedisLockService redisLockService;
    private final BrowtableMapper browtableMapper;
    private final RealtimeEventPublisher realtimeEventPublisher;
    private final long pendingExpireHours;
    private final long overdueDays;

    public BorrowScheduler(
            RedisLockService redisLockService,
            BrowtableMapper browtableMapper,
            RealtimeEventPublisher realtimeEventPublisher,
            @Value("${app.borrow.pending-expire-hours:48}") long pendingExpireHours,
            @Value("${app.borrow.overdue-days:14}") long overdueDays) {
        this.redisLockService = redisLockService;
        this.browtableMapper = browtableMapper;
        this.realtimeEventPublisher = realtimeEventPublisher;
        this.pendingExpireHours = pendingExpireHours;
        this.overdueDays = overdueDays;
    }

    /**
     * Transitions stale {@code PENDING} requests older than {@code app.borrow.pending-expire-hours}
     * to {@code EXPIRED}.
     */
    @Scheduled(fixedDelay = 300_000L)
    public int expireStalePendingRequests() {
        String token = redisLockService.tryLock(LOCK_KEY_EXPIRE, LOCK_TTL);
        if (token == null) {
            log.debug("Skipping expireStalePendingRequests: lock {} held by another node", LOCK_KEY_EXPIRE);
            return 0;
        }
        try {
            Date cutoff = Date.from(Instant.now().minus(Duration.ofHours(pendingExpireHours)));
            QueryWrapper<Browtable> query = new QueryWrapper<>();
            query.eq("isReturned", BorrowStatus.PENDING.getCode())
                    .lt("browTime", cutoff);
            List<Browtable> stale = browtableMapper.selectList(query);

            int transitioned = 0;
            if (stale != null) {
                for (Browtable borrow : stale) {
                    int updated = browtableMapper.transitionStatusAtomically(
                            borrow.getId(),
                            BorrowStatus.PENDING.getCode(),
                            BorrowStatus.EXPIRED.getCode());
                    if (updated > 0) {
                        transitioned++;
                        realtimeEventPublisher.publishBorrowEvent(
                                "BORROW_EXPIRED",
                                borrow.getId(),
                                BorrowStatus.EXPIRED.name(),
                                eventPayload(borrow, BorrowStatus.EXPIRED));
                    }
                }
            }
            return transitioned;
        } finally {
            redisLockService.unlock(LOCK_KEY_EXPIRE, token);
        }
    }

    /**
     * Transitions active {@code APPROVED} borrows older than {@code app.borrow.overdue-days}
     * to {@code OVERDUE}.
     */
    @Scheduled(fixedDelay = 300_000L)
    public int markOverdueBorrows() {
        String token = redisLockService.tryLock(LOCK_KEY_OVERDUE, LOCK_TTL);
        if (token == null) {
            log.debug("Skipping markOverdueBorrows: lock {} held by another node", LOCK_KEY_OVERDUE);
            return 0;
        }
        try {
            Date cutoff = Date.from(Instant.now().minus(Duration.ofDays(overdueDays)));
            QueryWrapper<Browtable> query = new QueryWrapper<>();
            query.eq("isReturned", BorrowStatus.APPROVED.getCode())
                    .lt("browTime", cutoff);
            List<Browtable> overdueCandidates = browtableMapper.selectList(query);

            int transitioned = 0;
            if (overdueCandidates != null) {
                for (Browtable borrow : overdueCandidates) {
                    int updated = browtableMapper.transitionStatusAtomically(
                            borrow.getId(),
                            BorrowStatus.APPROVED.getCode(),
                            BorrowStatus.OVERDUE.getCode());
                    if (updated > 0) {
                        transitioned++;
                        realtimeEventPublisher.publishBorrowEvent(
                                "BORROW_OVERDUE",
                                borrow.getId(),
                                BorrowStatus.OVERDUE.name(),
                                eventPayload(borrow, BorrowStatus.OVERDUE));
                    }
                }
            }
            return transitioned;
        } finally {
            redisLockService.unlock(LOCK_KEY_OVERDUE, token);
        }
    }

    private static Map<String, Object> eventPayload(Browtable borrow, BorrowStatus targetStatus) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("borrowId", borrow.getId());
        payload.put("equipmentId", borrow.getMId());
        payload.put("stuId", borrow.getStuId());
        payload.put("qty", borrow.getBroNum());
        payload.put("statusCode", targetStatus.getCode());
        return payload;
    }
}
