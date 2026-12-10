package com.amilingo.platform.module.contest.enums;

/** 比赛报名状态。 */
public enum RegistrationStatus {
    /** 已提交报名，等待老师审核（仅审核模式使用）。 */
    PENDING,
    REGISTERED,
    WAITLIST,
    CANCELLED
}