-- 初始分类
INSERT INTO category (name, sort_no, enabled) VALUES
('教材教辅', 10, 1),
('文具办公', 20, 1),
('体育器材', 30, 1),
('数码配件', 40, 1),
('生活用品', 50, 1),
('衣物织物', 60, 1);

-- 初始管理员（密码哈希由程序首次启动时按 PasswordHasher 规则生成并覆盖，
-- 此处仅给出占位值，禁止直接用于生产）
INSERT INTO user (login_name, nick_name, password_hash, salt, role,
                  credit_score, status, created_at)
VALUES ('admin', '系统管理员', 'TO_BE_GENERATED', 'TO_BE_GENERATED', 'ADMIN',
        100, 'ACTIVE', datetime('now', 'localtime'));

-- 系统配置：材料排放因子（kgCO2e/kg）与复用系数
INSERT INTO system_config (cfg_key, cfg_value, remark) VALUES
('factor.PAPER',      '1.30', '纸张/教材生产阶段排放因子，课程统一口径'),
('factor.PLASTIC',    '2.00', '塑料制品排放因子'),
('factor.METAL',      '3.50', '金属制品排放因子'),
('factor.FABRIC',     '2.80', '织物制品排放因子'),
('factor.ELECTRONIC', '8.00', '电子整机按重量折算的混合因子'),
('factor.OTHER',      '2.50', '无法归类时的保守默认值'),
('carbon.reuseRatio', '0.90', '复用折算系数 η'),
('request.expireDays','7',    '待确认申请自动关闭天数'),
('review.windowDays', '14',   '完成流转后的可评价天数'),
('page.defaultSize',  '20',   '列表默认每页条数');
