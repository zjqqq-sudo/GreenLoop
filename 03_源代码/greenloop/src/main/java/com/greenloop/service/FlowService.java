package com.greenloop.service;

import java.util.List;

import com.greenloop.model.CirculationRequest;
import com.greenloop.util.Result;

/**
 * 流转服务：从意向申请到交付完成的全流程。
 *
 * <p>状态迁移全部走条件更新：同意时若物品已被他人锁定，操作整体回滚，
 * 不会出现“申请已同意但物品仍在架”的不一致。</p>
 */
public interface FlowService {

    /** 发起意向申请。 */
    Result<Long> apply(long itemId, long requesterId, String message);

    /** 发布者同意某条申请：申请置为已同意，物品置为锁定，其余待回应申请自动拒绝。 */
    Result<Void> accept(long requestId, long ownerId);

    /** 发布者拒绝某条申请。 */
    Result<Void> reject(long requestId, long ownerId, String reason);

    /** 求物者撤回自己尚未被回应的申请。 */
    Result<Void> cancel(long requestId, long requesterId);

    /** 发布者确认交付完成：申请置为已完成，物品置为已流转，并写入减排记录。 */
    Result<Void> complete(long requestId, long ownerId);

    /** 我发起的申请。 */
    List<CirculationRequest> listMine(long userId);

    /** 我收到的申请。 */
    List<CirculationRequest> listIncoming(long userId);

    /** 某件物品的全部申请，发布者在“查看申请”时使用。 */
    List<CirculationRequest> listByItem(long itemId);
}
