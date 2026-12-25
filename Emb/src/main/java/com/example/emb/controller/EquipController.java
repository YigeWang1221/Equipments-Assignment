package com.example.emb.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.example.emb.entity.*;
import com.example.emb.entity.pjo.MyBorrow;
import com.example.emb.mapper.BrowtableMapper;
import com.example.emb.mapper.ClassdStutableMapper;
import com.example.emb.mapper.MettableMapper;
import com.example.emb.mapper.UsrtableMapper;
import com.example.emb.service.EquipmentService;
import com.example.emb.until.JsonResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.License;
import org.checkerframework.checker.units.qual.A;
import org.springframework.beans.factory.annotation.Autowired;
import com.example.emb.service.common.CacheInvalidator;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.web.bind.annotation.*;

import javax.swing.*;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.jar.JarEntry;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@Api(tags = "器材管理借用的api")
@RequestMapping("/zjgsEmb/EquipMent")
public class EquipController {
    @Autowired
    EquipmentService equipmentService;
    @Autowired
    CacheInvalidator cacheInvalidator;
    @Autowired
    MettableMapper mettableMapper;
    @Autowired
    BrowtableMapper browtableMapper;
    @Autowired
    UsrtableMapper usrtableMapper;
    @Autowired
    ClassdStutableMapper classdStutableMapper;

    @ApiOperation("获得所有的材料")
    @GetMapping("/getAllEquipment")
    private JsonResult<List<Mettable>> getAllEquip(){
        List<Mettable>list=equipmentService.showAllEquip();
        return new JsonResult<List<Mettable>>(200,list);
    }

    @ApiOperation("新建一个新的Equipment")
    @PostMapping("/initEquipment")
    private JsonResult initEquipment(Mettable Equipment){
        Date date=new Date();
        java.sql.Date sqlDate= new java.sql.Date(date.getTime());
        Equipment.setUsed(0);
        Equipment.setModifiedTime(sqlDate);
        mettableMapper.insert(Equipment);
        cacheInvalidator.evictEquipment();
        return new JsonResult(200);
    }

    @ApiOperation("通过id查询")
    @GetMapping("/getEquipmentById")
    private JsonResult<Mettable> getEquipmentById(Integer id){
        Mettable mettable=mettableMapper.selectById(id);
        return new JsonResult<Mettable>(200,mettable);
    }
    @ApiOperation("通过id删除")
    @GetMapping("/deleteEquipmentById")
    private JsonResult deleteEquipmentById(Integer id){
        equipmentService.DeleteEquipment(id);
        return new JsonResult(200);
    }
    ///////////////////////////////////////////
    @ApiOperation("查询所有的借出正在申请的记录 //0 申请中 1借用中 2 已归还 3拒绝申请")
    @GetMapping("/getAllApplyBorrow")
    private JsonResult<List<MyBorrow>> getAllApplyBorrow(){
        QueryWrapper<Browtable> queryWrapper=new QueryWrapper<>();
        queryWrapper.eq("isReturned",0);
        List<Browtable>list=browtableMapper.selectList(queryWrapper);
        List<MyBorrow> myBorrowList =new ArrayList<>();
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
        for(Browtable browtable:list){
            MyBorrow myBorrow =new MyBorrow();
            int mId=browtable.getMId();
            Usrtable usrtable = usrtableMapper.selectById(browtable.getStuId());
            Mettable mettable = mettableMapper.selectById(mId);
            int leftNumber = mettable.getNumber()-mettable.getUsed();
            String formattedDate = dateFormat.format(browtable.getBrowTime());
            myBorrow.setBroNum(browtable.getBroNum())
                    .setIsReturned(browtable.getIsReturned())
                    .setBrowTime(formattedDate)
                    .setMLeftNumber(leftNumber)
                    .setId(browtable.getId())
                    .setMId(browtable.getMId())
                    .setStuId(usrtable.getId())
                    .setMName(mettable.getName())
                    .setStuName(usrtable.getName());
            myBorrowList.add(myBorrow);
        }
        return new JsonResult<List<MyBorrow>>(200,myBorrowList);
    }
    @ApiOperation("更新器材")
    @PostMapping("/updateEquip")
    private JsonResult updateEquip(Mettable Equipment){
        Mettable mettable1 = mettableMapper.selectById(Equipment.getId());
        Equipment.setUsed(mettable1.getUsed());
        if(Equipment.getNumber()<mettable1.getUsed()){
            return new JsonResult(200,"总数量小于已经借出数量，拒绝修改");
        }
        mettableMapper.updateById(Equipment);
        cacheInvalidator.evictEquipment();
        return new JsonResult(200);
    }

    @ApiOperation("查询所有的借出正在使用的记录 //0 申请中 1借用中 2 已归还 3拒绝申请")
    @GetMapping("/getAllBorrowing")
    private JsonResult<List<MyBorrow>> getAllBorrowing(){
        QueryWrapper<Browtable> queryWrapper=new QueryWrapper<>();
        queryWrapper.eq("isReturned",1);
        List<Browtable>list=browtableMapper.selectList(queryWrapper);
        List<MyBorrow> myBorrowList =new ArrayList<>();
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
        for(Browtable browtable:list){
            MyBorrow myBorrow =new MyBorrow();
            int mId=browtable.getMId();
            Usrtable usrtable = usrtableMapper.selectById(browtable.getStuId());
            Mettable mettable = mettableMapper.selectById(mId);
            int leftNumber = mettable.getNumber()-mettable.getUsed();
            String formattedDate = dateFormat.format(browtable.getBrowTime());
            myBorrow.setBroNum(browtable.getBroNum())
                    .setIsReturned(browtable.getIsReturned())
                    .setBrowTime(formattedDate)
                    .setMLeftNumber(leftNumber)
                    .setId(browtable.getId())
                    .setMId(browtable.getMId())
                    .setStuId(usrtable.getId())
                    .setMName(mettable.getName())
                    .setStuName(usrtable.getName());
            myBorrowList.add(myBorrow);
        }
        return new JsonResult<List<MyBorrow>>(200,myBorrowList);
    }

    @ApiOperation("同意借出or 拒绝借出 对申请的操作 //0 申请中 1借用中 2 已归还 3拒绝申请")
    @PostMapping("/OperationToBorrow")
    private JsonResult OperationToBorrow(int BorrowId, int isReturned){
        Browtable browtable = browtableMapper.selectById(BorrowId);
        int mId =browtable.getMId();
        browtable.setIsReturned(isReturned);
        browtableMapper.updateById(browtable);
        if(isReturned == 1){
            Mettable mettable = mettableMapper.selectById(mId);
            mettable.setUsed(mettable.getUsed()+browtable.getBroNum());
            mettableMapper.updateById(mettable);
        }
        if(isReturned == 2){
            Mettable mettable = mettableMapper.selectById(mId);
            mettable.setUsed(mettable.getUsed()-browtable.getBroNum());
            mettableMapper.updateById(mettable);
        }
        cacheInvalidator.evictEquipment();
        return new JsonResult<List<Browtable>>(200);
    }

    /////////////////////////////////////////////////////////////////
    //下面是学生的


    @ApiOperation("查询学生的借出正在使用的记录 //0 申请中 1借用中 2 已归还 3拒绝申请")
    @GetMapping("/getStudentBorrowing")
    private JsonResult<List<MyBorrow>> getStudentBorrowing(Long stuId){
        QueryWrapper<Browtable> queryWrapper=new QueryWrapper<>();
        queryWrapper.eq("isReturned",1)
                .eq("stuId",stuId);
        List<Browtable>list=browtableMapper.selectList(queryWrapper);
        List<MyBorrow> myBorrowList =new ArrayList<>();
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
        for(Browtable browtable:list){
            MyBorrow myBorrow =new MyBorrow();
            int mId=browtable.getMId();
            Usrtable usrtable = usrtableMapper.selectById(browtable.getStuId());
            Mettable mettable = mettableMapper.selectById(mId);
            int leftNumber = mettable.getNumber()-mettable.getUsed();
            String formattedDate = dateFormat.format(browtable.getBrowTime());
            myBorrow.setBroNum(browtable.getBroNum())
                    .setIsReturned(browtable.getIsReturned())
                    .setBrowTime(formattedDate)
                    .setMLeftNumber(leftNumber)
                    .setId(browtable.getId())
                    .setMId(browtable.getMId())
                    .setStuId(usrtable.getId())
                    .setMName(mettable.getName())
                    .setStuName(usrtable.getName());
            myBorrowList.add(myBorrow);
        }
        return new JsonResult<List<MyBorrow>>(200,myBorrowList);
    }

    @ApiOperation("查询学生的借出正在申请的记录 //0 申请中 1借用中 2 已归还 3拒绝申请")
    @GetMapping("/getStudentApplyBorrow")
    private JsonResult<List<MyBorrow>> getStudentApplyBorrow(Long stuId){
        QueryWrapper<Browtable> queryWrapper=new QueryWrapper<>();
        queryWrapper.eq("isReturned",0)
                .eq("stuId",stuId);
        List<Browtable>list=browtableMapper.selectList(queryWrapper);
        List<MyBorrow> myBorrowList =new ArrayList<>();
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
        for(Browtable browtable:list){
            MyBorrow myBorrow =new MyBorrow();
            int mId=browtable.getMId();
            Usrtable usrtable = usrtableMapper.selectById(browtable.getStuId());
            Mettable mettable = mettableMapper.selectById(mId);
            int leftNumber = mettable.getNumber()-mettable.getUsed();
            String formattedDate = dateFormat.format(browtable.getBrowTime());
            myBorrow.setBroNum(browtable.getBroNum())
                    .setIsReturned(browtable.getIsReturned())
                    .setBrowTime(formattedDate)
                    .setMLeftNumber(leftNumber)
                    .setId(browtable.getId())
                    .setMId(browtable.getMId())
                    .setStuId(usrtable.getId())
                    .setMName(mettable.getName())
                    .setStuName(usrtable.getName());
            myBorrowList.add(myBorrow);
        }
        return new JsonResult<List<MyBorrow>>(200,myBorrowList);
    }

    @ApiOperation("学生取消借用申请")
    @GetMapping("/StuDeleteApply")
    private JsonResult StuDeleteApply(int borrowId){
        browtableMapper.deleteById(borrowId);
        return new JsonResult(200);
    }

    @ApiOperation("学生发起借用请求")
    @PostMapping("StudentApplyEquipment")
    private JsonResult StudentApplyEquipment(int equipmentId,Long stuId,int num){
        Browtable browtable =new Browtable();
        QueryWrapper<Classdstutable> queryWrapper=new QueryWrapper<>();
        queryWrapper.eq("stuId",stuId);
        List<Classdstutable> list = classdStutableMapper.selectList(queryWrapper);
        if(list.size() ==0){
            return new JsonResult(300);
        }
        else {
            Date date =new Date();
            browtable.setIsReturned(0)
                    .setBroNum(num)
                    .setMId(equipmentId)
                    .setBrowTime(date)
                    .setStuId(stuId);
            browtableMapper.insert(browtable);
            return new JsonResult(200);
        }
    }

}
