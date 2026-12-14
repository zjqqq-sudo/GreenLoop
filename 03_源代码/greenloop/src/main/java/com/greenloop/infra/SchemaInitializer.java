package com.greenloop.infra;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 首次启动时建库：读取 classpath 下的 schema.sql 与 seed.sql 并整体执行。
 *
 * <p>以“schema_version 表是否存在”判断是否已初始化；已初始化的库不会被重复写入，
 * 避免覆盖用户数据。</p>
 */
public final class SchemaInitializer {

    private static final String SCHEMA = "/db/schema.sql";
    private static final String SEED = "/db/seed.sql";

    private SchemaInitializer() {
    }

    public static void initializeIfNeeded(String dbPath) {
        try {
            Path path = Path.of(dbPath);
            Path parent = path.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException e) {
            throw new ConfigException("无法创建数据目录：" + e.getMessage());
        }
        if (isInitialized()) {
            return;
        }
        runScript(SCHEMA);
        runScript(SEED);
    }

    private static boolean isInitialized() {
        try (Connection conn = DbManager.get().open();
             Statement st = conn.createStatement()) {
            st.executeQuery("SELECT version FROM schema_version LIMIT 1").close();
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    private static void runScript(String resource) {
        String sql = read(resource);
        try (Connection conn = DbManager.get().open();
             Statement st = conn.createStatement()) {
            for (String statement : splitStatements(sql)) {
                if (!statement.isBlank()) {
                    st.execute(statement);
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("执行脚本 " + resource + " 失败：" + e.getMessage(), e);
        }
    }

    private static String read(String resource) {
        try (InputStream in = SchemaInitializer.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new ConfigException("缺少资源文件：" + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ConfigException("读取资源失败：" + resource);
        }
    }

    /** 按分号切分语句，跳过注释行；本项目脚本中不含分号出现在字符串字面量内的情况。 */
    static java.util.List<String> splitStatements(String sql) {
        StringBuilder cleaned = new StringBuilder();
        for (String line : sql.split("\n")) {
            String t = line.trim();
            if (t.startsWith("--") || t.isEmpty()) {
                continue;
            }
            int comment = t.indexOf("--");
            cleaned.append(comment >= 0 ? t.substring(0, comment) : t).append('\n');
        }
        return java.util.Arrays.stream(cleaned.toString().split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(java.util.stream.Collectors.toList());
    }
}
