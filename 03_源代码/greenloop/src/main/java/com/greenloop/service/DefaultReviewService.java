package com.greenloop.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import com.greenloop.dao.CirculationRequestDao;
import com.greenloop.dao.ReviewDao;
import com.greenloop.dao.UserDao;
import com.greenloop.infra.AppException;
import com.greenloop.infra.BusinessRuleException;
import com.greenloop.infra.TransactionTemplate;
import com.greenloop.model.CirculationRequest;
import com.greenloop.model.Review;
import com.greenloop.model.User;
import com.greenloop.util.Result;

/**
 * 评价服务的默认实现。
 *
 * <p>写入评价与更新被评人信用分在同一事务内完成：不会出现“评价已入库但信用分未变”
 * 的半完成状态。</p>
 */
public class DefaultReviewService implements ReviewService {

    private final CirculationRequestDao requestDao;
    private final ReviewDao reviewDao;
    private final UserDao userDao;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public DefaultReviewService(CirculationRequestDao requestDao, ReviewDao reviewDao,
                                UserDao userDao, TransactionTemplate transaction, Clock clock) {
        this.requestDao = requestDao;
        this.reviewDao = reviewDao;
        this.userDao = userDao;
        this.transaction = transaction;
        this.clock = clock;
    }

    @Override
    public Result<Long> submit(long requestId, long fromUserId, int score, String content) {
        try {
            long id = transaction.execute(() -> {
                CirculationRequest request = requestDao.findById(requestId).orElseThrow(() ->
                        new BusinessRuleException("BR-12", "流转记录不存在"));
                if (!request.canReview(fromUserId)) {
                    throw new BusinessRuleException("BR-12",
                            "只有流转完成后的参与双方才能评价");
                }
                if (reviewDao.existsByRequestAndFrom(requestId, fromUserId)) {
                    throw new BusinessRuleException("BR-12", "你已经评价过本次流转");
                }
                boolean asRequester = fromUserId == request.getRequesterId();
                Review.Direction direction = asRequester
                        ? Review.Direction.REQUESTER_TO_OWNER : Review.Direction.OWNER_TO_REQUESTER;
                long toUserId = request.counterpartOf(fromUserId);
                LocalDateTime now = LocalDateTime.now(clock);
                Review review = new Review(0L, requestId, fromUserId, toUserId, direction, score,
                        content, now);
                long newId = reviewDao.insert(review);
                User target = userDao.findById(toUserId).orElseThrow(() ->
                        new BusinessRuleException("BR-12", "被评价用户不存在"));
                userDao.updateCredit(toUserId,
                        target.getCreditScore() + Review.creditDelta(score));
                return newId;
            });
            return Result.ok(id);
        } catch (AppException e) {
            return Result.fail(e.getCode(), e.getMessage());
        }
    }

    @Override
    public boolean hasReviewed(long requestId, long userId) {
        return reviewDao.existsByRequestAndFrom(requestId, userId);
    }

    @Override
    public List<Review> listReceived(long userId) {
        return reviewDao.findByToUser(userId);
    }

    @Override
    public int countReceived(long userId) {
        return reviewDao.countByToUser(userId);
    }

    @Override
    public double averageScore(long userId) {
        return reviewDao.averageScore(userId);
    }
}
