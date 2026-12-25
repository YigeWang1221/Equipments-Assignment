package com.example.emb.mapper;

import com.example.emb.entity.Browtable;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author KLE1NBLUE&LackOxy
 * @since 2023-12-18
 */
@Mapper
public interface BrowtableMapper extends BaseMapper<Browtable> {

    @Update("UPDATE browtable SET isReturned = #{toStatus} WHERE id = #{id} AND isReturned = #{fromStatus}")
    int transitionStatusAtomically(@Param("id") int id, @Param("fromStatus") int fromStatus, @Param("toStatus") int toStatus);
}
