package com.greenloop.dao;

/**
 * 数据访问对象的装配入口。
 *
 * <p>服务层只依赖本接口，测试时可整体替换为内存实现，而不需要任何数据库。</p>
 */
public interface DaoFactory {

    UserDao userDao();

    ItemDao itemDao();

    CategoryDao categoryDao();

    FavoriteDao favoriteDao();

    CirculationRequestDao requestDao();

    ReviewDao reviewDao();

    CarbonRecordDao carbonRecordDao();

    StatsDao statsDao();
}
