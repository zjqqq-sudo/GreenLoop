package com.greenloop.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import com.greenloop.dao.FavoriteDao;
import com.greenloop.dao.ItemDao;
import com.greenloop.model.Item;
import com.greenloop.util.ErrorCode;
import com.greenloop.util.Result;

/** 收藏服务的默认实现。 */
public class DefaultFavoriteService implements FavoriteService {

    private final FavoriteDao favoriteDao;
    private final ItemDao itemDao;
    private final Clock clock;

    public DefaultFavoriteService(FavoriteDao favoriteDao, ItemDao itemDao, Clock clock) {
        this.favoriteDao = favoriteDao;
        this.itemDao = itemDao;
        this.clock = clock;
    }

    @Override
    public Result<Void> add(long userId, long itemId) {
        if (itemDao.findById(itemId).isEmpty()) {
            return Result.fail(ErrorCode.ITEM_NOT_FOUND, "物品不存在或已被删除");
        }
        favoriteDao.add(userId, itemId, LocalDateTime.now(clock));
        return Result.ok();
    }

    @Override
    public Result<Void> remove(long userId, long itemId) {
        favoriteDao.remove(userId, itemId);
        return Result.ok();
    }

    @Override
    public Result<Boolean> toggle(long userId, long itemId) {
        if (favoriteDao.exists(userId, itemId)) {
            favoriteDao.remove(userId, itemId);
            return Result.ok(false);
        }
        if (itemDao.findById(itemId).isEmpty()) {
            return Result.fail(ErrorCode.ITEM_NOT_FOUND, "物品不存在或已被删除");
        }
        favoriteDao.add(userId, itemId, LocalDateTime.now(clock));
        return Result.ok(true);
    }

    @Override
    public boolean isFavorited(long userId, long itemId) {
        return favoriteDao.exists(userId, itemId);
    }

    @Override
    public List<Item> listMine(long userId) {
        return favoriteDao.listItems(userId);
    }

    @Override
    public int count(long userId) {
        return favoriteDao.count(userId);
    }
}
