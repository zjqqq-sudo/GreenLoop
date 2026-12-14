package com.greenloop.model;

import java.time.LocalDateTime;

import com.greenloop.infra.ValidationException;

/** 一次流转完成后的单方评价（不可变快照）。 */
public final class Review {

    public static final int CONTENT_MAX = 200;

    /** 评价方向：谁评谁。 */
    public enum Direction {
        REQUESTER_TO_OWNER("求物者评价发布者"),
        OWNER_TO_REQUESTER("发布者评价求物者");

        private final String label;

        Direction(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public static Direction of(String text) {
            for (Direction d : values()) {
                if (d.name().equalsIgnoreCase(String.valueOf(text).trim())) {
                    return d;
                }
            }
            throw new IllegalArgumentException("未知评价方向: " + text);
        }
    }

    private final long id;
    private final long requestId;
    private final long fromUserId;
    private final long toUserId;
    private final Direction direction;
    private final int score;
    private final String content;
    private final LocalDateTime createdAt;

    public Review(long id, long requestId, long fromUserId, long toUserId, Direction direction,
                  int score, String content, LocalDateTime createdAt) {
        if (requestId <= 0 || fromUserId <= 0 || toUserId <= 0) {
            throw new ValidationException("评价", "评价对象信息不完整");
        }
        if (fromUserId == toUserId) {
            throw new ValidationException("评价", "不能评价自己");
        }
        if (score < 1 || score > 5) {
            throw new ValidationException("评分", "评分必须在 1 到 5 之间");
        }
        this.id = id;
        this.requestId = requestId;
        this.fromUserId = fromUserId;
        this.toUserId = toUserId;
        this.direction = direction;
        this.score = score;
        String text = content == null ? "" : content.trim();
        if (text.length() > CONTENT_MAX) {
            throw new ValidationException("评价内容", "评价不能超过 " + CONTENT_MAX + " 字");
        }
        this.content = text;
        this.createdAt = createdAt;
    }

    /** 信用分增量：5 星 +4、4 星 +2、3 星 0、2 星 -2、1 星 -4。 */
    public static int creditDelta(int score) {
        return (score - 3) * 2;
    }

    public long getId() {
        return id;
    }

    public long getRequestId() {
        return requestId;
    }

    public long getFromUserId() {
        return fromUserId;
    }

    public long getToUserId() {
        return toUserId;
    }

    public Direction getDirection() {
        return direction;
    }

    public int getScore() {
        return score;
    }

    public String getContent() {
        return content;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /** 以五角星符号展示评分，不使用表情符号。 */
    public String displayStars() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            sb.append(i < score ? '★' : '☆');
        }
        return sb.toString();
    }
}
