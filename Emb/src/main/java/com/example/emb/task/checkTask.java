package com.example.emb.task;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.emb.entity.Stuworktable;
import com.example.emb.entity.Worktable;
import com.example.emb.entity.Yeartable;
import com.example.emb.mapper.StuworktableMapper;
import com.example.emb.mapper.WorktableMapper;
import com.example.emb.mapper.YeartableMapper;
import com.example.emb.service.common.CosSimilarity;
import com.example.emb.until.JsonResult;
import io.swagger.models.auth.In;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.example.emb.service.common.CosSimilarity.*;

import java.time.LocalDate;
import java.util.*;

@Component
public class checkTask {
    @Autowired
    WorktableMapper worktableMapper;
    @Autowired
    StuworktableMapper stuworktableMapper;
    @Autowired
    CosSimilarity cosSimilarity;
    @Autowired
    YeartableMapper yeartableMapper;

    /**
     * 执行的时间逻辑是
     * 每天的0点扫一遍work表，看看有没有到ddl的作业任务（workId），如果有就触发下一步，如果没有那么结束
     */
    @Scheduled(cron = "0 0 */2 * * ?")
    public void DailyCheckWorkTask() {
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
        return ;
    }

    //单一一个作业任务的查重
    private void getSingleRate(int WorkId,List<Map<CharSequence, Integer>> ListMap){
        QueryWrapper<Stuworktable> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("workid", WorkId);

        //
        List<Stuworktable> list1 = stuworktableMapper.selectList(queryWrapper);
        for (Stuworktable stu:list1){
            Double rate= cosSimilarity.calculateCosineSimilarity(stu.getWorkDoc(),ListMap);
            //将计算得到的rate写回数据库
            stu.setRepeatRate(rate);
            stuworktableMapper.updateById(stu);
        }
    }

    //每年的1.1执行任务，让year更新
    @Scheduled(cron = "0 0 0 1 1 ?")
    public void AddYearTask(){
        List<Integer> list=yeartableMapper.selectAllYears();
        LocalDate localDate = LocalDate.now();
        int yearNow=localDate.getYear();
        if(list.get(0)<yearNow){
            Yeartable yeartable=new Yeartable();
            yeartable.setYears(yearNow);
            yeartableMapper.insert(yeartable);
        }
    }


}
