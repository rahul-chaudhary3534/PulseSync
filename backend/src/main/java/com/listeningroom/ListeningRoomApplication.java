package com.listeningroom;

import com.listeningroom.shared.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class ListeningRoomApplication {

    public static void main(String[] args) {
        SpringApplication.run(ListeningRoomApplication.class, args);
    }
}
