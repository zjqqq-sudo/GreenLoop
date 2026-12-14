package com.greenloop.dao;

import java.time.LocalDateTime;
import java.util.List;

import com.greenloop.model.Item;

/** 收藏表接口：收藏是“关注”，不影响物品状态。 */
public interface FavoriteDao {

    void add(long userId, long itemId, LocalDateTime now);

    void remove(long userId, long itemId);

    boolean exists(long userId, long itemId);

    /** 我收藏的物品，按收藏时间倒序；已删除的物品不返回。 */
    List<Item> listItems(long userId);

    int count(long userId);

    int countAll();
}
