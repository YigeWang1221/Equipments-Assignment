package com.example.emb;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import springfox.documentation.swagger2.annotations.EnableSwagger2;
import springfox.documentation.swagger2.configuration.Swagger2DocumentationConfiguration;

@Configuration
@EnableScheduling
@MapperScan("com.example.emb.mapper")
@SpringBootApplication(exclude = {SecurityAutoConfiguration.class })
@EnableWebMvc
public class EmbApplication {

    public static void main(String[] args) {
        SpringApplication.run(EmbApplication.class, args);
    }

}
