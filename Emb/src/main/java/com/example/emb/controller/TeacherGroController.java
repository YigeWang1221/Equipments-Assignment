package com.example.emb.controller;


import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.example.emb.entity.Classdstutable;
import com.example.emb.entity.Groupdtable;
import com.example.emb.entity.Grouptable;
import com.example.emb.entity.Usrtable;
import com.example.emb.entity.pjo.MyGroup;
import com.example.emb.mapper.ClassdStutableMapper;
import com.example.emb.mapper.GroupdtableMapper;
import com.example.emb.mapper.GrouptableMapper;
import com.example.emb.service.TeacherImpGroupService;
import com.example.emb.service.exception.MemberExistException;
import com.example.emb.until.JsonResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.models.auth.In;
import net.sf.jsqlparser.util.deparser.GroupByDeParser;
import org.apache.catalina.Group;
import org.apache.catalina.User;
import org.checkerframework.checker.units.qual.A;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@Api(tags = "教师导入小组info和小组管理 未更新")
@RequestMapping("/zjgsEmb/TeacherImGro")
public class TeacherGroController {
    @Autowired
    TeacherImpGroupService teacherImpGroupService;
    @Autowired
    GrouptableMapper grouptableMapper;
    @Autowired
    GroupdtableMapper groupdtableMapper;
    @Autowired
    ClassdStutableMapper classdStutableMapper;


    @ApiOperation("批量导入小组info 修好了，现在可以用了")
    @PostMapping("ImportGro")
    private JsonResult ImportGro(@RequestParam("file") MultipartFile file, int classId) {

        if (!file.getContentType().equals("application/vnd.ms-excel") && !file.getContentType().equals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) {
            return new JsonResult(10001, "上传非excel文件");
        }
        //如果操作失败了，应该要有这里有自动回滚和手动回滚的方法
        teacherImpGroupService.ImportGroupByExcel(file, classId);

        return new JsonResult<>(200);
    }
    //如果操作失败了，应该要有这里有自动回滚和手动回滚的方法

    @ApiOperation("手动导入小组info")
    @PostMapping("InsertGro")
    private JsonResult<String> InsertGro(Grouptable gro, List<Usrtable> list, int TeachingClassId) {
        teacherImpGroupService.InitGroup(gro.getGroupName(), gro.getYear(), gro.getClassId(), list, TeachingClassId);
        return new JsonResult(200);
    }

    @ApiOperation("修改小组信息")
    @PutMapping("/ChangeGro")
    private JsonResult ChangeGro(Grouptable group, List<Usrtable> listInsert, List<Usrtable> listDelete) {
        try {
            teacherImpGroupService.updateGroup(group.getId(), listInsert, listDelete);
        } catch (MemberExistException e) {
            return new JsonResult<String>(506, e.getMessage() + "操作已经回滚，请选择正确的人再次操作");
        }
        return new JsonResult(200);
    }

    @ApiOperation("手动删除小组info")
    @PostMapping("DeleteGro")
    private JsonResult DeleteGro(String GroupId) {
        QueryWrapper<Groupdtable> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("GroupId", GroupId);
        List<Groupdtable> list = groupdtableMapper.selectList(queryWrapper);
        for (Groupdtable groupdtable : list) {
            groupdtableMapper.deleteById(groupdtable.getId());
        }
        grouptableMapper.deleteById(GroupId);
        return new JsonResult(200);
    }

    @ApiOperation("查询小组info")
    @GetMapping("SearchGro")
    private JsonResult<List<MyGroup>> SearchStu(Grouptable gro) {
//    复用接口
        List<Grouptable> list = teacherImpGroupService.selectGro(gro);
        List<MyGroup> myGroupList =new ArrayList<>();
        //在原有基础上加上小组的人员
        for(Grouptable item:list){
            MyGroup myGroup=new MyGroup();
            QueryWrapper<Groupdtable>queryWrapper =new QueryWrapper<>();
            queryWrapper.eq("GroupId",item.getId());
            List<Groupdtable> usrList=groupdtableMapper.selectList(queryWrapper);
            String members="";
            for(Groupdtable usrG:usrList){
                members=usrG.getName()+" "+members;
            }
            myGroup.setGroupNum(item.getGroupNum())
                    .setGroupName(item.getGroupName())
                    .setClassName(item.getClassName())
                    .setMembers(members);
            myGroupList.add(myGroup);
        }
        return new JsonResult<List<MyGroup>>(200, myGroupList);
    }

    @ApiOperation("删除所有相关小组的info")
    @GetMapping("/deleteAllByClassId")
    private JsonResult deleteAllByClassId(int classId){
        QueryWrapper<Groupdtable> classdstutableQueryWrapper =new QueryWrapper<>();
        classdstutableQueryWrapper.eq("classId",classId);
        QueryWrapper<Grouptable>queryWrapper =new QueryWrapper<>();
        queryWrapper.eq("classId",classId);
        groupdtableMapper.delete(classdstutableQueryWrapper);
        grouptableMapper.delete(queryWrapper);
        UpdateWrapper<Classdstutable> updateWrapper=new UpdateWrapper<>();
        updateWrapper.eq("classId",classId);
        updateWrapper.set("groupId",null)
                .set("groupName",null);
        classdStutableMapper.update(null,updateWrapper);
        return new JsonResult(200);
    }

    @ApiOperation("通过groupId查询classId")
    @GetMapping("/getClassIdBygroupId")
    private JsonResult<Integer> getClassIdBygroupId(int groupId){
        Grouptable grouptable = grouptableMapper.selectById(groupId);
        int classId = grouptable.getClassId();
        return new JsonResult<Integer>(200,classId);
    }

}
