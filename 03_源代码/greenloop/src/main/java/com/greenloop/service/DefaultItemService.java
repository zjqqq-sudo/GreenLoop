package com.greenloop.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.greenloop.dao.CategoryDao;
import com.greenloop.dao.ItemDao;
import com.greenloop.infra.BusinessRuleException;
import com.greenloop.infra.ValidationException;
import com.greenloop.model.Category;
import com.greenloop.model.Item;
import com.greenloop.model.ItemForm;
import com.greenloop.model.ItemStatus;
import com.greenloop.util.ErrorCode;
import com.greenloop.util.Result;

/** 物品服务的默认实现：所有状态变更都走条件更新，避免先查后改的竞态。 */
public class DefaultItemService implements ItemService {

    private final ItemDao itemDao;
    private final CategoryDao categoryDao;
    private final java.time.Clock clock;

    public DefaultItemService(ItemDao itemDao, CategoryDao categoryDao, java.time.Clock clock) {
        this.itemDao = itemDao;
        this.categoryDao = categoryDao;
        this.clock = clock;
    }

    @Override
    public Result<Long> publish(long ownerId, ItemForm form) {
        if (ownerId <= 0) {
            throw new ValidationException("发布者", "请先登录后再发布");
        }
        requireEnabledCategory(form.getCategoryId());
        LocalDateTime now = LocalDateTime.now(clock);
        Item item = Item.create(ownerId, form, now);
        long id = itemDao.insert(item);
        return Result.ok(id);
    }

    @Override
    public Result<Void> update(long itemId, long operatorId, ItemForm form) {
        Item item = loadItem(itemId);
        item.requireOwner(operatorId);
        if (!item.canEdit()) {
            throw new BusinessRuleException("BR-06",
                    "物品当前为「" + item.getStatus().label() + "」，只有上架中的物品才能修改");
        }
        requireEnabledCategory(form.getCategoryId());
        Item updated = item.withForm(form, LocalDateTime.now(clock));
        itemDao.update(updated);
        return Result.ok();
    }

    @Override
    public Result<Void> offShelf(long itemId, long operatorId) {
        Item item = loadItem(itemId);
        item.requireOwner(operatorId);
        if (item.isLocked()) {
            throw new BusinessRuleException("BR-09",
                    "该物品已有已同意的申请，需先结束流转再下架");
        }
        if (item.isTraded()) {
            throw new BusinessRuleException("BR-09", "已流转的物品不能下架");
        }
        if (item.isOffShelf()) {
            return Result.ok();
        }
        changeStatus(itemId, ItemStatus.ON_SALE, ItemStatus.OFF_SHELF, "发布者主动下架");
        return Result.ok();
    }

    @Override
    public Result<Void> reOnSale(long itemId, long operatorId) {
        Item item = loadItem(itemId);
        item.requireOwner(operatorId);
        if (!item.isOffShelf()) {
            throw new BusinessRuleException("BR-09",
                    "只有已下架的物品才能重新上架，当前为「" + item.getStatus().label() + "」");
        }
        changeStatus(itemId, ItemStatus.OFF_SHELF, ItemStatus.ON_SALE, null);
        return Result.ok();
    }

    @Override
    public Result<Item> getById(long itemId) {
        Optional<Item> item = itemDao.findById(itemId);
        if (item.isEmpty()) {
            return Result.fail(ErrorCode.ITEM_NOT_FOUND, "物品不存在或已被删除");
        }
        return Result.ok(item.get());
    }

    @Override
    public List<Item> listMine(long ownerId, ItemStatus status) {
        return itemDao.findByOwner(ownerId, status);
    }

    @Override
    public List<Item> search(com.greenloop.model.SearchCondition condition) {
        return itemDao.search(condition);
    }

    @Override
    public void lockItem(long itemId) {
        changeStatus(itemId, ItemStatus.ON_SALE, ItemStatus.LOCKED, null);
    }

    @Override
    public void markTraded(long itemId) {
        changeStatus(itemId, ItemStatus.LOCKED, ItemStatus.TRADED, null);
    }

    private void changeStatus(long itemId, ItemStatus expected, ItemStatus target, String reason) {
        int rows = itemDao.updateStatus(itemId, expected, target, reason, LocalDateTime.now(clock));
        if (rows == 0) {
            throw new BusinessRuleException("BR-09",
                    "物品状态已变更，本次操作未生效，请刷新后重试");
        }
    }

    private void requireEnabledCategory(long categoryId) {
        Optional<Category> category = categoryDao.findById(categoryId);
        if (category.isEmpty() || !category.get().isEnabled()) {
            throw new ValidationException("分类", "所选分类不存在或已停用");
        }
    }

    private Item loadItem(long itemId) {
        return itemDao.findById(itemId).orElseThrow(() ->
                new BusinessRuleException("BR-06", "物品不存在或已被删除"));
    }
}
