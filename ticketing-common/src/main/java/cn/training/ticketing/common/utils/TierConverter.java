package cn.training.ticketing.common.utils;

import cn.training.ticketing.common.dto.TiersDto;
import cn.training.ticketing.common.entity.Tiers;
import org.springframework.beans.BeanUtils;

import java.util.UUID;

/** 创建活动和后续追加票档共用相同的字段校验与属性拷贝逻辑。 */
public final class TierConverter {
    private TierConverter() {}

    public static Tiers create(String eventId, TiersDto dto) {
        Tiers tier = new Tiers();
        copy(dto, tier);
        tier.setId(UUID.randomUUID().toString());
        tier.setEventId(eventId);
        return tier;
    }

    public static void copy(TiersDto dto, Tiers tier) {
        EventRules.valid(dto != null, "票档不能为空");
        EventRules.checkName(dto.name(), 80);
        EventRules.checkPriceAndStock(dto);
        BeanUtils.copyProperties(dto, tier);
    }
}
