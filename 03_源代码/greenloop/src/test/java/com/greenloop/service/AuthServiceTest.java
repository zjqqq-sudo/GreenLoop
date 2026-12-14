package com.greenloop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Clock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.greenloop.TestDb;
import com.greenloop.dao.SqliteDaoFactory;
import com.greenloop.dao.UserDao;
import com.greenloop.infra.AuthException;
import com.greenloop.infra.ValidationException;
import com.greenloop.model.User;
import com.greenloop.util.ErrorCode;
import com.greenloop.util.PasswordHasher;
import com.greenloop.util.Result;

class AuthServiceTest {

    @TempDir
    Path tempDir;

    private UserDao userDao;
    private AuthService auth;

    @BeforeEach
    void setUp() {
        TestDb.init(tempDir, "auth.db");
        SqliteDaoFactory factory = new SqliteDaoFactory();
        userDao = factory.userDao();
        auth = new DefaultAuthService(userDao, new PasswordHasher(),
                Clock.systemDefaultZone());
    }

    @Test
    @DisplayName("合法输入注册成功，且可以立即登录")
    void register_validInput_canLogin() {
        Result<Long> registered = auth.register("stu_001", "Passw0rd2026", "同学甲");
        assertTrue(registered.isOk());
        assertTrue(registered.getData() > 0);

        Result<?> login = auth.login("stu_001", "Passw0rd2026");
        assertTrue(login.isOk());
    }

    @Test
    @DisplayName("重复登录名被拒绝，返回 NAME_TAKEN")
    void register_duplicateName_rejected() {
        auth.register("stu_001", "Passw0rd2026", "同学甲");
        Result<Long> again = auth.register("STU_001", "Passw0rd2026", "同学乙");
        assertFalse(again.isOk());
        assertEquals(ErrorCode.NAME_TAKEN, again.getCode());
    }

    @Test
    @DisplayName("密码过短或纯数字抛校验异常")
    void register_weakPassword_throws() {
        assertThrows(ValidationException.class, () -> auth.register("stu_002", "1234", "同学"));
        assertThrows(ValidationException.class,
                () -> auth.register("stu_002", "12345678", "同学"));
    }

    @Test
    @DisplayName("登录名格式不合法抛校验异常")
    void register_badLoginName_throws() {
        assertThrows(ValidationException.class, () -> auth.register("a b", "Passw0rd2026", "同学"));
        assertThrows(ValidationException.class, () -> auth.register("stu", "Passw0rd2026", "同学"));
    }

    @Test
    @DisplayName("密码错误与账号不存在返回同一错误码，避免账号探测")
    void login_wrongPassword_andUnknownUser_shareCode() {
        auth.register("stu_003", "Passw0rd2026", "同学丙");
        Result<?> wrong = auth.login("stu_003", "Wrong2026x");
        Result<?> unknown = auth.login("stu_999", "Passw0rd2026");
        assertFalse(wrong.isOk());
        assertFalse(unknown.isOk());
        assertEquals(ErrorCode.AUTH_FAILED, wrong.getCode());
        assertEquals(ErrorCode.AUTH_FAILED, unknown.getCode());
        assertEquals(wrong.getMessage(), unknown.getMessage());
    }

    @Test
    @DisplayName("被停用的账号无法登录")
    void login_disabledAccount_returnsAuthDisabled() {
        long id = auth.register("stu_004", "Passw0rd2026", "同学丁").getData();
        userDao.updateStatus(id, "DISABLED");
        Result<?> login = auth.login("stu_004", "Passw0rd2026");
        assertFalse(login.isOk());
        assertEquals(ErrorCode.AUTH_DISABLED, login.getCode());
    }

    @Test
    @DisplayName("修改密码时原密码错误抛 AuthException")
    void changePassword_wrongOld_throws() {
        long id = auth.register("stu_005", "Passw0rd2026", "同学戊").getData();
        assertThrows(AuthException.class, () -> auth.changePassword(id, "Wrong2026x", "NewPass2026"));
    }

    @Test
    @DisplayName("新密码与原密码相同被拒绝")
    void changePassword_sameAsOld_rejected() {
        long id = auth.register("stu_006", "Passw0rd2026", "同学己").getData();
        assertThrows(AuthException.class, () -> auth.changePassword(id, "Passw0rd2026", "Passw0rd2026"));
    }

    @Test
    @DisplayName("改密后旧密码失效、新密码可用")
    void changePassword_oldInvalidNewValid() {
        long id = auth.register("stu_007", "Passw0rd2026", "同学庚").getData();
        auth.changePassword(id, "Passw0rd2026", "NewPass2026");
        assertFalse(auth.login("stu_007", "Passw0rd2026").isOk());
        assertTrue(auth.login("stu_007", "NewPass2026").isOk());
    }

    @Test
    @DisplayName("数据库中不保存明文密码")
    void register_passwordIsHashedInStorage() {
        long id = auth.register("stu_008", "Passw0rd2026", "同学辛").getData();
        User stored = userDao.findById(id).orElseThrow();
        assertNotEquals("Passw0rd2026", stored.getPasswordHash());
        assertFalse(stored.getPasswordHash().contains("Passw0rd2026"));
        assertNotEquals(stored.getSalt(), "");
    }
}
