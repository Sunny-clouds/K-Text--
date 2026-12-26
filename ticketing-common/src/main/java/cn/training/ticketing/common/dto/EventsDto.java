package cn.training.ticketing.common.dto;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** 创建时 tiers 至少一档，更新活动信息时省略 tiers。身份、状态和主键由服务端维护。 */
public record EventsDto(String name, LocalDateTime saleStart, LocalDateTime saleEnd,
                        LocalDateTime checkinStart, LocalDateTime checkinEnd,
                        // 票档随活动一起提交。两个限购参数分别约束一笔订单和同一账号在本活动的累计张数。
                        List<TiersDto> tiers, Integer maxPerOrder, Integer maxPerUser) {
    // 拷贝前统一名称和数据库 DATETIME(3) 的精度，缺失值交由业务校验处理。
    public EventsDto {
        name = name == null ? null : name.strip();
        saleStart = millis(saleStart);
        saleEnd = millis(saleEnd);
        checkinStart = millis(checkinStart);
        checkinEnd = millis(checkinEnd);
    }

    private static LocalDateTime millis(LocalDateTime value) {
        return value == null ? null : value.truncatedTo(ChronoUnit.MILLIS);
    }
}
