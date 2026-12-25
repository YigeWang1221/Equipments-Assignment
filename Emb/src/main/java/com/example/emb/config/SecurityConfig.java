package com.example.emb.config;

import com.example.emb.security.JwtAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import javax.servlet.http.HttpServletResponse;

/**
 * Spring Security 5.7 stateless JWT configuration with 3-tier RBAC
 * ({@code ROLE_ADMIN}, {@code ROLE_TEACHER}, {@code ROLE_STUDENT}).
 */
@Configuration
@EnableWebSecurity
@EnableGlobalMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors().and()
                .csrf().disable()
                .sessionManagement()
                    .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                    .and()
                .exceptionHandling()
                    .authenticationEntryPoint((request, response, authException) -> {
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        response.setContentType("application/json;charset=UTF-8");
                        response.getWriter().write("{\"state\":401,\"message\":\"Unauthorized\"}");
                    })
                    .accessDeniedHandler((request, response, accessDeniedException) -> {
                        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                        response.setContentType("application/json;charset=UTF-8");
                        response.getWriter().write("{\"state\":403,\"message\":\"Forbidden\"}");
                    })
                    .and()
                .authorizeRequests()
                    .antMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                    .antMatchers(
                            "/api/v1/auth/login",
                            "/Usr/logIn",
                            "/Usr/getKaptcha",
                            "/ws/**",
                            "/swagger-ui/**",
                            "/swagger-ui.html",
                            "/swagger-resources/**",
                            "/webjars/**",
                            "/v2/api-docs/**",
                            "/actuator/health"
                    ).permitAll()
                    .antMatchers(
                            "/api/v1/admin/**",
                            "/api/v1/auth/revoke-user/**"
                    ).hasRole("ADMIN")
                    .antMatchers(
                            "/api/v1/exports/**",
                            "/api/v1/borrows/*/approve",
                            "/api/v1/borrows/*/reject",
                            "/api/v1/borrows/*/return",
                            "/api/v1/analytics/**",
                            "/zjgsEmb/Teacher*/**"
                    ).hasAnyRole("TEACHER", "ADMIN")
                    .antMatchers(
                            "/api/v1/media/**",
                            "/api/v1/borrows/**",
                            "/zjgsEmb/EquipMent/**",
                            "/zjgsEmb/Stu/**"
                    ).hasAnyRole("STUDENT", "TEACHER", "ADMIN")
                    .anyRequest().authenticated()
                    .and()
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
