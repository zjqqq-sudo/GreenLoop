package com.greenloop.dao;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.greenloop.model.CirculationRequest;
import com.greenloop.model.FlowStatus;

/** circulation_request 表接口。状态变更一律使用条件更新，避免并发下两次同意。 */
public interface CirculationRequestDao {

    long insert(CirculationRequest request);

    Optional<CirculationRequest> findById(long requestId);

    /** 我发起的申请，按创建时间倒序。 */
    List<CirculationRequest> findByRequester(long userId);

    /** 我收到的申请，按创建时间倒序。 */
    List<CirculationRequest> findByOwner(long userId);

    List<CirculationRequest> findByItem(long itemId);

    /** 同一物品与同一求物者进行中的申请（PENDING 或 ACCEPTED）。 */
    Optional<CirculationRequest> findActive(long itemId, long requesterId);

    /**
     * 条件更新：仅当当前状态等于 expected 时才迁移。
     *
     * @return 受影响行数，0 表示状态已被他处改变
     */
    int updateStatus(long requestId, FlowStatus expected, FlowStatus target, String reason,
                     LocalDateTime respondAt, LocalDateTime finishAt);

    int countByStatus(FlowStatus status);
}
