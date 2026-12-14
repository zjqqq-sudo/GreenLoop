package com.greenloop.infra;

import java.sql.Connection;

/**
 * 对事务连接绑定的对外访问入口。
 *
 * <p>DAO 需要知道当前是否有事务在进行，但不应直接接触线程局部变量的细节，
 * 因此由基础设施层提供只读方法。</p>
 */
public final class TransactionSupport {

    private TransactionSupport() {
    }

    public static Connection currentConnection() {
        return TxContext.current();
    }
}
