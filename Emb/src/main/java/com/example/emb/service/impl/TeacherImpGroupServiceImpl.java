package com.example.emb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.emb.entity.*;
import com.example.emb.mapper.*;
import com.example.emb.service.TeacherImpGroupService;
import com.example.emb.service.exception.ErrorGroupNameException;
import com.example.emb.service.exception.GroupExistException;
import com.example.emb.service.exception.GroupNumRepeatException;
import com.example.emb.service.exception.MemberExistException;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class TeacherImpGroupServiceImpl  implements TeacherImpGroupService {
    @Autowired
    GrouptableMapper grouptableMapper;
    @Autowired
    GroupdtableMapper groupdtableMapper;
    @Autowired
    ClasstableMapper classtableMapper;
    @Autowired
    UsrtableMapper usrtableMapper;
    @Autowired
    ClassdStutableMapper classdStuMapper;


    /**
     * 先查看班级是不是已经存在了，然后再在插入的过程中查看：
     *         1.有没有个人重复插入的情况
     *         2.小组的名称是不是正确的，小组有没有名命重复的情况
     *         在插入前做判断，避免需要回滚的情况出现
     *
     * 修改之后的情况，导入变的简单了不少，关联上之后写入就好了,在原来的基础上、修改掉classStutable的内容
     * @param file
     * @param classId
     */
    @Override
    public void ImportGroupByExcel(MultipartFile file, int classId) {
        //解析excel，同时判断和查重
        try(Workbook workbook = WorkbookFactory.create(file.getInputStream())){
            Sheet sheet = workbook.getSheetAt(0);
//            List<Grouptable> groupTableList=new ArrayList<>();
//            List<Groupdtable> groupDTableList=new ArrayList<>();
            Date date=new Date();
            java.sql.Date sqlD=new java.sql.Date(date.getTime());
            //第一行是标题行
            for (int rowIndex = 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                //出现空行的问题
                if(row==null)
                    continue;
                //实际上需要的是uid ，stuName，className，组装list
                String studentId = row.getCell(0).getStringCellValue();
                String name = row.getCell(1).getStringCellValue();
                String TeachingClassName=row.getCell(4).getStringCellValue();
                String className=row.getCell(3).getStringCellValue();
//                String LearningClass=row.getCell(4).getStringCellValue();
                String year=row.getCell(5).getStringCellValue();
                Double GroupNameD=row.getCell(7).getNumericCellValue();
                int GroupNameI=GroupNameD.intValue();
                String GroupName=String.valueOf(GroupNameI);
                System.out.println(TeachingClassName);

                //开始组装两个list
                Grouptable grouptable=new Grouptable();
                Groupdtable groupdtable=new Groupdtable();

                grouptable.setClassName(className)
                        .setClassId(classId)
                        .setTeachingClassName(TeachingClassName)
                        .setGroupNum(1)
                        .setModifiedtime(sqlD)
                        .setYear(Integer.parseInt(year))
                        .setGroupName(GroupName);

                groupdtable.setClassName(className)
                        .setTeachingClassName(TeachingClassName)
                        .setName(name)
                        .setUid(Long.parseLong(studentId))
                        .setClassId(classId);
                //是不是存在了
                QueryWrapper<Grouptable> queryWrapper=new QueryWrapper<>();
                queryWrapper.eq("GroupName",GroupName)
                        .eq("classId",classId);
                Grouptable grouptable1=grouptableMapper.selectOne(queryWrapper);
                int groupId=0;
                String groupName="";
                System.out.println("row"+rowIndex+"  "+grouptable1);
                if(grouptable1!=null){
                    groupId=grouptable1.getId();
                    QueryWrapper<Groupdtable> queryWrapperStu=new QueryWrapper<>();
                    queryWrapperStu.eq("Uid",studentId)
                            .eq("classId",classId);
                    //插入到groupDTable
                    if(groupdtableMapper.selectOne(queryWrapperStu)!=null){
                        continue;
                    }
                    //判断结束，不是重复的进入下面的步骤
                    //更新num
                    grouptable1.setGroupNum(grouptable1.getGroupNum()+1);
                    grouptableMapper.update(grouptable1,queryWrapper);
                    //在小组细节表插入
                    groupdtable.setGroupId(groupId);
                    groupdtableMapper.insert(groupdtable);

                    //修改现在的学生的小组id
                    Usrtable usrtable=new Usrtable().setGroupIdNow(groupId);
                    usrtable.setId(Long.parseLong(studentId));
                    usrtableMapper.updateById(usrtable);

                    //在classdStutable中修改group相关的内容
                    QueryWrapper<Classdstutable> classdStutableQueryWrapper=new QueryWrapper<>();
                    classdStutableQueryWrapper.eq("stuId",studentId)
                            .eq("classId",classId);
                    Classdstutable classdStutable= classdStuMapper.selectOne(classdStutableQueryWrapper);
                    classdStutable.setGroupId(groupId)
                            .setGroupName(GroupName);
                    classdStuMapper.updateById(classdStutable);
                }
                else{
                    //说明原来不存在的
                    groupId=grouptableMapper.insert(grouptable);
//                    if(groupdtableMapper.selectById(Long.parseLong(studentId))!=null){
//                        continue;
//                    }
                    groupdtable.setGroupId(grouptable.getId());
                    groupdtableMapper.insert(groupdtable);
                    //修改现在的学生的小组id
                    Usrtable usrtable=new Usrtable().setGroupIdNow(grouptable.getId())
                                                    .setId(Long.parseLong(studentId));
                    usrtableMapper.updateById(usrtable);
//                    这个表现在用不上了
                    QueryWrapper<Classdstutable> classdStutableQueryWrapper=new QueryWrapper<>();
                    classdStutableQueryWrapper.eq("stuId",studentId)
                            .eq("classId",classId);
                    Classdstutable classdStutable= classdStuMapper.selectOne(classdStutableQueryWrapper);
                    classdStutable.setGroupId(grouptable.getId())
                            .setGroupName(GroupName);
                    classdStuMapper.updateById(classdStutable);
                }
//                groupTableList.add()

            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        //对数据做校验
    }

    //新建一个小组
    @Override
    public int InitGroup(String groupName, int year,int classId, List<Usrtable> usr,int TeachingClassId) {
        QueryWrapper<Grouptable> queryWrapper=new QueryWrapper<>();
        queryWrapper.eq("classId",classId)
                .eq("GroupName",groupName);
        String className=classtableMapper.selectById(classId).getClassName();
        if(grouptableMapper.selectOne(queryWrapper)!=null){
            throw new GroupExistException("请勿重复创建小组");
        }
        Date date=new Date();
        java.sql.Date sqlD=new java.sql.Date(date.getTime());

        Grouptable grouptable=new Grouptable();
        grouptable.setGroupNum(usr.size())
                .setModifiedtime(sqlD)
                .setClassId(classId)
                .setClassName(className)
                .setYear(year);
        int groupId=grouptableMapper.insert(grouptable);
        if(usr.size()!=0){
            //插入详情表
            Groupdtable groupdtable=new Groupdtable();
            groupdtable.setGroupId(grouptable.getId())
                    .setClassId(classId)
                    .setClassName(className);
            for(Usrtable user:usr){
                groupdtable.setUid(user.getId())
                        .setName(user.getName());
                groupdtableMapper.insert(groupdtable);
                grouptable.setGroupNum(grouptable.getGroupNum()+1);

                QueryWrapper<Classdstutable> classdStutableQueryWrapper=new QueryWrapper<>();
                classdStutableQueryWrapper.eq("stuId",user.getId())
                        .eq("className",className)
                        .eq("TeachingClassId",TeachingClassId);
                Classdstutable classdStutable= classdStuMapper.selectOne(classdStutableQueryWrapper);
                classdStutable.setGroupId(groupId)
                        .setGroupName(groupName);
                classdStuMapper.updateById(classdStutable);
            }
        }
        return grouptable.getId();
    }

    //修改小组info 组名就不给修改了
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateGroup(int GroupId, List<Usrtable> InsertUsr, List<Usrtable> DeleteUsr) {
        Date date=new Date();
        java.sql.Date sqlD=new java.sql.Date(date.getTime());
        Grouptable grouptable=grouptableMapper.selectById(GroupId);
        if(InsertUsr.size()!=0){
            for(Usrtable usr: InsertUsr){
                if(groupdtableMapper.selectById(usr.getId())!=null){
                    throw new MemberExistException("学生"+usr.getName()+"已在小组中");
                }
                else {
                    Groupdtable groupdtable=new Groupdtable();
                    groupdtable.setName(usr.getName())
                            .setGroupId(GroupId)
                            .setUid(usr.getId())
                            .setClassName(grouptable.getClassName());
                    groupdtableMapper.insert(groupdtable);
                    QueryWrapper<Classdstutable> classdStutableQueryWrapper=new QueryWrapper<>();
                    classdStutableQueryWrapper.eq("stuId",usr.getId())
                            .eq("className",grouptable.getClassName())
                            .eq("TeachingClassId",grouptable.getTeachingClassId());
                    Classdstutable classdStutable= classdStuMapper.selectOne(classdStutableQueryWrapper);
                    classdStutable.setGroupId(grouptable.getId())
                            .setGroupName(grouptable.getGroupName());
                    classdStuMapper.updateById(classdStutable);
                }
            }
            if(DeleteUsr.size()!=0){
                for (Usrtable usr:DeleteUsr){
                    if(groupdtableMapper.selectById(usr.getId())==null){
                        throw new MemberExistException("学生"+usr.getName()+"不存在在小组中");
                    }
                    else {
                        QueryWrapper<Groupdtable> queryWrapper=new QueryWrapper<>();
                        queryWrapper.eq("Uid",usr.getId());
                        groupdtableMapper.delete(queryWrapper);
                        QueryWrapper<Grouptable>queryWrapper1=new QueryWrapper<>();
                        queryWrapper1.eq("id",GroupId);
                        grouptableMapper.update(grouptable.setGroupNum(grouptable.getGroupNum()-1),queryWrapper1);

                        QueryWrapper<Classdstutable> classdStutableQueryWrapper=new QueryWrapper<>();
                        classdStutableQueryWrapper.eq("stuId",usr.getId())
                                .eq("className",grouptable.getClassName())
                                .eq("TeachingClassId",grouptable.getTeachingClassId());
                        Classdstutable classdStutable= classdStuMapper.selectOne(classdStutableQueryWrapper);
                        classdStutable.setGroupId(null)
                                .setGroupName(null);
                        classdStuMapper.updateById(classdStutable);
                    }
                }
            }
            grouptable=grouptableMapper.selectById(GroupId);
            if(grouptable.getGroupNum()==0)
                grouptableMapper.deleteById(GroupId);
        }
    }

    @Override
    public List<Grouptable> selectGro(Grouptable grouptable) {
        List<Grouptable> list=new ArrayList<>();
        QueryWrapper<Grouptable> queryWrapper=new QueryWrapper<>();
        queryWrapper.eq("classId",grouptable.getClassId());
//                .eq("id",grouptable.getId())
//                .eq("className",grouptable.getClassName())
//                .eq("year",grouptable.getYear())
//                .eq("GroupName",grouptable.getGroupName());
        list=grouptableMapper.selectList(queryWrapper);
        return list;
    }


    ///////////////////////////////
    public static boolean isValidGroupName(String groupName) {
        // 定义匹配的正则表达式
        String regex = "第[一二三四五六七八九十]+组";

        // 编译正则表达式
        Pattern pattern = Pattern.compile(regex);

        // 创建 Matcher 对象
        Matcher matcher = pattern.matcher(groupName);

        // 检查是否匹配
        return matcher.matches();
    }
}
