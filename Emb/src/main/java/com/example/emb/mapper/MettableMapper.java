package com.example.emb.mapper;

import com.example.emb.entity.Mettable;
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
public interface MettableMapper extends BaseMapper<Mettable> {

    @Update("UPDATE mettable SET used = used + #{qty} WHERE id = #{id} AND (number - used) >= #{qty}")
    int reserveStockAtomically(@Param("id") int id, @Param("qty") int qty);

    @Update("UPDATE mettable SET used = GREATEST(0, used - #{qty}) WHERE id = #{id}")
    int releaseStockAtomically(@Param("id") int id, @Param("qty") int qty);
}
