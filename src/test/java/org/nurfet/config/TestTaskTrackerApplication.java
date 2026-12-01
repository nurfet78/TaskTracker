package org.nurfet.config;

import org.nurfet.tasktracker.TaskTrackerApplication;
import org.springframework.boot.SpringApplication;

public class TestTaskTrackerApplication {

    public static void main(String[] args) {
        SpringApplication
                .from(TaskTrackerApplication::main)
                .with(ContainersConfig.class, DevModeBannerConfig.class)
                .withAdditionalProfiles("dev")
                .run(args);
    }
}
