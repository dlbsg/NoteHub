package com.example.notehub.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

/**
 * 跨域（CORS）配置。
 *
 * <p>前端开发服务器（Vite，默认 http://localhost:5173）与后端（http://localhost:8080）
 * 不同源，浏览器的同源策略会拦截前端的直连请求。本配置放行指定来源，
 * 允许携带 JWT 头，保证前后端分离开发能正常调用。</p>
 *
 * <p>生产环境可将 allowOrigins 改为实际部署域名，通过环境变量覆盖更灵活。
 * 这里默认放行本机常用开发端口。</p>
 */
@Configuration
public class CorsConfig {

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // 允许的前端来源（Vite 开发服务器常用端口 + 本地文件预览）
        config.setAllowedOrigins(List.of(
                "http://localhost:5173",
                "http://127.0.0.1:5173",
                "http://localhost:5174",
                "http://127.0.0.1:5174"
        ));

        // 允许的请求方法
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));

        // 允许的请求头：Authorization 用于携带 JWT，Content-Type 用于 JSON/文件上传
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "Origin"));

        // 允许携带凭证（Cookie 等），本项目用 JWT，保留以便扩展
        config.setAllowCredentials(true);

        // 预检请求缓存时间（秒）
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        // 对所有 /api/** 接口生效
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
