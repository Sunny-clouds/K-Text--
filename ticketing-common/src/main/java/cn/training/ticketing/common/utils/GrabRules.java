package cn.training.ticketing.common.utils;

import cn.training.ticketing.common.dto.GrabDTO;
import cn.training.ticketing.common.exception.BusinessException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import static cn.training.ticketing.common.exception.BusinessException.Kind.*;

/** 统一请求摘要和锁顺序。相同票档组合即使前端排列顺序不同，也视为同一笔请求。 */
public final class GrabRules {
    private GrabRules() {}

    /** 拒绝重复票档，并确定下单时的加锁顺序，降低多票档并发更新时的死锁风险。 */
    public static GrabDTO normalize(GrabDTO dto) {
        var sorted = dto.items().stream().sorted(Comparator.comparing(GrabDTO.Item::tierId)).toList();
        if (sorted.stream().map(GrabDTO.Item::tierId).distinct().count() != sorted.size())
            throw new BusinessException(BAD_REQUEST, "不能重复选择同一票档");
        return new GrabDTO(dto.eventId(), dto.requestId(), sorted, dto.expectedAmountCents());
    }

    /** 用规范化后的内容生成摘要，防止同一请求号被用于不同活动、数量或预期金额。 */
    public static String digest(GrabDTO dto) {
        String content = dto.eventId() + ":" + dto.items() + ":" + dto.expectedAmountCents();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
