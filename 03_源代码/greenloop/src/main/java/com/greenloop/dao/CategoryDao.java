package com.greenloop.dao;

import java.util.List;
import java.util.Optional;

import com.greenloop.model.Category;

/** 分类表接口：由管理员后台维护分类。 */
public interface CategoryDao {

    Optional<Category> findById(long categoryId);

    List<Category> findAllEnabled();

    /** 全部分类，含已停用；管理员后台使用。 */
    List<Category> findAll();

    /** 新增分类，名称重复时抛异常。 */
    long insert(String name, int sortNo);

    /** 启用或停用分类；停用后不能再被选择，既有物品保留原分类。 */
    void updateEnabled(long categoryId, boolean enabled);
}
