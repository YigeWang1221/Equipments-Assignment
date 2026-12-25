package com.example.emb.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.emb.entity.Grouptable;
import com.example.emb.entity.Teacher;
import com.example.emb.entity.Usrtable;
import com.example.emb.mapper.GrouptableMapper;
import com.example.emb.mapper.UsrtableMapper;
import com.example.emb.service.UsrService;
//import com.example.emb.service.common.AliService;
import com.example.emb.service.common.AliService;
import com.example.emb.service.exception.PwdErrorException;
import com.example.emb.service.exception.SmsErrorException;
import com.example.emb.service.exception.UsrNotFoundException;
import com.example.emb.until.JsonResult;
import com.google.code.kaptcha.Producer;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.models.auth.In;
import org.checkerframework.checker.units.qual.A;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import springfox.documentation.spring.web.json.Json;

import javax.imageio.ImageIO;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

//学会使用try catch
@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@Api(tags = "用户 登陆，退出登陆的api")
@RequestMapping("/Usr")
public class UsrController {

    @Autowired
    UsrService usrService;
    @Autowired
    private Producer kaptchaProducer;
    @Autowired
    AliService aliService; //收发短信
    @Autowired
    UsrtableMapper usrtableMapper;
    @Autowired
    GrouptableMapper grouptableMapper;



    @ApiOperation("生成验证码")
    @GetMapping("/getKaptcha")
    public JsonResult<String> generateCaptcha(HttpSession session, HttpServletResponse response) {
        try {
            String text = kaptchaProducer.createText();
            BufferedImage image = kaptchaProducer.createImage(text);

            // 设置响应头
            response.setContentType("image/png");
            response.setHeader("Cache-Control", "no-store");
            response.setHeader("Pragma", "no-cache");

            // 将验证码图片写入到输出流
            OutputStream out = response.getOutputStream();
            ImageIO.write(image, "png", out);
            out.close();

            // 将验证码文本存入session，你的业务逻辑中可能需要用到验证码的文本
            session.setAttribute("kaptcha", text);
            return new JsonResult<String>(200, "验证码生成成功");
        } catch (IOException e) {
            e.printStackTrace();
            return new JsonResult<String>(405, "验证码生成失败");
        }
    }

    //发送短信应该在验证码核验无误之后实行的
    @ApiOperation("发送短信,因为没有备案，现在账号不用发送验证码")
    @PostMapping("/SmsMsg")
    private JsonResult<String > SmSMsgSend(String tele,HttpSession session){
        int randomNum = generateRandomNumber(10000, 99999);
        session.setAttribute("code",String.valueOf(randomNum));
        try {
            aliService.smsMessage(tele,randomNum);
        }catch (SmsErrorException e){
            return new JsonResult<String>(501,e.getMessage());
        }
        return new JsonResult<String >(200,"短信发送成功");
    }

    @ApiOperation("用户登录, 返回两个一个是 type用户类型，一个是现在的groupId")
    @GetMapping("/logIn")
    private JsonResult<List<String>> logIn(String username, String password ,HttpSession session) {
        try {
            // 调用 UserService 的登录方法
            String UserId=username;
            String UserPwd=password;
            //加入身份info的type加以区分
            //通过id长度判断是不是学生或者教师
            if(UserId.length()==11){
                Teacher teacher =usrService.TeacherLogin(username,password);
                if(teacher == null)
                    return new JsonResult<>(501);
                session.setAttribute("role","Teacher");
                List<String> list=new ArrayList<>();
                list.add("Teacher");
                list.add("null");
                return new JsonResult<List<String >>(200,list);
            }
            else if(UserId.length()==10){;
                Usrtable usr = usrService.logIn(UserId, UserPwd);
                if(usr == null)
                    return new JsonResult<>(501);
                session.setAttribute("role","Stu");
                int groupId=usr.getGroupIdNow();
                List<String> list=new ArrayList<>();
                list.add("Stu");
                list.add(String.valueOf(groupId));
                return new JsonResult<List<String>>(200,list);
            }
            else {
                session.setAttribute("role","Guest");
                return new JsonResult<>(300);
            }
        } catch (UsrNotFoundException | PwdErrorException e) {
            // 处理登录异常，可以返回特定的错误码和消息
            List<String> list=new ArrayList<>();
            list.add(e.getMessage());
            return new JsonResult<List<String>>(401, list);
        }
    }

    @ApiOperation("用户登出 (访客不用)")
    @PostMapping("/logout")
    public JsonResult logout(HttpSession session) {
        // 销毁session
        session.invalidate();
        return new JsonResult(200);
    }

    @ApiOperation("学生修改密码,可以使用")
    @PutMapping("/changePwd")
    private JsonResult changePwd(String oldPwd,String newPwd,String Uid){
        try {
            usrService.changePwd(Uid,oldPwd,newPwd);
        }catch (PwdErrorException e){
            return new JsonResult<>(402,"密码错误");
        }catch (Exception e) {
            // 捕获其他未预期的异常，可以进行通用的错误处理
            e.printStackTrace();
            return new JsonResult<>(500, "Internal Server Error");
        }
        return new JsonResult<>(200);
    }

//    访客 短信验证码怎么搞
    @ApiOperation("访客注册")
    @PostMapping("/register")
    private JsonResult<String> register(String tele,String pwd,HttpSession session,String kapt){
        //验证码
        if(!session.getAttribute("kaptcha").equals(kapt))
            return new JsonResult<String >(500,"验证码错误");
        return new JsonResult<>(200);
    }
//差一个短信
    @ApiOperation("访客登陆")
    @GetMapping("/cusLogin")
    private JsonResult<String> cusLogin(String tele,HttpSession session,String kapt){
        if(!session.getAttribute("kaptcha").equals(kapt))
            return new JsonResult<String >(500,"验证码错误");
        try {
            usrService.cusLogIn(tele);
            session.setAttribute("Type","Cus");
        }catch (UsrNotFoundException e){
            return new JsonResult<String>(402,e.getMessage());
        }
        return new JsonResult<>(200);
    }

//httpSession

    //////////
    private static int generateRandomNumber(int min, int max) {
        Random random = new Random();
        return random.nextInt(max - min + 1) + min;
    }

    /////////////////////////
    // 通过uid获得现在的groupId
    @ApiOperation("通过uid获得现在的groupId")
    @GetMapping("/getGroupIdBystuId")
    private JsonResult<Integer> getGroupIdBystuId(Long StuId){
        Usrtable usr= usrtableMapper.selectById(StuId);
        int groupId = usr.getGroupIdNow();
        return new JsonResult<Integer>(200,groupId);
    }

    // 通过uid获得现在的groupId
    @ApiOperation("通过uid获得现在的classId")
    @GetMapping("/getClassIdByStuId")
    private JsonResult<Integer> getGroupIdByClassId(Long StuId){
        Usrtable usr= usrtableMapper.selectById(StuId);
        int groupId = usr.getGroupIdNow();
        Grouptable grouptable = grouptableMapper.selectById(groupId);
        int classId = grouptable.getClassId();
        return new JsonResult<Integer>(200,classId);
    }


}
