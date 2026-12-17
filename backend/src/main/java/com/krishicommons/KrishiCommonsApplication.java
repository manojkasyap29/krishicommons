package com.krishicommons;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class KrishiCommonsApplication {

    public static void main(String[] args) {
        SpringApplication.run(KrishiCommonsApplication.class, args);
    }
}
