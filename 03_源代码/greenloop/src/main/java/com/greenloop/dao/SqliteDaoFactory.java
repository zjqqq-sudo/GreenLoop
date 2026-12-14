package com.greenloop.dao;

/** SQLite 实现装配：DAO 无状态，可安全复用同一实例。 */
public final class SqliteDaoFactory implements DaoFactory {

    private final UserDao userDao = new JdbcUserDao();
    private final ItemDao itemDao = new JdbcItemDao();
    private final CategoryDao categoryDao = new JdbcCategoryDao();
    private final FavoriteDao favoriteDao = new JdbcFavoriteDao(itemDao);
    private final CirculationRequestDao requestDao = new JdbcCirculationRequestDao();
    private final ReviewDao reviewDao = new JdbcReviewDao();
    private final CarbonRecordDao carbonRecordDao = new JdbcCarbonRecordDao();
    private final StatsDao statsDao = new JdbcStatsDao();

    @Override
    public UserDao userDao() {
        return userDao;
    }

    @Override
    public ItemDao itemDao() {
        return itemDao;
    }

    @Override
    public CategoryDao categoryDao() {
        return categoryDao;
    }

    @Override
    public FavoriteDao favoriteDao() {
        return favoriteDao;
    }

    @Override
    public CirculationRequestDao requestDao() {
        return requestDao;
    }

    @Override
    public ReviewDao reviewDao() {
        return reviewDao;
    }

    @Override
    public CarbonRecordDao carbonRecordDao() {
        return carbonRecordDao;
    }

    @Override
    public StatsDao statsDao() {
        return statsDao;
    }
}
