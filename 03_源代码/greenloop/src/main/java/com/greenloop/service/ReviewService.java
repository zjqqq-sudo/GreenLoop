package com.greenloop.service;

import java.util.List;

import com.greenloop.model.Review;
import com.greenloop.util.Result;

/** 评价服务：流转完成后双方互评，评价结果计入信用分。 */
public interface ReviewService {

    /** 提交评价，评分 1-5；同一次流转每人只能评价一次。 */
    Result<Long> submit(long requestId, long fromUserId, int score, String content);

    boolean hasReviewed(long requestId, long userId);

    /** 我收到的评价。 */
    List<Review> listReceived(long userId);

    int countReceived(long userId);

    double averageScore(long userId);
}
