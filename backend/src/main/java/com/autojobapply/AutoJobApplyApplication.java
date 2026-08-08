package com.autojobapply;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AutoJobApplyApplication {

    public static void main(String[] args) {
        SpringApplication.run(AutoJobApplyApplication.class, args);
    }
}
