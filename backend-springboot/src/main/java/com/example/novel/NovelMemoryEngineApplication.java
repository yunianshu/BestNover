package com.example.novel;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class NovelMemoryEngineApplication {
    public static void main(String[] args) {
        SpringApplication.run(NovelMemoryEngineApplication.class, args);
    }
}
