package com.manoj.catalog.products;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;

/** The part of the app that knows nothing about the web. Spring finds the beans in this package by itself. */
@Configuration
@ComponentScan
@PropertySource("classpath:catalog.properties")
public class AppConfig {

    /** A bean, so tests can choose what day it is. */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
