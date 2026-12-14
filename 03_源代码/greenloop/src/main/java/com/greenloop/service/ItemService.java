package com.greenloop.service;

import java.util.List;

import com.greenloop.model.Item;
import com.greenloop.model.ItemForm;
import com.greenloop.model.ItemStatus;
import com.greenloop.model.SearchCondition;
import com.greenloop.util.Result;

/** 物品管理服务。 */
public interface ItemService {

    /** 发布物品，返回新物品 id。 */
    Result<Long> publish(long ownerId, ItemForm form);

    /** 修改本人发布的在架物品。 */
    Result<Void> update(long itemId, long operatorId, ItemForm form);

    /** 下架本人发布的在架物品。 */
    Result<Void> offShelf(long itemId, long operatorId);

    /** 重新上架本人已下架的物品。 */
    Result<Void> reOnSale(long itemId, long operatorId);

    /** 按 id 查询物品快照。 */
    Result<Item> getById(long itemId);

    /** 查询某人的物品列表，status 为 null 表示全部。 */
    List<Item> listMine(long ownerId, ItemStatus status);

    /** 检索在架物品（分类 + 关键词 + 价格区间）。 */
    List<Item> search(SearchCondition condition);

    /** 仅供流转模块在事务 T1 内调用：把在架物品置为锁定。 */
    void lockItem(long itemId);

    /** 仅供流转模块在事务 T2 内调用：把锁定物品置为已流转。 */
    void markTraded(long itemId);
}
