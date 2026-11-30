package com.liga.futbol.encuentro;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class EncuentroServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(EncuentroServiceApplication.class, args);
    }
}
