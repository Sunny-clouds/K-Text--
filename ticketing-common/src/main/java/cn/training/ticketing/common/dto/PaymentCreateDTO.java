package cn.training.ticketing.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 金额、过期时间和购买人均由后端决定。 */
public record PaymentCreateDTO(@NotBlank @Pattern(regexp="[a-zA-Z0-9_-]{1,36}") String orderId) {}
