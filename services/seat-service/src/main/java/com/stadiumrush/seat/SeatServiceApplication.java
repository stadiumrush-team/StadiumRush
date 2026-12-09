package com.stadiumrush.seat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = "com.stadiumrush")
@EnableFeignClients
@EnableScheduling
public class SeatServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(SeatServiceApplication.class, args);
    }
}
