package com.example.emb.controller;

import com.example.emb.entity.Worktable;
import com.example.emb.mapper.WorktableMapper;
import com.example.emb.until.JsonResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@Api(tags = "用来测试的地方")
@RequestMapping("/test")
public class testcontroller {
    @Autowired
    WorktableMapper worktableMapper;

    @ApiOperation("模拟定时任务，work的isfinal")
    @PostMapping("/dailySchedule")
    private JsonResult dailySchedule(){
        Date date=new Date();
        List<Worktable> list= worktableMapper.selectList(null);
        for(Worktable worktable:list){
            //如果预定时间在现在之后
            int isFinal=0;
            Date mDate=worktable.getModifiedTime();
            Date tDate=worktable.getEndTime();
            if(mDate.after(date)){
               isFinal=0;
            }
            if(mDate.before(date) || mDate.equals(date)){
                if(tDate.after(date) || tDate.equals(date)){
                    isFinal=1;
                }
                if(tDate.before(date)){
                    isFinal=2;
                }
            }
            if(worktable.getIsFinal()!=null && worktable.getIsFinal() == isFinal)
                continue;
            worktable.setIsFinal(isFinal);
            worktableMapper.updateById(worktable);
        }
        return new JsonResult(200);
    }

}
