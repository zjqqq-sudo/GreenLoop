package com.greenloop.service;

import java.util.List;

import com.greenloop.model.Category;
import com.greenloop.model.Item;
import com.greenloop.model.ItemStatus;
import com.greenloop.model.UserSnapshot;
import com.greenloop.util.Result;

/** 管理员后台服务：用户管理、违规物品下架、分类维护。 */
public interface AdminService {

    List<UserSnapshot> listUsers();

    /** 启用或停用账号；不能停用自己，也不能停用其他管理员。 */
    Result<Void> setUserEnabled(long operatorId, long userId, boolean enabled);

    List<Item> listAllItems(ItemStatus status);

    /** 管理员强制下架在架物品，需填写理由。 */
    Result<Void> forceOffShelf(long itemId, String reason);

    List<Category> listCategories();

    Result<Long> addCategory(String name, int sortNo);

    Result<Void> setCategoryEnabled(long categoryId, boolean enabled);
}
