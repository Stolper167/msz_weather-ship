package com.moonsail.weather;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.freemarker.FreeMarkerAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.util.TimeZone;

@SpringBootApplication(exclude = {FreeMarkerAutoConfiguration.class})
@EnableScheduling
@ComponentScan("com.moonsail.**")
@EnableTransactionManagement
@MapperScan("com.moonsail.weather.mapper")
public class Application {

    public static void main(String[] args) {
        // 设置JVM默认时区为东八区（北京时间）
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
        SpringApplication.run(Application.class, args);
    }

}