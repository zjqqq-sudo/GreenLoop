package com.greenloop.infra;

import java.sql.Connection;

/**
 * 事务连接绑定。
 *
 * <p>事务模板把连接放入当前线程，DAO 优先取出这条连接，从而让多个 DAO 调用落在同一个事务里；
 * 没有绑定时 DAO 自己开关连接，单条语句自然自洽。</p>
 */
final class TxContext {

    private static final ThreadLocal<Connection> CURRENT = new ThreadLocal<>();

    private TxContext() {
    }

    static Connection current() {
        return CURRENT.get();
    }

    static void bind(Connection conn) {
        CURRENT.set(conn);
    }

    static void unbind() {
        CURRENT.remove();
    }
}
