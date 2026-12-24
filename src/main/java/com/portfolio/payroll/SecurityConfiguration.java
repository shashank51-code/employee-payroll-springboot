package com.portfolio.payroll;

import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.*;
import java.util.List;

@Configuration
class SecurityConfiguration {
    @Bean BCryptPasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
    @Bean InMemoryUserDetailsManager users(BCryptPasswordEncoder encoder,
            @Value("${payroll.auth.viewer-password}") String viewer,
            @Value("${payroll.auth.hr-password:}") String hr) {
        var manager = new InMemoryUserDetailsManager();
        manager.createUser(User.withUsername("viewer").password(encoder.encode(viewer)).roles("VIEWER").build());
        if(!hr.isBlank()) manager.createUser(User.withUsername("hr").password(encoder.encode(hr)).roles("HR").build());
        return manager;
    }

    @Bean SecurityFilterChain chain(HttpSecurity http) throws Exception {
        http.cors(Customizer.withDefaults()).csrf(x->x.disable())
            .sessionManagement(x->x.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth->auth
                .requestMatchers(HttpMethod.OPTIONS,"/**").permitAll()
                .requestMatchers("/","/index.html","/styles.css","/app.js","/config.js","/favicon.svg","/actuator/health","/error").permitAll()
                .requestMatchers(HttpMethod.GET,"/api/**").hasAnyRole("VIEWER","HR")
                .requestMatchers("/api/**").hasRole("HR").anyRequest().denyAll())
            .httpBasic(basic->basic.authenticationEntryPoint((request,response,ex)-> {
                response.setStatus(401); response.setContentType("application/json");
                response.getWriter().write("{\"status\":401,\"message\":\"Sign in to continue\"}");
            }))
            .exceptionHandling(x-> x.authenticationEntryPoint((request,response,ex)-> {
                response.setStatus(401); response.setContentType("application/json");
                response.getWriter().write("{\"status\":401,\"message\":\"Sign in to continue\"}");
            }).accessDeniedHandler((request,response,ex)-> {
                response.setStatus(403); response.setContentType("application/json");
                response.getWriter().write("{\"status\":403,\"message\":\"This action requires HR access\"}");
            }));
        return http.build();
    }
    @Bean CorsConfigurationSource corsConfigurationSource(@Value("${payroll.allowed-origin:}") String origin) {
        CorsConfiguration cfg=new CorsConfiguration();
        if(!origin.isBlank()) cfg.setAllowedOrigins(List.of(origin.split(",")));
        cfg.setAllowedMethods(List.of("GET","POST","PUT","PATCH","OPTIONS"));
        cfg.setAllowedHeaders(List.of("Authorization","Content-Type"));
        cfg.setAllowCredentials(false);
        UrlBasedCorsConfigurationSource source=new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**",cfg); return source;
    }
}
