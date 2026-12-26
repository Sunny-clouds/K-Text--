package cn.training.ticketing.common.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/** 请求号由浏览器为每次购买生成，重试必须沿用。用户身份和价格由服务端提供。 */
public record GrabDTO(@NotNull @Pattern(regexp="[A-Za-z0-9_-]{1,40}") String eventId,
                      @NotNull @Pattern(regexp="[A-Za-z0-9_-]{1,64}") String requestId,
                      @NotEmpty @Size(max=20) List<@Valid @NotNull Item> items,
                      // 前端确认的总金额（分），只用来检测价格变化，实际成交金额由服务端计算。
                      Long expectedAmountCents) {
    /** 单个票档的购买张数。参数校验后还要检查活动配置的单笔和累计限购。 */
    public record Item(@NotNull @Pattern(regexp="[A-Za-z0-9_-]{1,40}") String tierId,
                       @Min(1) @Max(10000) int quantity) {}
}
