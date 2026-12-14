package com.greenloop.dao;

import java.time.LocalDateTime;

/** carbon_record 表接口：每次完成流转写入一条减排记录，唯一约束保证不重复计。 */
public interface CarbonRecordDao {

    void insert(long itemId, long requestId, int weightG, String material, double factor,
                double reuseRatio, long co2SavedG, LocalDateTime calcAt);

    boolean existsByRequest(long requestId);
}
