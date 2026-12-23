package cn.training.ticketing.ticket.mapper;

import cn.training.ticketing.common.entity.Tiers;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 票种与库存表：一场活动可有多个票种，各自维护价格与库存(Tiers)表数据库访问层
 *
 * @author makejava
 * @since 2026-12-23 16:03:59
 */
@Mapper
public interface TiersMapper {

    /**
     * 通过ID查询单条数据
     *
     * @param id 主键
     * @return 实例对象
     */
    Tiers queryById(String id);

    /**
     * 新增数据
     *
     * @param tiers 实例对象
     * @return 影响行数
     */
    int insert(Tiers tiers);

    /**
     * 批量新增数据（MyBatis原生foreach方法）
     *
     * @param entities List<Tiers> 实例对象列表
     * @return 影响行数
     */
    int insertBatch(@Param("entities") List<Tiers> entities);

    /**
     * 批量新增或按主键更新数据（MyBatis原生foreach方法）
     *
     * @param entities List<Tiers> 实例对象列表
     * @return 影响行数
     * @throws org.springframework.jdbc.BadSqlGrammarException 入参是空List的时候会抛SQL语句错误的异常，请自行校验入参
     */
    int insertOrUpdateBatch(@Param("entities") List<Tiers> entities);

    /**
     * 修改数据
     *
     * @param tiers 实例对象
     * @return 影响行数
     */
    int update(Tiers tiers);

    /**
     * 通过主键删除数据
     *
     * @param id 主键
     * @return 影响行数
     */
    int deleteById(String id);

}
