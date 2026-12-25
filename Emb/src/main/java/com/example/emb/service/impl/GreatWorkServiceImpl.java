package com.example.emb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.emb.config.RedisConfig;
import com.example.emb.entity.Showworktable;
import com.example.emb.mapper.ShowworktableMapper;
import com.example.emb.service.GreatWorkService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class GreatWorkServiceImpl implements GreatWorkService {
    @Autowired
    ShowworktableMapper showworktableMapper;

    //优秀作业展示页访问多、变动少：按 年份+课程类型 缓存，展示作品的新增/修改/删除都会清空 greatWorks 缓存
    @Override
    @Cacheable(cacheNames = RedisConfig.CACHE_GREAT_WORKS, key = "#year + ':' + #classType")
    public List<Showworktable> GetSelectedGreatWork(String year, int classType) {
        List<Showworktable> list = new ArrayList<>();
        QueryWrapper<Showworktable> queryWrapper = new QueryWrapper<>();
        if (classType != -1 || !"0".equals(year)) {
            if (classType != -1) {
                queryWrapper.eq("classType", classType);
            }
            if (!"0".equals(year)) {
                queryWrapper.eq("modifiedTime", year);
            }
            list = showworktableMapper.selectList(queryWrapper);
        } else {
            list = showworktableMapper.selectList(null);
        }
        return list;
    }
}
