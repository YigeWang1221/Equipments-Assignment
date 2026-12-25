package com.example.emb.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.emb.entity.Yeartable;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface YeartableMapper extends BaseMapper<Yeartable> {
    List<Integer> selectAllYears();
}
