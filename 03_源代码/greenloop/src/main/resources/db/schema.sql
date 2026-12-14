PRAGMA foreign_keys = ON;

-- ========== 1 用户 ==========
CREATE TABLE user (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    login_name    TEXT    NOT NULL COLLATE NOCASE,
    nick_name     TEXT    NOT NULL,
    password_hash TEXT    NOT NULL,
    salt          TEXT    NOT NULL,
    role          TEXT    NOT NULL DEFAULT 'STUDENT'
                          CHECK (role IN ('STUDENT', 'ADMIN')),
    credit_score  INTEGER NOT NULL DEFAULT 100
                          CHECK (credit_score BETWEEN 0 AND 150),
    status        TEXT    NOT NULL DEFAULT 'ACTIVE'
                          CHECK (status IN ('ACTIVE', 'DISABLED')),
    created_at    TEXT    NOT NULL,
    last_login_at TEXT
);
CREATE UNIQUE INDEX uk_user_login ON user (login_name);

-- ========== 2 分类 ==========
CREATE TABLE category (
    id       INTEGER PRIMARY KEY AUTOINCREMENT,
    name     TEXT    NOT NULL,
    sort_no  INTEGER NOT NULL DEFAULT 0,
    enabled  INTEGER NOT NULL DEFAULT 1 CHECK (enabled IN (0, 1)),
    CONSTRAINT uk_category_name UNIQUE (name)
);

-- ========== 3 物品 ==========
CREATE TABLE item (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    owner_id        INTEGER NOT NULL REFERENCES user (id) ON DELETE RESTRICT,
    category_id     INTEGER NOT NULL REFERENCES category (id) ON DELETE RESTRICT,
    title           TEXT    NOT NULL CHECK (length(trim(title)) BETWEEN 1 AND 60),
    description     TEXT    NOT NULL DEFAULT ''
                            CHECK (length(description) <= 500),
    price_cents     INTEGER NOT NULL DEFAULT 0
                            CHECK (price_cents BETWEEN 0 AND 9999900),
    condition_level INTEGER NOT NULL DEFAULT 3
                            CHECK (condition_level BETWEEN 1 AND 5),
    weight_g        INTEGER NOT NULL CHECK (weight_g BETWEEN 1 AND 20000),
    material        TEXT    NOT NULL
                            CHECK (material IN ('PAPER', 'PLASTIC', 'METAL',
                                                'FABRIC', 'ELECTRONIC', 'OTHER')),
    image_path      TEXT,
    status          TEXT    NOT NULL DEFAULT 'ON_SALE'
                            CHECK (status IN ('ON_SALE', 'LOCKED',
                                              'TRADED', 'OFF_SHELF')),
    off_shelf_reason TEXT,
    trade_count     INTEGER NOT NULL DEFAULT 0 CHECK (trade_count >= 0),
    view_count      INTEGER NOT NULL DEFAULT 0 CHECK (view_count >= 0),
    publish_at      TEXT    NOT NULL,
    update_at       TEXT    NOT NULL
);

-- ========== 4 物品标签 ==========
CREATE TABLE item_tag (
    item_id INTEGER NOT NULL REFERENCES item (id) ON DELETE CASCADE,
    tag     TEXT    NOT NULL CHECK (length(trim(tag)) BETWEEN 1 AND 12),
    PRIMARY KEY (item_id, tag)
);

-- ========== 5 收藏 ==========
CREATE TABLE favorite (
    user_id    INTEGER NOT NULL REFERENCES user (id) ON DELETE CASCADE,
    item_id    INTEGER NOT NULL REFERENCES item (id) ON DELETE CASCADE,
    created_at TEXT    NOT NULL,
    PRIMARY KEY (user_id, item_id)
);

-- ========== 6 流转申请 ==========
CREATE TABLE circulation_request (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    item_id      INTEGER NOT NULL REFERENCES item (id) ON DELETE RESTRICT,
    requester_id INTEGER NOT NULL REFERENCES user (id) ON DELETE RESTRICT,
    owner_id     INTEGER NOT NULL REFERENCES user (id) ON DELETE RESTRICT,
    message      TEXT    NOT NULL DEFAULT '' CHECK (length(message) <= 100),
    status       TEXT    NOT NULL DEFAULT 'PENDING'
                         CHECK (status IN ('PENDING', 'ACCEPTED', 'COMPLETED',
                                           'REJECTED', 'CANCELLED', 'EXPIRED')),
    reject_reason TEXT,
    created_at   TEXT    NOT NULL,
    respond_at   TEXT,
    finish_at    TEXT,
    CHECK (requester_id <> owner_id),
    CHECK (status NOT IN ('ACCEPTED', 'COMPLETED') OR respond_at IS NOT NULL),
    CHECK (status <> 'COMPLETED' OR finish_at IS NOT NULL),
    CHECK (status <> 'REJECTED'
           OR (reject_reason IS NOT NULL AND length(trim(reject_reason)) > 0))
);
-- 同一用户对同一物品最多一条进行中的申请
CREATE UNIQUE INDEX uk_request_active
    ON circulation_request (item_id, requester_id)
    WHERE status IN ('PENDING', 'ACCEPTED');

-- ========== 7 信用评价 ==========
CREATE TABLE review (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    request_id   INTEGER NOT NULL REFERENCES circulation_request (id) ON DELETE CASCADE,
    from_user_id INTEGER NOT NULL REFERENCES user (id) ON DELETE RESTRICT,
    to_user_id   INTEGER NOT NULL REFERENCES user (id) ON DELETE RESTRICT,
    direction    TEXT    NOT NULL
                         CHECK (direction IN ('REQUESTER_TO_OWNER',
                                              'OWNER_TO_REQUESTER')),
    score        INTEGER NOT NULL CHECK (score BETWEEN 1 AND 5),
    content      TEXT    NOT NULL DEFAULT '' CHECK (length(content) <= 200),
    created_at   TEXT    NOT NULL,
    CONSTRAINT uk_review_once UNIQUE (request_id, from_user_id)
);

-- ========== 8 碳减排记录 ==========
CREATE TABLE carbon_record (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    item_id      INTEGER NOT NULL REFERENCES item (id) ON DELETE RESTRICT,
    request_id   INTEGER NOT NULL REFERENCES circulation_request (id) ON DELETE CASCADE,
    weight_g     INTEGER NOT NULL CHECK (weight_g BETWEEN 1 AND 20000),
    material     TEXT    NOT NULL
                         CHECK (material IN ('PAPER', 'PLASTIC', 'METAL',
                                             'FABRIC', 'ELECTRONIC', 'OTHER')),
    factor       REAL    NOT NULL CHECK (factor > 0),
    reuse_ratio  REAL    NOT NULL DEFAULT 0.9
                         CHECK (reuse_ratio > 0 AND reuse_ratio <= 1),
    co2_saved_g  INTEGER NOT NULL CHECK (co2_saved_g >= 0),
    calc_at      TEXT    NOT NULL,
    CONSTRAINT uk_carbon_request UNIQUE (request_id)
);

-- ========== 9 操作日志 ==========
CREATE TABLE operation_log (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id     INTEGER REFERENCES user (id) ON DELETE SET NULL,
    action      TEXT    NOT NULL,
    target_type TEXT,
    target_id   INTEGER,
    detail      TEXT    NOT NULL DEFAULT '',
    result      TEXT    NOT NULL DEFAULT 'OK' CHECK (result IN ('OK', 'FAIL')),
    created_at  TEXT    NOT NULL
);

-- ========== 10 系统配置 ==========
CREATE TABLE system_config (
    cfg_key   TEXT PRIMARY KEY,
    cfg_value TEXT NOT NULL,
    remark    TEXT
);

-- ========== 11 结构版本 ==========
CREATE TABLE schema_version (
    version     INTEGER PRIMARY KEY,
    applied_at  TEXT NOT NULL,
    description TEXT NOT NULL
);

-- ========== 索引 ==========
CREATE INDEX idx_item_status_cat   ON item (status, category_id, publish_at DESC);
CREATE INDEX idx_item_owner        ON item (owner_id, status);
CREATE INDEX idx_item_price        ON item (price_cents);
CREATE INDEX idx_item_material     ON item (material);
CREATE INDEX idx_req_item_status   ON circulation_request (item_id, status);
CREATE INDEX idx_req_requester     ON circulation_request (requester_id, created_at DESC);
CREATE INDEX idx_req_owner         ON circulation_request (owner_id, status);
CREATE INDEX idx_review_to         ON review (to_user_id, created_at DESC);
CREATE INDEX idx_carbon_item       ON carbon_record (item_id);
CREATE INDEX idx_carbon_calc       ON carbon_record (calc_at);
CREATE INDEX idx_log_user_time     ON operation_log (user_id, created_at DESC);
CREATE INDEX idx_log_action        ON operation_log (action, created_at DESC);

INSERT INTO schema_version (version, applied_at, description)
VALUES (1, datetime('now', 'localtime'), 'V1 初始结构：用户、分类、物品、标签、收藏、申请、评价、减排、日志、配置');
