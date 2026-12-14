package com.greenloop.dao;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.greenloop.model.User;

/** 用户表的读写接口。所有实现必须把 SQLException 包装为 DataAccessException。 */
public interface UserDao {

    long insert(User user);

    Optional<User> findById(long userId);

    Optional<User> findByLoginName(String loginName);

    void updateLastLogin(long userId, LocalDateTime time);

    void updateSecret(long userId, String passwordHash, String salt);

    void updateStatus(long userId, String status);

    /** 全部用户，按注册时间倒序；管理员后台使用。 */
    List<User> findAll();

    /** 写入信用分（调用方负责裁剪到 0-150）。 */
    void updateCredit(long userId, int creditScore);

    int countAll();
}
