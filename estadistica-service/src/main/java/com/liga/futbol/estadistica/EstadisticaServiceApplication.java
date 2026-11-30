package com.liga.futbol.estadistica;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class EstadisticaServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(EstadisticaServiceApplication.class, args);
    }
}
