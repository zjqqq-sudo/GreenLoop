package com.greenloop.service;

import java.nio.file.Path;
import java.util.List;

import com.greenloop.model.StatsRow;
import com.greenloop.model.StatsSummary;

/** 统计服务：汇总、分类/材料分组报表与 CSV 导出。 */
public interface StatsService {

    StatsSummary summary();

    List<StatsRow> byCategory();

    List<StatsRow> byMaterial();

    /**
     * 导出统计报表为 CSV（UTF-8 带 BOM，Excel 可直接打开）。
     *
     * @param directory 目标目录，不存在时自动创建
     * @return 生成的文件路径
     */
    Path exportCsv(Path directory);
}
