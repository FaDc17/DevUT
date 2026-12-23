package com.devut;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DevutApplication {
    public static void main(String[] args) {
        SpringApplication.run(DevutApplication.class, args);
    }
}
