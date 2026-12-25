package cn.training.ticketing.common.enums;

/** 状态操作由对应接口指定，服务端根据当前状态决定是否允许执行。 */
public enum EventAction {
    SUBMIT, WITHDRAW, APPROVE, REJECT, PUBLISH, UNPUBLISH, END
}
