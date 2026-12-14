package com.greenloop.model;

import java.time.LocalDateTime;

import com.greenloop.infra.ValidationException;

/**
 * 流转申请（不可变快照）。
 *
 * <p>记录一次“我想要的物品”意向，以及发布者的响应与最终交付结果。
 * 状态迁移只能通过 withStatus 表达，非法迁移直接抛异常，避免界面层随意改状态。</p>
 */
public final class CirculationRequest {

    public static final int MESSAGE_MAX = 100;

    private final long id;
    private final long itemId;
    private final long requesterId;
    private final long ownerId;
    private final String message;
    private final FlowStatus status;
    private final String rejectReason;
    private final LocalDateTime createdAt;
    private final LocalDateTime respondAt;
    private final LocalDateTime finishAt;

    private CirculationRequest(long id, long itemId, long requesterId, long ownerId, String message,
                               FlowStatus status, String rejectReason, LocalDateTime createdAt,
                               LocalDateTime respondAt, LocalDateTime finishAt) {
        if (itemId <= 0 || requesterId <= 0 || ownerId <= 0) {
            throw new ValidationException("申请", "物品与用户信息不完整");
        }
        if (requesterId == ownerId) {
            throw new ValidationException("申请", "不能申请自己发布的物品");
        }
        this.id = id;
        this.itemId = itemId;
        this.requesterId = requesterId;
        this.ownerId = ownerId;
        this.message = message == null ? "" : message.trim();
        if (this.message.length() > MESSAGE_MAX) {
            throw new ValidationException("留言", "留言不能超过 " + MESSAGE_MAX + " 字");
        }
        this.status = status;
        this.rejectReason = rejectReason;
        this.createdAt = createdAt;
        this.respondAt = respondAt;
        this.finishAt = finishAt;
    }

    /** 新建一条待回应的申请。 */
    public static CirculationRequest create(long itemId, long requesterId, long ownerId,
                                            String message, LocalDateTime now) {
        return new CirculationRequest(0L, itemId, requesterId, ownerId, message,
                FlowStatus.PENDING, null, now, null, null);
    }

    public static CirculationRequest fromStorage(long id, long itemId, long requesterId,
                                                 long ownerId, String message, FlowStatus status,
                                                 String rejectReason, LocalDateTime createdAt,
                                                 LocalDateTime respondAt, LocalDateTime finishAt) {
        return new CirculationRequest(id, itemId, requesterId, ownerId, message, status,
                rejectReason, createdAt, respondAt, finishAt);
    }

    /** 合法迁移：PENDING→ACCEPTED/REJECTED/CANCELLED/EXPIRED，ACCEPTED→COMPLETED。 */
    public CirculationRequest withStatus(FlowStatus target, String reason, LocalDateTime now) {
        if (target == null) {
            throw new ValidationException("状态", "目标状态不能为空");
        }
        boolean legal;
        switch (status) {
            case PENDING:
                legal = target == FlowStatus.ACCEPTED || target == FlowStatus.REJECTED
                        || target == FlowStatus.CANCELLED || target == FlowStatus.EXPIRED;
                break;
            case ACCEPTED:
                legal = target == FlowStatus.COMPLETED;
                break;
            default:
                legal = false;
                break;
        }
        if (!legal) {
            throw new com.greenloop.infra.BusinessRuleException("BR-10",
                    "申请当前为「" + status.label() + "」，不能变更为「" + target.label() + "」");
        }
        LocalDateTime respond = (target == FlowStatus.ACCEPTED || target == FlowStatus.REJECTED
                || target == FlowStatus.EXPIRED) ? now : respondAt;
        LocalDateTime finish = target == FlowStatus.COMPLETED ? now : finishAt;
        return new CirculationRequest(id, itemId, requesterId, ownerId, message, target,
                reason, createdAt, respond, finish);
    }

    /** 判断某人是否可以评价本次流转。 */
    public boolean canReview(long userId) {
        return status == FlowStatus.COMPLETED && (userId == requesterId || userId == ownerId);
    }

    public long getId() {
        return id;
    }

    public long getItemId() {
        return itemId;
    }

    public long getRequesterId() {
        return requesterId;
    }

    public long getOwnerId() {
        return ownerId;
    }

    public String getMessage() {
        return message;
    }

    public FlowStatus getStatus() {
        return status;
    }

    public String getRejectReason() {
        return rejectReason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getRespondAt() {
        return respondAt;
    }

    public LocalDateTime getFinishAt() {
        return finishAt;
    }

    /** 对方（相对于当前用户）的用户 id。 */
    public long counterpartOf(long userId) {
        return userId == ownerId ? requesterId : ownerId;
    }
}
