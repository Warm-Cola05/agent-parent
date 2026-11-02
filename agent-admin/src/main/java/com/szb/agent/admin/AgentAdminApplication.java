package com.szb.agent.admin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class AgentAdminApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgentAdminApplication.class, args);
        System.out.println("========== agent start =============");
    }

}
