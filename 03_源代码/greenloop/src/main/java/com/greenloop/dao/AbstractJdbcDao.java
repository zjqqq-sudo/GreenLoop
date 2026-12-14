package com.greenloop.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import com.greenloop.infra.DataAccessException;
import com.greenloop.infra.DbManager;
import com.greenloop.infra.TransactionSupport;

/**
 * JDBC DAO 基类：统一连接获取、异常包装与资源关闭（模板方法）。
 *
 * <p>存在事务绑定时复用事务连接且不关闭；没有则自行开关连接。
 * 子类只写 SQL 与结果集映射，从而把“忘记关闭资源”这类缺陷从整个数据层消除。</p>
 */
public abstract class AbstractJdbcDao {

    protected interface SqlWork<T> {
        T run(Connection conn) throws SQLException;
    }

    protected final <T> T withConnection(SqlWork<T> work) {
        Connection bound = TransactionSupport.currentConnection();
        boolean owned = bound == null;
        Connection conn = null;
        try {
            conn = owned ? DbManager.get().open() : bound;
            return work.run(conn);
        } catch (SQLException e) {
            throw new DataAccessException("数据库操作失败：" + e.getMessage(), e);
        } finally {
            if (owned && conn != null) {
                try {
                    conn.close();
                } catch (SQLException ignored) {
                    // 关闭失败不影响已完成的读写结果
                }
            }
        }
    }

    protected static int executeUpdate(Connection conn, String sql, Object... args)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, args);
            return ps.executeUpdate();
        }
    }

    protected static long executeInsert(Connection conn, String sql, Object... args)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, args);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            return 0L;
        }
    }

    protected static void bind(PreparedStatement ps, Object... args) throws SQLException {
        for (int i = 0; i < args.length; i++) {
            ps.setObject(i + 1, args[i]);
        }
    }
}
