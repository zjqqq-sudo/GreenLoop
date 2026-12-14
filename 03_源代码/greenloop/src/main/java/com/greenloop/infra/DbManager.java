package com.greenloop.infra;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 数据库连接入口（单例）。
 *
 * <p>使用单例的正当理由是：SQLite 文件锁要求同一进程内的写入被集中调度，
 * 若各处自行 DriverManager.getConnection，忙等与 PRAGMA 策略将无法统一。</p>
 *
 * <p>每次打开连接后立即执行四条 PRAGMA：外键、WAL、忙等超时、同步级别。
 * 顺序固定，其中外键在 SQLite 中默认关闭，最容易被忽略。</p>
 */
public final class DbManager {

    private static final String[] PRAGMAS = {
            "PRAGMA foreign_keys = ON",
            "PRAGMA journal_mode = WAL",
            "PRAGMA busy_timeout = 5000",
            "PRAGMA synchronous = NORMAL"
    };

    private static volatile DbManager instance;

    private final String url;

    private DbManager(String dbPath) {
        this.url = "jdbc:sqlite:" + dbPath;
    }

    /** 初始化唯一实例，重复调用且路径相同时直接复用。 */
    public static synchronized DbManager init(String dbPath) {
        if (dbPath == null || dbPath.isBlank()) {
            throw new ConfigException("数据库路径不能为空");
        }
        if (instance == null) {
            instance = new DbManager(dbPath);
        }
        return instance;
    }

    /** 测试专用：重置实例并指向新的数据库文件。 */
    public static synchronized void resetForTest(String dbPath) {
        instance = new DbManager(dbPath);
    }

    public static DbManager get() {
        if (instance == null) {
            throw new ConfigException("数据库尚未初始化，请先调用 DbManager.init(path)");
        }
        return instance;
    }

    public String getUrl() {
        return url;
    }

    /** 打开一条已完成 PRAGMA 设置的连接，调用方负责关闭。 */
    public Connection open() {
        try {
            Connection conn = DriverManager.getConnection(url);
            try (Statement st = conn.createStatement()) {
                for (String pragma : PRAGMAS) {
                    st.execute(pragma);
                }
            }
            return conn;
        } catch (SQLException e) {
            throw new DataAccessException("打开数据库失败：" + e.getMessage(), e);
        }
    }
}
