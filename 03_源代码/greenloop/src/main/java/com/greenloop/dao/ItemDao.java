package com.greenloop.dao;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.greenloop.model.Item;
import com.greenloop.model.ItemStatus;
import com.greenloop.model.SearchCondition;

/** 物品表的读写接口。 */
public interface ItemDao {

    long insert(Item item);

    void update(Item item);

    /**
     * 条件更新状态：只有当前状态等于 expected 时才更新。
     *
     * @return 受影响行数，为 0 说明状态已被他处改变
     */
    int updateStatus(long itemId, ItemStatus expected, ItemStatus target, String reason,
                     LocalDateTime now);

    Optional<Item> findById(long itemId);

    /** 查询某人的物品，status 为 null 时表示全部状态，按发布时间倒序。 */
    List<Item> findByOwner(long ownerId, ItemStatus status);

    int countByOwner(long ownerId, ItemStatus status);

    /**
     * 检索在架物品：按分类、关键词（标题/描述/标签模糊匹配）、价格区间过滤。
     * 检索模块使用。
     */
    List<Item> search(SearchCondition condition);

    /** 全平台物品列表，status 为 null 表示不限状态；供管理员后台使用。 */
    List<Item> findAll(ItemStatus status);

    /** 浏览数 +1，失败不影响主流程。 */
    void increaseViewCount(long itemId);
}
