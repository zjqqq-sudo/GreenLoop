package com.greenloop.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.greenloop.dao.CarbonRecordDao;
import com.greenloop.dao.CirculationRequestDao;
import com.greenloop.dao.ItemDao;
import com.greenloop.infra.AppException;
import com.greenloop.infra.BusinessRuleException;
import com.greenloop.infra.TransactionTemplate;
import com.greenloop.model.CirculationRequest;
import com.greenloop.model.FlowStatus;
import com.greenloop.model.Item;
import com.greenloop.util.ErrorCode;
import com.greenloop.util.Result;

/**
 * 流转服务的默认实现。
 *
 * <p>事务边界集中在 accept 与 complete：一次操作内要么“申请已同意 + 物品已锁定”，
 * 要么全部回滚，避免部分成功导致数据自相矛盾。</p>
 */
public class DefaultFlowService implements FlowService {

    private static final String AUTO_REJECT_REASON = "发布者已同意其他申请";
    private static final String DEFAULT_REJECT_REASON = "发布者暂不方便流转";

    private final ItemDao itemDao;
    private final CirculationRequestDao requestDao;
    private final CarbonRecordDao carbonRecordDao;
    private final ItemService itemService;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public DefaultFlowService(ItemDao itemDao, CirculationRequestDao requestDao,
                              CarbonRecordDao carbonRecordDao, ItemService itemService,
                              TransactionTemplate transaction, Clock clock) {
        this.itemDao = itemDao;
        this.requestDao = requestDao;
        this.carbonRecordDao = carbonRecordDao;
        this.itemService = itemService;
        this.transaction = transaction;
        this.clock = clock;
    }

    @Override
    public Result<Long> apply(long itemId, long requesterId, String message) {
        Optional<Item> found = itemDao.findById(itemId);
        if (found.isEmpty()) {
            return Result.fail(ErrorCode.ITEM_NOT_FOUND, "物品不存在或已被删除");
        }
        Item item = found.get();
        if (item.getOwnerId() == requesterId) {
            return Result.fail(ErrorCode.ITEM_STATE_INVALID, "不能申请自己发布的物品");
        }
        if (!item.isOnSale()) {
            return Result.fail(ErrorCode.ITEM_STATE_INVALID,
                    "物品当前为「" + item.getStatus().label() + "」，暂不可申请");
        }
        if (requestDao.findActive(itemId, requesterId).isPresent()) {
            return Result.fail("REQUEST_DUPLICATED", "你已提交过申请，请等待发布者回应");
        }
        CirculationRequest request = CirculationRequest.create(itemId, requesterId,
                item.getOwnerId(), message, LocalDateTime.now(clock));
        long id = requestDao.insert(request);
        return Result.ok(id);
    }

    @Override
    public Result<Void> accept(long requestId, long ownerId) {
        try {
            transaction.executeVoid(() -> {
                CirculationRequest request = requireRequest(requestId);
                if (request.getOwnerId() != ownerId) {
                    throw new BusinessRuleException("BR-10", "只有发布者才能同意申请");
                }
                if (request.getStatus() != FlowStatus.PENDING) {
                    throw new BusinessRuleException("BR-10",
                            "申请当前为「" + request.getStatus().label() + "」，无法再次回应");
                }
                LocalDateTime now = LocalDateTime.now(clock);
                int rows = requestDao.updateStatus(requestId, FlowStatus.PENDING,
                        FlowStatus.ACCEPTED, null, now, null);
                if (rows == 0) {
                    throw new BusinessRuleException("BR-10", "申请状态已变更，请刷新后重试");
                }
                itemService.lockItem(request.getItemId());
                for (CirculationRequest other : requestDao.findByItem(request.getItemId())) {
                    if (other.getId() != requestId && other.getStatus() == FlowStatus.PENDING) {
                        requestDao.updateStatus(other.getId(), FlowStatus.PENDING,
                                FlowStatus.REJECTED, AUTO_REJECT_REASON, now, null);
                    }
                }
            });
            return Result.ok();
        } catch (AppException e) {
            return Result.fail(e.getCode(), e.getMessage());
        }
    }

    @Override
    public Result<Void> reject(long requestId, long ownerId, String reason) {
        try {
            CirculationRequest request = requireRequest(requestId);
            if (request.getOwnerId() != ownerId) {
                throw new BusinessRuleException("BR-10", "只有发布者才能拒绝申请");
            }
            if (request.getStatus() != FlowStatus.PENDING) {
                throw new BusinessRuleException("BR-10",
                        "申请当前为「" + request.getStatus().label() + "」，无法拒绝");
            }
            String text = reason == null || reason.trim().isEmpty()
                    ? DEFAULT_REJECT_REASON : reason.trim();
            int rows = requestDao.updateStatus(requestId, FlowStatus.PENDING, FlowStatus.REJECTED,
                    text, LocalDateTime.now(clock), null);
            if (rows == 0) {
                throw new BusinessRuleException("BR-10", "申请状态已变更，请刷新后重试");
            }
            return Result.ok();
        } catch (AppException e) {
            return Result.fail(e.getCode(), e.getMessage());
        }
    }

    @Override
    public Result<Void> cancel(long requestId, long requesterId) {
        try {
            CirculationRequest request = requireRequest(requestId);
            if (request.getRequesterId() != requesterId) {
                throw new BusinessRuleException("BR-10", "只能撤回自己发起的申请");
            }
            if (request.getStatus() != FlowStatus.PENDING) {
                throw new BusinessRuleException("BR-10",
                        "申请已被回应，无法撤回，请与发布者联系");
            }
            int rows = requestDao.updateStatus(requestId, FlowStatus.PENDING, FlowStatus.CANCELLED,
                    null, LocalDateTime.now(clock), null);
            if (rows == 0) {
                throw new BusinessRuleException("BR-10", "申请状态已变更，请刷新后重试");
            }
            return Result.ok();
        } catch (AppException e) {
            return Result.fail(e.getCode(), e.getMessage());
        }
    }

    @Override
    public Result<Void> complete(long requestId, long ownerId) {
        try {
            transaction.executeVoid(() -> {
                CirculationRequest request = requireRequest(requestId);
                if (request.getOwnerId() != ownerId) {
                    throw new BusinessRuleException("BR-10", "只有发布者才能确认交付完成");
                }
                if (request.getStatus() != FlowStatus.ACCEPTED) {
                    throw new BusinessRuleException("BR-10",
                            "申请当前为「" + request.getStatus().label() + "」，无法确认完成");
                }
                LocalDateTime now = LocalDateTime.now(clock);
                int rows = requestDao.updateStatus(requestId, FlowStatus.ACCEPTED,
                        FlowStatus.COMPLETED, null, null, now);
                if (rows == 0) {
                    throw new BusinessRuleException("BR-10", "申请状态已变更，请刷新后重试");
                }
                itemService.markTraded(request.getItemId());
                Item item = itemDao.findById(request.getItemId()).orElseThrow(() ->
                        new BusinessRuleException("BR-06", "物品不存在，无法写入减排记录"));
                if (!carbonRecordDao.existsByRequest(requestId)) {
                    carbonRecordDao.insert(item.getId(), requestId, item.getWeightG(),
                            item.getMaterial().name(), item.getMaterial().factor(),
                            Item.REUSE_RATIO, item.carbonSavedGrams(), now);
                }
            });
            return Result.ok();
        } catch (AppException e) {
            return Result.fail(e.getCode(), e.getMessage());
        }
    }

    @Override
    public List<CirculationRequest> listMine(long userId) {
        return requestDao.findByRequester(userId);
    }

    @Override
    public List<CirculationRequest> listIncoming(long userId) {
        return requestDao.findByOwner(userId);
    }

    @Override
    public List<CirculationRequest> listByItem(long itemId) {
        return requestDao.findByItem(itemId);
    }

    private CirculationRequest requireRequest(long requestId) {
        return requestDao.findById(requestId).orElseThrow(() ->
                new BusinessRuleException("BR-10", "申请不存在或已被删除"));
    }
}
