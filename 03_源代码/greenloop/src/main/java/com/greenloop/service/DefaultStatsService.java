package com.greenloop.service;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import com.greenloop.dao.CirculationRequestDao;
import com.greenloop.dao.ItemDao;
import com.greenloop.dao.StatsDao;
import com.greenloop.dao.UserDao;
import com.greenloop.infra.DataAccessException;
import com.greenloop.model.FlowStatus;
import com.greenloop.model.ItemStatus;
import com.greenloop.model.StatsRow;
import com.greenloop.model.StatsSummary;

/** 统计服务的默认实现。 */
public class DefaultStatsService implements StatsService {

    private static final DateTimeFormatter NAME_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final StatsDao statsDao;
    private final ItemDao itemDao;
    private final UserDao userDao;
    private final CirculationRequestDao requestDao;

    public DefaultStatsService(StatsDao statsDao, ItemDao itemDao, UserDao userDao,
                               CirculationRequestDao requestDao) {
        this.statsDao = statsDao;
        this.itemDao = itemDao;
        this.userDao = userDao;
        this.requestDao = requestDao;
    }

    @Override
    public StatsSummary summary() {
        return new StatsSummary(
                statsDao.countItems(null),
                statsDao.countItems(ItemStatus.ON_SALE),
                statsDao.countItems(ItemStatus.TRADED),
                statsDao.countItems(ItemStatus.OFF_SHELF),
                userDao.countAll(),
                requestDao.countByStatus(null),
                requestDao.countByStatus(FlowStatus.COMPLETED),
                statsDao.totalCarbonSavedG(),
                statsDao.countFavorites());
    }

    @Override
    public List<StatsRow> byCategory() {
        return statsDao.tradedByCategory();
    }

    @Override
    public List<StatsRow> byMaterial() {
        return statsDao.carbonByMaterial();
    }

    @Override
    public Path exportCsv(Path directory) {
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new DataAccessException("无法创建导出目录：" + e.getMessage(), e);
        }
        StatsSummary summary = summary();
        Path file = directory.resolve("GreenLoop统计报表_" + NAME_FORMAT.format(LocalDateTime.now())
                + ".csv");
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write('\uFEFF');
            writer.write("GreenLoop 低碳校园资源循环流转统计报表\n");
            writer.write("生成时间," + LocalDateTime.now().format(
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "\n\n");

            writer.write("汇总项,数值\n");
            writer.write("物品总数," + summary.getTotalItems() + "\n");
            writer.write("在架物品," + summary.getOnSaleItems() + "\n");
            writer.write("已流转物品," + summary.getTradedItems() + "\n");
            writer.write("已下架物品," + summary.getOffShelfItems() + "\n");
            writer.write("用户总数," + summary.getTotalUsers() + "\n");
            writer.write("流转申请总数," + summary.getTotalRequests() + "\n");
            writer.write("已完成流转," + summary.getCompletedRequests() + "\n");
            writer.write("流转完成率(%)," + summary.displayCompletionRate() + "\n");
            writer.write("累计减排(kg)," + summary.displayCarbonKg() + "\n");
            writer.write("收藏总数," + summary.getTotalFavorites() + "\n\n");

            writer.write("分类,流转件数,减排(kg)\n");
            for (StatsRow row : byCategory()) {
                writer.write(escape(row.getLabel()) + "," + row.getTradedCount() + ","
                        + row.displayCarbonKg() + "\n");
            }
            writer.write("\n材料,流转件数,减排(kg)\n");
            for (StatsRow row : byMaterial()) {
                writer.write(escape(row.getLabel()) + "," + row.getTradedCount() + ","
                        + row.displayCarbonKg() + "\n");
            }
            return file;
        } catch (IOException e) {
            throw new DataAccessException("导出统计报表失败：" + e.getMessage(), e);
        }
    }

    /** CSV 字段转义：含逗号或引号时用双引号包裹，内部引号翻倍。 */
    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
