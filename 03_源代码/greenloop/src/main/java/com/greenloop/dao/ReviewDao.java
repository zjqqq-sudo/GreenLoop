package com.greenloop.dao;

import java.util.List;

import com.greenloop.model.Review;

/** review 表接口：一次流转中，双方各可评价对方一次。 */
public interface ReviewDao {

    long insert(Review review);

    boolean existsByRequestAndFrom(long requestId, long fromUserId);

    /** 我收到的评价，按时间倒序。 */
    List<Review> findByToUser(long userId);

    List<Review> findByRequest(long requestId);

    int countByToUser(long userId);

    double averageScore(long userId);
}
