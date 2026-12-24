package cn.training.ticketing.ticket.mapper;

import cn.training.ticketing.common.vo.PublishedEventVO;
import cn.training.ticketing.common.entity.Events;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 活动表：保存游乐场活动、售检票时间、审核发布和检票开关(Events)表数据库访问层
 *
 * @author makejava
 * @since 2026-12-23 16:04:00
 */
@Mapper
public interface EventsMapper {

    /** 查询买家可见的已发布活动及最低票价。 */
    List<PublishedEventVO> listPublished();

    /**
     * 通过ID查询单条数据
     *
     * @param id 主键
     * @return 实例对象
     */
    Events queryById(String id);

    /**
     * 新增数据
     *
     * @param events 实例对象
     * @return 影响行数
     */
    int insert(Events events);

    /**
     * 批量新增数据（MyBatis原生foreach方法）
     *
     * @param entities List<Events> 实例对象列表
     * @return 影响行数
     */
    int insertBatch(@Param("entities") List<Events> entities);

    /**
     * 批量新增或按主键更新数据（MyBatis原生foreach方法）
     *
     * @param entities List<Events> 实例对象列表
     * @return 影响行数
     * @throws org.springframework.jdbc.BadSqlGrammarException 入参是空List的时候会抛SQL语句错误的异常，请自行校验入参
     */
    int insertOrUpdateBatch(@Param("entities") List<Events> entities);

    /**
     * 修改数据
     *
     * @param events 实例对象
     * @return 影响行数
     */
    int update(Events events);

    /**
     * 通过主键删除数据
     *
     * @param id 主键
     * @return 影响行数
     */
    int deleteById(String id);

}
