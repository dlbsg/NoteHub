package com.example.notehub.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Spring Security 配置类。
 *
 * <p>本类定义了三件核心事情：
 * 1. 密码加密器（BCrypt）——注册加密、登录校验都用它；
 * 2. 认证管理器（AuthenticationManager）——登录时校验用户名密码；
 * 3. 安全过滤链（SecurityFilterChain）——决定哪些接口公开、哪些需要登录。</p>
 *
 * <p>注意本项目使用 Spring Security 7，采用 Lambda DSL 写法，
 * 不再使用已废弃的 WebSecurityConfigurerAdapter 和 antMatchers。</p>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RestAuthenticationHandler restAuthenticationHandler;
    private final CorsConfigurationSource corsConfigurationSource;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          RestAuthenticationHandler restAuthenticationHandler,
                          CorsConfigurationSource corsConfigurationSource) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.restAuthenticationHandler = restAuthenticationHandler;
        this.corsConfigurationSource = corsConfigurationSource;
    }

    /**
     * BCrypt 密码加密器。
     * BCrypt 是一种单向哈希算法，自带随机盐，同一密码每次加密结果都不同，
     * 无法从哈希反推明文，是行业标准的密码存储方案。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 认证管理器：登录流程通过它校验用户名和密码。
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    /**
     * 安全过滤链：定义接口访问规则。
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // 启用 CORS：使用 CorsConfig 中定义的跨域规则，放行前端开发服务器
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                // 关闭 CSRF：本项目是无状态的 JWT 鉴权，不依赖 Cookie/Session，无需 CSRF 防护
                .csrf(csrf -> csrf.disable())
                // 无状态：不创建 HTTP Session，身份完全由 JWT 承载
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 接口授权规则
                .authorizeHttpRequests(auth -> auth
                        // 注册和登录是公开接口（任何未登录用户都需要先注册/登录）
                        .requestMatchers("/api/auth/**").permitAll()
                        // 其余接口默认需要登录
                        .anyRequest().authenticated()
                )
                // 把 JWT 过滤器加到用户名密码过滤器之前，先解析 Token 建立身份
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                // 未登录 / 无权限时返回统一的 JSON 结构
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(restAuthenticationHandler)
                        .accessDeniedHandler(restAuthenticationHandler)
                );

        return http.build();
    }
}
