package com.greenloop.dao;

import java.util.List;

import com.greenloop.model.ItemStatus;
import com.greenloop.model.StatsRow;

/** 统计查询接口：只做聚合读，不修改任何数据。 */
public interface StatsDao {

    int countItems(ItemStatus status);

    int countFavorites();

    long totalCarbonSavedG();

    /** 各分类的流转件数与减排量，含流转数为 0 的分类。 */
    List<StatsRow> tradedByCategory();

    /** 各材料的减排量，按减排量倒序。 */
    List<StatsRow> carbonByMaterial();
}
