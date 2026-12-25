package com.example.emb.service;

import com.example.emb.entity.Showworktable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public interface GreatWorkService {

    //通过优秀作业列表下拉菜单的值来查询优秀作业列表    传入选择的年份和班级类型，如果都没有选那么就上传year=0，classType=-1
    List<Showworktable> GetSelectedGreatWork(String year,int classType);
}
