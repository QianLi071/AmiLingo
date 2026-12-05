package com.amilingo.platform.module.career.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 就业模块的静态入口：Spring Boot 只为站点根目录提供 index.html，
 * 子目录 /career/ 与 /career-app/ 需要显式转发，否则返回 404。
 */
@Configuration
public class CareerWebConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/career").setViewName("redirect:/career-app/index.html#/jobs");
        registry.addViewController("/career/").setViewName("redirect:/career-app/index.html#/jobs");
        registry.addViewController("/career-app").setViewName("forward:/career-app/index.html");
        registry.addViewController("/career-app/").setViewName("forward:/career-app/index.html");
    }
}
