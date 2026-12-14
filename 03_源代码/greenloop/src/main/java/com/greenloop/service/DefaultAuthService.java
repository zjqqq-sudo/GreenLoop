package com.greenloop.service;

import java.time.LocalDateTime;
import java.util.Optional;

import com.greenloop.dao.UserDao;
import com.greenloop.infra.AuthException;
import com.greenloop.model.User;
import com.greenloop.model.UserSnapshot;
import com.greenloop.util.ErrorCode;
import com.greenloop.util.PasswordHasher;
import com.greenloop.util.Result;
import com.greenloop.util.Validator;

/** 账号服务的默认实现。密码只以哈希与盐的形式落库。 */
public class DefaultAuthService implements AuthService {

    private final UserDao userDao;
    private final PasswordHasher hasher;
    private final java.time.Clock clock;

    public DefaultAuthService(UserDao userDao, PasswordHasher hasher, java.time.Clock clock) {
        this.userDao = userDao;
        this.hasher = hasher;
        this.clock = clock;
    }

    @Override
    public Result<Long> register(String loginName, String rawPassword, String nickName) {
        String name = Validator.loginName(loginName);
        Validator.password(rawPassword);
        String nick = Validator.nickName(nickName);

        Optional<User> exists = userDao.findByLoginName(name);
        if (exists.isPresent()) {
            return Result.fail(ErrorCode.NAME_TAKEN, "该登录名已被占用，请更换一个");
        }
        String salt = hasher.newSalt();
        String hash = hasher.hash(rawPassword, salt);
        User user = User.newStudent(name, nick, hash, salt, LocalDateTime.now(clock));
        long id = userDao.insert(user);
        return Result.ok(id);
    }

    @Override
    public Result<UserSnapshot> login(String loginName, String rawPassword) {
        String name = loginName == null ? "" : loginName.trim();
        String raw = rawPassword == null ? "" : rawPassword;
        if (name.isEmpty() || raw.isEmpty()) {
            return Result.fail(ErrorCode.AUTH_FAILED, "登录名或密码不正确");
        }
        Optional<User> found = userDao.findByLoginName(name);
        if (found.isEmpty()) {
            return Result.fail(ErrorCode.AUTH_FAILED, "登录名或密码不正确");
        }
        User user = found.get();
        if (!user.isActive()) {
            return Result.fail(ErrorCode.AUTH_DISABLED, "该账号已被停用，请联系管理员");
        }
        if (!hasher.matches(raw, user.getSalt(), user.getPasswordHash())) {
            return Result.fail(ErrorCode.AUTH_FAILED, "登录名或密码不正确");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        userDao.updateLastLogin(user.getId(), now);
        return Result.ok(UserSnapshot.of(user.withLastLogin(now)));
    }

    @Override
    public Result<Void> changePassword(long userId, String oldRaw, String newRaw) {
        Validator.password(newRaw);
        Optional<User> found = userDao.findById(userId);
        if (found.isEmpty()) {
            throw new AuthException(ErrorCode.AUTH_FAILED, "账号不存在");
        }
        User user = found.get();
        if (!hasher.matches(oldRaw == null ? "" : oldRaw, user.getSalt(), user.getPasswordHash())) {
            throw new AuthException("原密码不正确");
        }
        if (oldRaw.equals(newRaw)) {
            throw new AuthException("新密码不能与原密码相同");
        }
        String salt = hasher.newSalt();
        userDao.updateSecret(userId, hasher.hash(newRaw, salt), salt);
        return Result.ok();
    }
}
