package com.greenloop.service;

import com.greenloop.model.UserSnapshot;
import com.greenloop.util.Result;

/** 账号与登录服务。 */
public interface AuthService {

    /**
     * 注册。
     * requires 登录名 4-20 位且未被占用；密码 8-32 位且含字母与数字；昵称 1-20 位。
     * effects 写入加盐哈希后的账号，角色为 STUDENT，信用分 100，返回新用户 id。
     */
    Result<Long> register(String loginName, String rawPassword, String nickName);

    /**
     * 登录。
     * effects 成功返回用户快照并更新最近登录时间；失败不区分账号不存在与密码错误。
     */
    Result<UserSnapshot> login(String loginName, String rawPassword);

    /**
     * 修改本人密码。
     * requires 原密码正确；新密码满足强度且与原密码不同。
     */
    Result<Void> changePassword(long userId, String oldRaw, String newRaw);
}
