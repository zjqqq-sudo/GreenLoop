package com.greenloop.model;

/** 供界面与统计使用的只读用户视图，不含密码哈希与盐，避免敏感字段随对象扩散。 */
public final class UserSnapshot {

    private final long id;
    private final String loginName;
    private final String nickName;
    private final Role role;
    private final int creditScore;
    private final boolean active;

    public UserSnapshot(long id, String loginName, String nickName, Role role,
                        int creditScore, boolean active) {
        this.id = id;
        this.loginName = loginName;
        this.nickName = nickName;
        this.role = role;
        this.creditScore = creditScore;
        this.active = active;
    }

    public static UserSnapshot of(User user) {
        return new UserSnapshot(user.getId(), user.getLoginName(), user.getNickName(),
                user.getRole(), user.getCreditScore(), user.isActive());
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

    public Role getRole() {
        return role;
    }

    public int getCreditScore() {
        return creditScore;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
