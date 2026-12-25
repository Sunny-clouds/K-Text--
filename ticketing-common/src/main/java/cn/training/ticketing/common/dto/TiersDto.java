package cn.training.ticketing.common.dto;

/** 票档可编辑字段。单价以分计，锁定、已售和可售数量由后端维护。 */
public record TiersDto(String name, Long unitPriceCents, Integer total) {
    public TiersDto {
        name = name == null ? null : name.strip();
    }
}
