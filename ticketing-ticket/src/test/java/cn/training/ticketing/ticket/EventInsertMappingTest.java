package cn.training.ticketing.ticket;

import cn.training.ticketing.common.entity.Events;
import cn.training.ticketing.ticket.mapper.EventsMapper;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

/** 直接加载实际 Mapper，防止 Service 测试通过但 INSERT 遗漏业务字段。 */
class EventInsertMappingTest {
    @Test
    void creationPersistsBothPurchaseLimits() throws Exception {
        var config = new Configuration();
        String file = "mappers/EventsMapper.xml";
        try (var input = Resources.getResourceAsStream(file)) {
            new XMLMapperBuilder(input, config, file, config.getSqlFragments()).parse();
        }
        var event = new Events();
        event.setMaxPerOrder(2);
        event.setMaxPerUser(7);
        var sql = config.getMappedStatement(EventsMapper.class.getName()+".insert").getBoundSql(event);
        var columns = Arrays.asList(sql.getSql().split("[()]")[1].trim().split("\\s*,\\s*"));
        var values = sql.getSql().split("[()]")[3].trim().split("\\s*,\\s*");
        assertEquals(columns.size(),values.length);
        // VALUES 中含固定状态 DRAFT，只有问号会生成 MyBatis 参数。
        int parameter = 0;
        var bindings = new java.util.HashMap<String,Object>();
        for (int i=0; i<values.length; i++) {
            if (!"?".equals(values[i])) continue;
            var name = sql.getParameterMappings().get(parameter++).getProperty();
            bindings.put(columns.get(i),config.newMetaObject(event).getValue(name));
        }
        assertEquals(2,bindings.get("max_per_order"));
        assertEquals(7,bindings.get("max_per_user"));
    }
}
