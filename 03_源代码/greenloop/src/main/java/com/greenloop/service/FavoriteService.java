package com.greenloop.service;

import java.util.List;

import com.greenloop.model.Item;
import com.greenloop.util.Result;

/** 收藏服务：收藏与取消收藏均为幂等操作。 */
public interface FavoriteService {

    Result<Void> add(long userId, long itemId);

    Result<Void> remove(long userId, long itemId);

    /** 切换收藏状态，返回切换后是否已收藏。 */
    Result<Boolean> toggle(long userId, long itemId);

    boolean isFavorited(long userId, long itemId);

    List<Item> listMine(long userId);

    int count(long userId);
}
