# GreenLoop 源码工程

低碳校园资源循环流转桌面系统 · v1.0.0

## 一、工程说明

Maven 单模块工程，Java 11 语法级别，编译与测试在 JDK 21.0.10 上验证通过。

| 项 | 值 |
|---|---|
| 主源文件 | 86 个（`src/main/java`） |
| 测试文件 | 9 个（`src/test/java`），共 59 个用例 |
| 依赖 | sqlite-jdbc 3.46.1.3、JUnit Jupiter 5.10.2 |
| 打包 | jar-plugin 3.4.1 + shade-plugin 3.5.3，产出内嵌驱动的 `GreenLoop-1.0.0.jar` |

## 二、构建与运行

```bash
mvn -B clean test                                    # 只跑测试
mvn -B clean package                                 # 测试 + 打包
java -jar target/GreenLoop-1.0.0.jar                 # 启动图形界面
java -jar target/GreenLoop-1.0.0.jar --selftest x.db # 无界面自检：建库建表并回读校验
```

- 首次构建需联网下载依赖（离线 `-o` 会因插件缺失失败）。
- 必须指向 JDK 而非 JRE，否则报 `No compiler is provided in this environment`。
- Windows 命令行若把 `-Dfile.encoding=UTF-8` 拆成错误参数，改用 `JAVA_TOOL_OPTIONS`。
- 内存紧张的机器：`MAVEN_OPTS=-Xms32m -Xmx448m -XX:+UseSerialGC`，测试加 `-DargLine=-Xmx320m`。

## 三、目录结构

```
greenloop/
├─ pom.xml                        版本 1.0.0、surefire、jar、shade、resources 配置
├─ src/main/java/com/greenloop/
│  ├─ app/    GreenLoopApp（GUI 入口）、AppAssembly（组合根）、Bootstrap（冒烟）
│  ├─ ui/     Theme、UiUtil、PopupDialog、SegmentedTabs、AppContext、Refreshable，
│  │          LoginFrame、MainFrame、BrowsePanel、MyItemsPanel、FavoritesPanel、
│  │          FlowPanel、ProfilePanel、StatsPanel、AdminPanel，
│  │          ItemDetailDialog、ItemEditorDialog、ReviewDialog
│  ├─ service/ Auth、Item、Favorite、Flow、Review、Stats、Admin 七组接口与默认实现
│  ├─ dao/     7 组 DAO 接口 + Jdbc 实现 + DaoFactory/SqliteDaoFactory
│  ├─ model/   User、Item、ItemForm、CirculationRequest、Review、StatsRow 与各类枚举
│  ├─ infra/   DbManager、TransactionTemplate、TxContext、SchemaInitializer、异常体系
│  └─ util/    Result、ErrorCode、PasswordHasher、Validator、TimeFormats
├─ src/main/resources/db/         schema.sql、seed.sql
├─ src/test/java/com/greenloop/
│  ├─ integration/                CirculationFlow / FlowGuard / Admin 三个集成测试类（16 例）
│  ├─ dao/ model/ service/ util/  单元测试（43 例）
│  └─ TestDb.java                 每个用例独立临时库
└─ tools/                         不参与打包的开发辅助工具
   ├─ preview/                     演示数据播种 + 界面截图
   └─ seed/DemoSeed.java           生成交付程序自带的演示库（8 名学生 / 16 件物品 / 9 条申请）
```

## 四、测试

| 层次 | 类 | 用例数 | 关注点 |
|---|---|---|---|
| 单元 | ItemTest / AuthServiceTest / ItemServiceTest / JdbcItemDaoTest / PasswordHasherTest | 43 | 领域校验、密码哈希、DAO 条件更新与事务 |
| 集成 | CirculationFlowIntegrationTest | 4 | 五模块闭环、信用分、统计口径、CSV |
| 集成 | FlowGuardIntegrationTest | 7 | 越权、重复申请、非法状态迁移、撤回 |
| 集成 | AdminIntegrationTest | 5 | 停用账号、越权保护、强制下架、分类维护 |

集成测试全部经 `AppAssembly.assemble(dbPath)` 装配真实对象图，不 mock 任何 service/dao，断言直接读库与领域对象，因此能暴露跨模块不一致。执行前统一 `DbManager.resetForTest(dbPath)`，避免单例沿用上一个库。

## 五、设计模式

- **单例**：`DbManager` 持有连接串与 PRAGMA 策略（外键、WAL、超时）。
- **模板方法**：`AbstractJdbcDao` 固定“开连接 → 绑参 → 映射 → 关闭”骨架。
- **工厂**：`DaoFactory` / `SqliteDaoFactory` 集中装配 DAO，服务层依赖接口。
- **事务模板**：`TransactionTemplate` 支持嵌套与回滚，交付链路（物品状态 + 请求状态 + 碳记录 + 信用分）同事务完成。
- **策略式渲染**：`Theme.styleTable` 按“隔行 / 悬停 / 选中 / 状态着色”组合两个 `TableCellRenderer`，页面只声明列宽与状态列索引。
- **组合根**：`AppAssembly.assemble` 是唯一装配点，GUI 与测试共用；`GreenLoopApp` 只做“装主题 + 开窗口”。

## 六、界面与交互约定

- 色板：背景 `#F3F6FA`、卡片 `#FFFFFF`、主色 `#6E93B8`、边框 `#DCE4ED`、隔行 `#F8FAFD`
- 字体：按 `Microsoft YaHei UI / 微软雅黑 / PingFang SC` 顺序探测，避免中文回落宋体
- 表格：表头 38px、行高 36px、单元格左右留白 16px、隔行底色 + 整行悬停
- 弹窗：无系统标题栏，自绘圆角卡片 + 投影，打开淡入并上浮 16px（16ms/帧），Esc 关闭，标题栏可拖动
- 按钮：内部自绘填充色，不读 `getBackground()`，避免被 LAF 默认色污染

## 七、静态走查发现并修复的问题

1. `MainFrame.NavButton.setSelected(boolean)` 与 `AbstractButton.setSelected` 冲突（降级访问权限）→ 改名 `setActive`。
2. `Theme.metric(int, ...)` 参数类型不匹配 → 统一 `String.valueOf(...)`。
3. `SchemaInitializer` 运行期报缺资源 `/db/schema.sql` → 构建需把 `src/main/resources` 复制进 `target/classes`（pom 已配置 resources）。
4. `SegmentedTabs` 用 `BorderLayout` 承载带 key 的 `add`，抛 `unknown constraint` → 改 `CardLayout`。
5. 按钮发灰发黑 → 根因是读 `getBackground()` 被 LAF 污染，并误用 `new Color(0x00000000)`（单参构造是不透明黑）→ 改内部 `fill` + `new Color(0,0,0,0)`。
6. `JTabbedPane` 默认蓝选项卡破坏主题 → 自写分段选择器。
7. 表格文字贴边、时间列被压成省略号 → 调整行高与内边距 + 显式列宽 + `minWidth`。
8. 详情弹窗“发布时间”末位被裁掉半个字 → 值标签改为占满剩余宽度后右对齐，并留 6px 右内边距。
9. 昵称缓存与管理员越权（集成测试暴露）→ `AppContext.nickOf` 缓存未命中回查；`setUserEnabled` 增加 `requireAdmin`。

## 八、已知偏差与限制

1. `model` 依赖 `infra` 的异常类，与“模型只依赖 JDK”的表述不完全一致，属构造即校验的取舍。
2. 申请超时自动关闭（`request.expireDays`）已在配置预留，未接定时任务。
3. 物品图片仅保存路径字段，界面未做缩略图预览。
4. 检索为 `LIKE` 匹配，未做分词与相关性排序。
