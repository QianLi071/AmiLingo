package com.amilingo.platform.module.contest.enums;

/** 团队赛队伍的审核状态。 */
public enum TeamStatus {
    /** 正在组队，可继续邀请成员。 */
    FORMING,
    /** 已提交，等待老师审核。 */
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED
}