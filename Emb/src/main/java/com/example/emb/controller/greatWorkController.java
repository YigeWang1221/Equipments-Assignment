package com.example.emb.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.emb.entity.Classtable;
import com.example.emb.entity.Groupdtable;
import com.example.emb.entity.Showworktable;
import com.example.emb.entity.Stuworktable;
import com.example.emb.mapper.*;
import com.example.emb.service.GreatWorkService;
import com.example.emb.until.JsonResult;
import com.hankcs.hanlp.model.perceptron.common.IStringIdMap;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import kotlin.text.UStringsKt;
import org.springframework.beans.factory.annotation.Autowired;
import com.example.emb.service.common.CacheInvalidator;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@Api(tags = "关于优秀作业列表的api")
@RequestMapping("/zjgsEmb/GreatWork")
public class greatWorkController {
    @Autowired
    CacheInvalidator cacheInvalidator;
    @Autowired
    YeartableMapper yeartableMapper;
    @Autowired
    GreatWorkService greatWorkService;
    @Autowired
    ShowworktableMapper showworktableMapper;
    @Autowired
    StuworktableMapper stuworktableMapper;
    @Autowired
    GroupdtableMapper groupdtableMapper;
    @Autowired
    GrouptableMapper grouptableMapper;
    @Autowired
    ClasstableMapper classtableMapper;

    @ApiOperation("获得所有年份，使用在优秀作业列表的下拉菜单")
    @GetMapping("/getAllYears")
    private JsonResult<List<Integer>> getAllYears() {
        List<Integer> list = new ArrayList<>();
        list = yeartableMapper.selectAllYears();
        return new JsonResult<List<Integer>>(200, list);
    }

    @ApiOperation("通过优秀作业列表下拉菜单的值来查询优秀作业列表    传入选择的年份和班级类型，如果都没有选那么就上传year=0，classType=-1")
    @GetMapping("/getSelectedGreatWorks")
    private JsonResult<List<Showworktable>> getSelectedGreatWorks(String year, int classType) {
        List<Showworktable> list = greatWorkService.GetSelectedGreatWork(year, classType);
        return new JsonResult<List<Showworktable>>(200, list);
    }

    @ApiOperation("通过id获得优秀作业")
    @GetMapping("/getGreateWorkById")
    private JsonResult<Showworktable> getGreateWorkById(int workId) {
        return new JsonResult<Showworktable>(200, showworktableMapper.selectById(workId));
    }

    @ApiOperation("将谋一份学生作业设置为优秀作业")
    @PostMapping("/setGreatWorkByStuWorkId")
    private JsonResult setGreatWorkByStuWorkId(int StuWorkId, String workName) {
        LocalDate currentDate = LocalDate.now();
        int currentYear = currentDate.getYear();
        Stuworktable stuworktable = stuworktableMapper.selectById(StuWorkId);

        QueryWrapper<Groupdtable> queryWrapper1 = new QueryWrapper<>();
        queryWrapper1.eq("GroupId", stuworktable.getGroupId());
        List<Groupdtable> usrList = groupdtableMapper.selectList(queryWrapper1);
        String members = "";
        for (Groupdtable usrG : usrList) {
            members = members + " " + usrG.getName();
        }
        int classId = grouptableMapper.selectById(stuworktable.getGroupId()).getClassId();
        Classtable classtable = classtableMapper.selectById(classId);
        Showworktable showworktable = new Showworktable();
        showworktable.setWorkDoc(stuworktable.getWorkDoc())
                .setVideo(stuworktable.getVideo())
                .setWorkName(workName)
                .setClassId(usrList.get(0).getClassId())
                .setGroupId(stuworktable.getGroupId())
                .setZip(stuworktable.getZip())
                .setModifiedTime(String.valueOf(currentYear))
                .setWorkId(stuworktable.getWorkid())
                .setClassType(classtable.getClassType())
                .setModifiedTime(String.valueOf(classtable.getYear()))
                .setStuName(members);
        //是否重复
        QueryWrapper<Showworktable> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("groupId", showworktable.getGroupId())
                .eq("workId", showworktable.getWorkId());
        if (showworktableMapper.selectOne(queryWrapper) != null) {
            return new JsonResult(300, "不要重复创建");
        }
        showworktableMapper.insert(showworktable);
        cacheInvalidator.evictGreatWorks();
        return new JsonResult(200);
    }

    @ApiOperation("更新优秀作业内容")
    @PostMapping("/updateGreatWorkByWorkId")
    private JsonResult updateGreatWorkByWorkId(int GreatWorkId, String photo, String workName, int classType) {
        Showworktable showworktable = showworktableMapper.selectById(GreatWorkId);
        if (photo != null && !photo.equals("undefined")) {
            showworktable.setPhoto(photo);
        }
        if (workName != null && !workName.equals("undefined")) {
            showworktable.setWorkName(workName);
        }
        if (classType != -1) {
            showworktable.setClassType(classType);
        }
        showworktableMapper.updateById(showworktable);
        cacheInvalidator.evictGreatWorks();
        return new JsonResult(200);
    }

    @ApiOperation("删除优秀作业")
    @GetMapping("/DeleteByShowId")
    private JsonResult DeleteByShowId(int ShowId) {
        showworktableMapper.deleteById(ShowId);
        cacheInvalidator.evictGreatWorks();
        return new JsonResult(200);
    }

}
