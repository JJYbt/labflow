package com.labflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class LabFlowApplication {
    public static void main(String[] args) { SpringApplication.run(LabFlowApplication.class, args); }
}
