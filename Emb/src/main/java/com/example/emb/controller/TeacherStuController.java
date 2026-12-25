package com.example.emb.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.example.emb.entity.*;
import com.example.emb.mapper.*;
import com.example.emb.service.TeacherImpStuService;
import com.example.emb.service.exception.UsrNotFoundException;
import com.example.emb.until.JsonResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
//import org.checkerframework.checker.units.qual.K;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.xml.crypto.Data;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@Api(tags = "教师关于学生管理的操作的api所在")
@RequestMapping("/zjgsEmb/TeacherManageStu")
public class TeacherStuController {
    @Autowired
    TeacherImpStuService teacherImpStuService;
    @Autowired
    ClassdtableMapper classdtableMapper;
    @Autowired
    ClassdStutableMapper classdStuMapper;
    @Autowired
    UsrtableMapper usrtableMapper;
    @Autowired
    ClasstableMapper classtableMapper;
    @Autowired
    GroupdtableMapper groupdtableMapper;
    @Autowired
    GrouptableMapper grouptableMapper;

    @ApiOperation("获得班级下的所有学生信息")
    @GetMapping("/getStuByClass")
    private JsonResult<List<Classdstutable>> getStuByClass(int classId) {
        List<Classdstutable> list = new ArrayList<>();
        QueryWrapper<Classdstutable> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("classId", classId);
        list = classdStuMapper.selectList(queryWrapper);
        return new JsonResult<List<Classdstutable>>(200, list);
    }

    @ApiOperation("通过excel批量导入班级中的学生info")
    @PostMapping("ImportStu")
    private JsonResult<String> ImportStu(@RequestParam("file") MultipartFile file, int classId, int classType) {
        System.out.println("begin to load");
        System.out.println(file.getContentType());
        if (!file.getContentType().equals("application/vnd.ms-excel") && !file.getContentType().equals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) {
            return new JsonResult(10001, "上传非excel文件");
        }
        //如果操作失败了，应该要有这里有自动回滚和手动回滚的方法
        try {
            teacherImpStuService.ImportStuByExcel(file, classType, classId);
            return new JsonResult(200);
        } catch (Exception e) {
            e.printStackTrace();
            return new JsonResult(500, "服务器内部错误: " + e.getMessage());
        }
    }


    @ApiOperation("手动加入一个学生")
    @PostMapping("InsertStu")
    private JsonResult InsertStu(Long uid, String stuName, String college, String ClassName, int classId) {
        //先看看usrTable中有没有这个
        Date date = new Date();
        Usrtable usr = usrtableMapper.selectById(uid);
        if (usr == null) {
            Usrtable usr1 = new Usrtable();
            usr1.setId(uid)
                    .setName(stuName)
                    .setPassword(String.valueOf(uid))
                    .setModifiedtime(date)
                    .setClassName(ClassName)
                    .setCollege(college);
            usrtableMapper.insert(usr1);
        }
        Classdstutable classdstutable = new Classdstutable();
        QueryWrapper<Classdstutable> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("classId", classId)
                .eq("stuId", uid);
        if (classdStuMapper.selectOne(queryWrapper) != null) {
            return new JsonResult(200, "已经存在无需重复创建");
        }
        Classtable classtable = classtableMapper.selectById(classId);
        classdstutable.setClassId(classId)
                .setStuName(stuName)
                .setStuId(uid)
                .setClassName(ClassName)
                .setTeachingClassName(classtable.getClassName());
        classdStuMapper.insert(classdstutable);
        return new JsonResult(200);
    }

    @ApiOperation("手动删除班级中的学生info")
    @PostMapping("DeleteStu")
    private JsonResult DeleteStu(int classStuId) {
        teacherImpStuService.DeleteStu(classStuId);
        return new JsonResult(200);
    }

    @ApiOperation("查询班级中的单个学生")
    @GetMapping("/getStuInClass")
    private JsonResult<Classdstutable> getStuInClass(Long uid, int classId) {
        QueryWrapper<Classdstutable> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("stuId", uid)
                .eq("classId", classId);
        Classdstutable classdstutable = classdStuMapper.selectOne(queryWrapper);
        return new JsonResult<Classdstutable>(200, classdstutable);
    }

    @ApiOperation("更新单个学生")
    @PostMapping("/updateStuInClass")
    private JsonResult updateStuInClass(Long uid, String stuName, String college, String ClassName, int classId) {
        QueryWrapper<Classdstutable> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("classId", classId)
                .eq("stuId", uid);
        Classdstutable classdstutable = classdStuMapper.selectOne(queryWrapper);
        classdstutable.setStuName(stuName)
                .setClassName(ClassName);
        classdStuMapper.updateById(classdstutable);
        Usrtable usr1 = usrtableMapper.selectById(uid);
        usr1.setId(uid)
                .setName(stuName)
                .setClassName(ClassName)
                .setCollege(college);
        usrtableMapper.updateById(usr1);
        return new JsonResult(200);
    }

    @ApiOperation("从班级表中删除学生")
    @GetMapping("/deleteClassStudentByStudentId")
    private JsonResult deleteClassStudentByStudentId(Long StuId, int classId) {
        QueryWrapper<Classdstutable> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("classId", classId)
                .eq("stuId", StuId);
        Classdstutable classdstutable = classdStuMapper.selectOne(queryWrapper);
        Integer groupId = classdstutable.getGroupId();
        if (groupId != null && groupId != 0) {
            QueryWrapper<Groupdtable> queryWrapper1 = new QueryWrapper<>();
            queryWrapper1.eq("Uid", StuId)
                    .eq("classId", classId);
            groupdtableMapper.delete(queryWrapper1);
            Grouptable grouptable = grouptableMapper.selectById(groupId);
            UpdateWrapper<Grouptable> updateWrapper = new UpdateWrapper<>();
            updateWrapper.eq("id", groupId)
                    .set("groupNum", grouptable.getGroupNum() - 1);
            grouptableMapper.update(null, updateWrapper);
        }
        classdStuMapper.deleteById(classdstutable);
        return new JsonResult(200);
    }
}
