package com.example.emb.config;

import com.example.emb.interceptors.LogInInterceptor;
import com.example.emb.interceptors.StuInterceptor;
import com.example.emb.interceptors.TeacherInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer  {

    @Autowired
    LogInInterceptor logInInterceptor;
    @Autowired
    TeacherInterceptor teacherInterceptor;
    @Autowired
    StuInterceptor stuInterceptor;

    //允许跨域的前端地址来自配置 app.cors.allowed-origins（环境变量 CORS_ALLOWED_ORIGINS，逗号分隔），代码中不再写死服务器 IP
    @Value("${app.cors.allowed-origins:http://localhost:8090}")
    private String[] allowedOrigins;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "DELETE")
                .allowCredentials(true)
                .allowedHeaders("*");
    }
    //注册拦截器的规则
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        //顺序1，拦截器拦截是否登陆
        registry.addInterceptor(logInInterceptor)
                .addPathPatterns("/**")  // 指定拦截器的路径模式，拦截全部
                .excludePathPatterns("/Usr/logIn","/upload/*","/swagger-ui")// 排除登录接口和错误处理接口
                .order(1);

        //相同顺序2,包含学生、教师的判定
        registry.addInterceptor(teacherInterceptor)
                .addPathPatterns("/zjgsEmb/TeacherClass","/zjgsEmb/TeacherManageStu","/zjgsEmb/TeacherWork")  // 指定拦截器的路径模式，拦截教师相关的
                .excludePathPatterns("/Usr/logIn","/upload/*","/swagger-ui")// 排除登录接口和错误处理接口
                .order(2);
        registry.addInterceptor(stuInterceptor)
                .addPathPatterns("/zjgsEmb/Stu")  // 指定拦截器的路径模式，拦截教师相关的
                .excludePathPatterns("/Usr/logIn","/upload/*","/swagger-ui")// 排除登录接口和错误处理接口
                .order(2);
    }

}
