package com.greenloop.model;

import java.time.LocalDateTime;

/**
 * 用户实体（不可变快照）。
 *
 * <p>表示不变性：loginName 4-20 位；nickName 1-20 位；creditScore 0-150；
 * 密码只以哈希与盐的形式存在，实体不持有明文。</p>
 */
public final class User {

    private final long id;
    private final String loginName;
    private final String nickName;
    private final String passwordHash;
    private final String salt;
    private final Role role;
    private final int creditScore;
    private final AccountStatus status;
    private final LocalDateTime createdAt;
    private final LocalDateTime lastLoginAt;

    public User(long id, String loginName, String nickName, String passwordHash, String salt,
                Role role, int creditScore, AccountStatus status,
                LocalDateTime createdAt, LocalDateTime lastLoginAt) {
        this.id = id;
        this.loginName = Checks.text(loginName, "登录名", 4, 20);
        this.nickName = Checks.text(nickName, "昵称", 1, 20);
        this.passwordHash = Checks.notNull(passwordHash, "密码哈希");
        this.salt = Checks.notNull(salt, "盐");
        this.role = Checks.notNull(role, "角色");
        this.creditScore = Checks.range(creditScore, "信用分", 0, 150);
        this.status = Checks.notNull(status, "账号状态");
        this.createdAt = Checks.notNull(createdAt, "注册时间");
        this.lastLoginAt = lastLoginAt;
    }

    /** 构造一个尚未入库的新账号，id 为 0、信用分 100、状态 ACTIVE。 */
    public static User newStudent(String loginName, String nickName, String passwordHash,
                                  String salt, LocalDateTime now) {
        return new User(0L, loginName, nickName, passwordHash, salt,
                Role.STUDENT, 100, AccountStatus.ACTIVE, now, null);
    }

    public long getId() {
        return id;
    }

    public String getLoginName() {
        return loginName;
    }

    public String getNickName() {
        return nickName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getSalt() {
        return salt;
    }

    public Role getRole() {
        return role;
    }

    public int getCreditScore() {
        return creditScore;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getLastLoginAt() {
        return lastLoginAt;
    }

    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public User withId(long newId) {
        return new User(newId, loginName, nickName, passwordHash, salt, role, creditScore, status,
                createdAt, lastLoginAt);
    }

    public User withLastLogin(LocalDateTime time) {
        return new User(id, loginName, nickName, passwordHash, salt, role, creditScore, status,
                createdAt, time);
    }

    public User withSecret(String newHash, String newSalt) {
        return new User(id, loginName, nickName, newHash, newSalt, role, creditScore, status,
                createdAt, lastLoginAt);
    }
}
