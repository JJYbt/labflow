package com.labflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.mongo.MongoAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(exclude=MongoAutoConfiguration.class)
@EnableScheduling
public class LabFlowApplication {
    public static void main(String[] args) { SpringApplication.run(LabFlowApplication.class, args); }
}
