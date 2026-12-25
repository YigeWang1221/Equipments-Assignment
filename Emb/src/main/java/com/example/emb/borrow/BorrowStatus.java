package com.example.emb.borrow;

import java.util.EnumSet;
import java.util.Set;

/**
 * Explicit state machine for equipment borrowing requests ({@code browtable.isReturned}).
 */
public enum BorrowStatus {
    PENDING(0),
    APPROVED(1),
    RETURNED(2),
    REJECTED(3),
    CANCELLED(4),
    EXPIRED(5),
    OVERDUE(6);

    private final int code;

    BorrowStatus(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    /**
     * Explicit state transition matrix:
     * <ul>
     *   <li>{@code PENDING}   -&gt; {@code APPROVED}, {@code REJECTED}, {@code CANCELLED}, {@code EXPIRED}</li>
     *   <li>{@code APPROVED}  -&gt; {@code RETURNED}, {@code OVERDUE}</li>
     *   <li>{@code OVERDUE}   -&gt; {@code RETURNED}</li>
     *   <li>{@code RETURNED}, {@code REJECTED}, {@code CANCELLED}, {@code EXPIRED} -&gt; terminal</li>
     * </ul>
     */
    public boolean canTransitionTo(BorrowStatus target) {
        if (target == null) {
            return false;
        }
        return allowedTargets().contains(target);
    }

    public Set<BorrowStatus> allowedTargets() {
        return switch (this) {
            case PENDING -> EnumSet.of(APPROVED, REJECTED, CANCELLED, EXPIRED);
            case APPROVED -> EnumSet.of(RETURNED, OVERDUE);
            case OVERDUE -> EnumSet.of(RETURNED);
            case RETURNED, REJECTED, CANCELLED, EXPIRED -> EnumSet.noneOf(BorrowStatus.class);
        };
    }

    public static BorrowStatus fromCode(int code) {
        for (BorrowStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown BorrowStatus code: " + code);
    }
}
