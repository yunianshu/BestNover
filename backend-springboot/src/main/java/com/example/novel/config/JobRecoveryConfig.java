package com.example.novel.config;

import com.example.novel.service.JobService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class JobRecoveryConfig implements CommandLineRunner {

    private final JobService jobService;

    @Override
    public void run(String... args) {
        int count = jobService.markRunningJobsAsInterrupted();
        if (count > 0) {
            log.info("后端启动时已清理 {} 个运行中自动化任务", count);
        }
    }
}
