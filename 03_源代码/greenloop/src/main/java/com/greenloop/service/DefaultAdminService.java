package com.greenloop.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.greenloop.dao.CategoryDao;
import com.greenloop.dao.ItemDao;
import com.greenloop.dao.UserDao;
import com.greenloop.infra.AppException;
import com.greenloop.infra.AuthException;
import com.greenloop.infra.BusinessRuleException;
import com.greenloop.model.AccountStatus;
import com.greenloop.model.Category;
import com.greenloop.model.Item;
import com.greenloop.model.ItemStatus;
import com.greenloop.model.Role;
import com.greenloop.model.User;
import com.greenloop.model.UserSnapshot;
import com.greenloop.util.ErrorCode;
import com.greenloop.util.Result;

/** 管理员后台的默认实现；所有写操作都校验操作人是否为管理员。 */
public class DefaultAdminService implements AdminService {

    private final UserDao userDao;
    private final ItemDao itemDao;
    private final CategoryDao categoryDao;
    private final Clock clock;

    public DefaultAdminService(UserDao userDao, ItemDao itemDao, CategoryDao categoryDao,
                               Clock clock) {
        this.userDao = userDao;
        this.itemDao = itemDao;
        this.categoryDao = categoryDao;
        this.clock = clock;
    }

    @Override
    public List<UserSnapshot> listUsers() {
        List<UserSnapshot> snapshots = new ArrayList<>();
        for (User user : userDao.findAll()) {
            snapshots.add(UserSnapshot.of(user));
        }
        return snapshots;
    }

    @Override
    public Result<Void> setUserEnabled(long operatorId, long userId, boolean enabled) {
        try {
            requireAdmin(operatorId);
            if (operatorId == userId) {
                throw new BusinessRuleException("BR-13", "不能停用自己的账号");
            }
            Optional<User> target = userDao.findById(userId);
            if (target.isEmpty()) {
                throw new BusinessRuleException("BR-13", "用户不存在");
            }
            if (!enabled && target.get().getRole() == Role.ADMIN) {
                throw new BusinessRuleException("BR-13", "不能停用管理员账号");
            }
            userDao.updateStatus(userId,
                    enabled ? AccountStatus.ACTIVE.name() : AccountStatus.DISABLED.name());
            return Result.ok();
        } catch (AppException e) {
            return Result.fail(e.getCode(), e.getMessage());
        }
    }

    @Override
    public List<Item> listAllItems(ItemStatus status) {
        return itemDao.findAll(status);
    }

    @Override
    public Result<Void> forceOffShelf(long itemId, String reason) {
        try {
            String text = reason == null ? "" : reason.trim();
            if (text.isEmpty()) {
                throw new BusinessRuleException("BR-13", "请填写下架理由");
            }
            Optional<Item> found = itemDao.findById(itemId);
            if (found.isEmpty()) {
                return Result.fail(ErrorCode.ITEM_NOT_FOUND, "物品不存在或已被删除");
            }
            Item item = found.get();
            if (item.getStatus() != ItemStatus.ON_SALE) {
                return Result.fail(ErrorCode.ITEM_STATE_INVALID,
                        "只有上架中的物品才能强制下架，当前为「" + item.getStatus().label() + "」");
            }
            int rows = itemDao.updateStatus(itemId, ItemStatus.ON_SALE, ItemStatus.OFF_SHELF,
                    "管理员下架：" + text, LocalDateTime.now(clock));
            if (rows == 0) {
                return Result.fail(ErrorCode.ITEM_STATE_INVALID, "物品状态已变更，请刷新后重试");
            }
            return Result.ok();
        } catch (AppException e) {
            return Result.fail(e.getCode(), e.getMessage());
        }
    }

    @Override
    public List<Category> listCategories() {
        return categoryDao.findAll();
    }

    /** 账号状态属于高危操作，即使调用方来自界面也要在服务层复核角色。 */
    private void requireAdmin(long operatorId) {
        Optional<User> operator = userDao.findById(operatorId);
        if (operator.isEmpty() || operator.get().getRole() != Role.ADMIN) {
            throw new BusinessRuleException("BR-13", "只有管理员可以执行该操作");
        }
    }

    @Override
    public Result<Long> addCategory(String name, int sortNo) {
        try {
            long id = categoryDao.insert(name, sortNo);
            return Result.ok(id);
        } catch (AppException e) {
            return Result.fail(e.getCode(), e.getMessage());
        }
    }

    @Override
    public Result<Void> setCategoryEnabled(long categoryId, boolean enabled) {
        try {
            Optional<Category> category = categoryDao.findById(categoryId);
            if (category.isEmpty()) {
                throw new AuthException("分类不存在");
            }
            categoryDao.updateEnabled(categoryId, enabled);
            return Result.ok();
        } catch (AppException e) {
            return Result.fail(e.getCode(), e.getMessage());
        }
    }
}
