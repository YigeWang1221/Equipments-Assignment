//package com.example.emb.config;
//
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.security.config.annotation.web.builders.HttpSecurity;
//import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
//import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
//import org.springframework.security.core.userdetails.UserDetailsService;
//import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
//import org.springframework.security.crypto.password.PasswordEncoder;
//
////@Configuration
////@EnableWebSecurity
////public class SecurityConfig extends WebSecurityConfigurerAdapter {
////    @Override
////    protected void configure(HttpSecurity http) throws Exception {
////        http
////                .authorizeRequests()
////                .antMatchers("/swagger-ui.html").permitAll()
////                .antMatchers("/webjars/**").permitAll()
////                .antMatchers("/swagger-resources/**").permitAll()
////                .antMatchers("/v2/*").permitAll()
////                .antMatchers("/csrf").permitAll()
////                .antMatchers("/").permitAll()
////                .anyRequest().authenticated()
////                .and()
////                .formLogin()
////        ;
////    }
////}
////@Configuration
////@EnableWebSecurity
////public class SecurityConfig extends WebSecurityConfigurerAdapter {
////    @Override
////    protected void configure(HttpSecurity http) throws Exception {
////        http
////                .authorizeRequests()
////                .antMatchers("/**").permitAll() // 允许所有路径的请求
////                .and()
////                .formLogin();
////    }
////}
//@Configuration
//@EnableWebSecurity
//public class SecurityConfig extends WebSecurityConfigurerAdapter {
//
//    @Override
//    protected void configure(HttpSecurity http) throws Exception {
//        http
//                .authorizeRequests()
//                .antMatchers("/**").permitAll() // 允许所有请求匿名访问
//                .and()
//                .csrf().disable(); // 关闭CSRF保护
//    }
//}
