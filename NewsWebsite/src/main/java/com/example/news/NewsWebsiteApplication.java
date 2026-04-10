package com.example.news;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.boot.autoconfigure.domain.EntityScan;

@SpringBootApplication
@EnableJpaRepositories("com.example.news.repository") // Forces scan of repo
@EntityScan("com.example.news.entity")               // Forces scan of entity
public class NewsWebsiteApplication {
    public static void main(String[] args) {
        SpringApplication.run(NewsWebsiteApplication.class, args);
    }
}