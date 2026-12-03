package com.abc.bsp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
public class BankstatementprocessorApplication {

    public static void main(String[] args) {
        System.setProperty("java.awt.headless", "true");
        ConfigurableApplicationContext context = SpringApplication.run(BankstatementprocessorApplication.class, args);
        int exitCode = SpringApplication.exit(context);
        System.exit(exitCode);
    }

}
