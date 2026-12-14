package com.greenloop;

import java.nio.file.Path;

import com.greenloop.infra.DbManager;
import com.greenloop.infra.SchemaInitializer;

/** 测试用数据库：每个用例一个独立文件库，通过 schema.sql 与 seed.sql 建库。 */
public final class TestDb {

    private TestDb() {
    }

    public static String init(Path dir, String fileName) {
        String path = dir.resolve(fileName).toAbsolutePath().toString();
        DbManager.resetForTest(path);
        SchemaInitializer.initializeIfNeeded(path);
        return path;
    }
}
