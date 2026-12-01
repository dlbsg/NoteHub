package com.example.notehub;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.example.notehub.mapper")
public class NoteHubApplication {

    public static void main(String[] args) {
        SpringApplication.run(NoteHubApplication.class, args);
    }
}