package com.amilingo.platform.module.contest.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 竞赛区的静态入口：把 /contest-app/ 与 /contest 指向打包后的 React 页面。 */
@Configuration
public class ContestWebConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/contest").setViewName("redirect:/contest-app/index.html#/competitions");
        registry.addViewController("/contest/").setViewName("redirect:/contest-app/index.html#/competitions");
        registry.addViewController("/contest-app").setViewName("forward:/contest-app/index.html");
        registry.addViewController("/contest-app/").setViewName("forward:/contest-app/index.html");
    }
}