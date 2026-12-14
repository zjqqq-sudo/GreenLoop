package com.greenloop.infra;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

/**
 * 事务模板（模板方法模式的最小实现）。
 *
 * <p>统一负责：打开连接、关闭自动提交、绑定到当前线程、执行、提交、异常回滚、释放连接。
 * 业务代码只需要提供“要做什么”，不需要重复写 try-catch-rollback。</p>
 */
public final class TransactionTemplate {

    public <T> T execute(Supplier<T> work) {
        try (Connection conn = DbManager.get().open()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            TxContext.bind(conn);
            try {
                T result = work.get();
                conn.commit();
                return result;
            } catch (RuntimeException e) {
                safeRollback(conn);
                throw e;
            } finally {
                TxContext.unbind();
                try {
                    conn.setAutoCommit(previousAutoCommit);
                } catch (SQLException ignored) {
                    // 连接即将关闭，此处失败不影响事务结果
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("事务执行失败：" + e.getMessage(), e);
        }
    }

    /** 无返回值的写操作。 */
    public void executeVoid(Runnable work) {
        execute(() -> {
            work.run();
            return null;
        });
    }

    private void safeRollback(Connection conn) {
        try {
            conn.rollback();
        } catch (SQLException e) {
            throw new DataAccessException("回滚失败，数据可能不一致：" + e.getMessage(), e);
        }
    }
}
