package com.example.emb.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.example.emb.entity.Stuworktable;
import com.example.emb.entity.Worktable;
import com.example.emb.entity.pjo.MiniWork;
import com.example.emb.mapper.StuworktableMapper;
import com.example.emb.mapper.WorktableMapper;
import com.example.emb.service.StudentService;

import com.example.emb.service.exception.NoRightToAccessException;
import com.example.emb.service.exception.UnableToWriteException;
import com.example.emb.service.exception.upLoadFailedException;
import com.example.emb.until.JsonResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.models.auth.In;
import jdk.dynalink.linker.LinkerServices;
import org.checkerframework.checker.units.qual.A;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpSession;
import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@Api(tags = "学生的基本操作")
@RequestMapping("/zjgsEmb/Stu")

//主要就是写学生的器材上的操作
//第二个是写学生在作业上的操作
public class StuController {
    @Autowired
    StudentService studentService;
    @Autowired
    StuworktableMapper stuworktableMapper;
    @Autowired
    WorktableMapper worktableMapper;

    //查看教师发布的和自己有关联的作业
    @ApiOperation("查看教师发布的和自己有关联的作业")
    @GetMapping("/getAllMyWorks")
    public JsonResult<List<MiniWork>> getMyWorks(HttpSession session){
        int GroupId=Integer.parseInt(session.getAttribute("groupId").toString());
        Long Uid=Long.parseLong(session.getAttribute("uid").toString());
        List<MiniWork> list=studentService.GetWorkList(GroupId);
        return new JsonResult<List<MiniWork>>(200,list);
    }
    @ApiOperation("查看是不是已经有了的（判断是不是要新建作业）")
    @GetMapping("/GetIsExist")
    public JsonResult<Boolean> GetIsExist(HttpSession session,int workId){
        int GroupId=Integer.parseInt(session.getAttribute("groupId").toString());
        return new JsonResult<Boolean>(200,studentService.JudgeIsExist(GroupId,workId));
    }

    //新建作业（在教师发布的作业列表中）
    @ApiOperation("初始化/新建作业")
    @PostMapping("/InitHomeWork")
    public JsonResult<Stuworktable> InitWork(HttpSession session, int workId){
        int GroupId=Integer.parseInt(session.getAttribute("groupId").toString());
        Stuworktable stuworktable=studentService.InitGroupWork(GroupId,workId);
        return new JsonResult<Stuworktable>(200,stuworktable);
    }

    //查看作业内容，同时作为刷新的功能
    @ApiOperation("查看文本内容")
    @GetMapping("/readWorkDoc")
    public JsonResult<String> readWorkDoc(HttpSession session,int workId){
        int GroupId=Integer.parseInt(session.getAttribute("groupId").toString());
        Long Uid=Long.parseLong(session.getAttribute("uid").toString());
        try {
            String doc=studentService.getWorkDoc(Uid,GroupId,workId);
            return new JsonResult<String>(200,doc);
        }catch (NoRightToAccessException e){
            return new JsonResult<String>(601);
        }
    }

    //修改作业
    /**
     * 先在前端判断，再进行上传
     */
    @ApiOperation("修改作业")
    @GetMapping("/UpdateWork")
    public JsonResult<String> UpdateWork(HttpSession session,int workId,String NewDoc){
        int GroupId=Integer.parseInt(session.getAttribute("groupId").toString());
        Long Uid =Long.parseLong(session.getAttribute("uid").toString());
        try {
            Stuworktable stuworktable=studentService.UpdateGroupWork(Uid,GroupId,workId,NewDoc);
            return new JsonResult<String>(200,stuworktable.getWorkDoc());
        }catch (NoRightToAccessException e){
            return new JsonResult<String>(601);
        }catch (UnableToWriteException e2){
            return new JsonResult<String >(602);
        }

    }

    //上传和作业有关联的video
    //限制上传视频的大小
    @ApiOperation("上传作业视频")
    @PostMapping("/PostWorkVideo")
    public JsonResult<String> PosWorkVideo(MultipartFile file ,int WorkId){
        try {
            if (!file.getContentType().startsWith("video/")) {
                return new JsonResult<String>(604); // 返回错误代码，表示不是视频类型
            }
            if (file.getSize() > 350 * 1024 * 1024) {
                return new JsonResult<String>(605); // 返回错误代码，表示文件过大
            }
            studentService.upLoadFiles(file,WorkId,"Video");
            return new JsonResult<String>(200,"成功");
        }catch (upLoadFailedException e){
            return new JsonResult<String>(603);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return new JsonResult<String>(500);
    }

    //上传和作业有关联的zip
    //zip是全部的文件，限制大小500MB
    @ApiOperation("上传作业视频")
    @PostMapping("/PostWorkZip")
    public JsonResult<String> PosWorkZip(MultipartFile file ,HttpSession session,int WorkId){
        try {
            // 判断文件是否是zip类型
            String originalFilename = file.getOriginalFilename();
            if (originalFilename == null || !originalFilename.toLowerCase().endsWith(".zip")) {
                return new JsonResult<String>(606); // 返回错误代码，表示不是zip类型
            }

            // 判断文件大小是否小于500MB
            if (file.getSize() > 500 * 1024 * 1024) {
                return new JsonResult<String>(606); // 返回错误代码，表示文件过大
            }

            studentService.upLoadFiles(file, WorkId, "Zip");
            return new JsonResult<String>(200);
        } catch (upLoadFailedException e) {
            return new JsonResult<String>(603); // 返回上传失败的错误代码
        } catch (Exception e) {
            e.printStackTrace();
        }
        return new JsonResult<>(500);
    }

    ///////////////////////////////////////
    @ApiOperation("4-22 通过workId,GroupId 查询作业，如果没有新建再返回")
    @GetMapping("/selectHomeWorkByTeacherWorkIdAndGroupId")
    private JsonResult<Stuworktable> selectHomeWorkByTeacherWorkIdAndStuworkId(int TeacherWorkId,int groupId){
        QueryWrapper<Stuworktable> queryWrapper =new QueryWrapper<>();
        queryWrapper.eq("groupId",groupId)
                .eq("workid",TeacherWorkId);
        Stuworktable stuworktable = stuworktableMapper.selectOne(queryWrapper);
        if(stuworktable == null){
            //新建作业
            Worktable worktable = worktableMapper.selectById(TeacherWorkId);
            Stuworktable newStuWorkTable =new Stuworktable();
            newStuWorkTable.setGroupId(groupId)
                    .setWorkid(TeacherWorkId);
            if(worktable.getModel()!=null){
                newStuWorkTable.setWorkDoc(worktable.getModel());
            }
            stuworktableMapper.insert(newStuWorkTable);
            return new JsonResult<Stuworktable>(200,newStuWorkTable);
        }
        return new JsonResult<Stuworktable>(200,stuworktable);
    }

    @ApiOperation("4-22 更新学生的作业")
    @PostMapping("/updateStuHomeWork")
    private JsonResult updateStuHomeWork(String workDoc,String InfoUrl,String Video,int StuWorkId){
        UpdateWrapper<Stuworktable>updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("id",StuWorkId);
        updateWrapper.set("workDoc",workDoc)
                .set("video",Video)
                .set("zip", InfoUrl);
        stuworktableMapper.update(null,updateWrapper);
        return new JsonResult(200);
    }

}
