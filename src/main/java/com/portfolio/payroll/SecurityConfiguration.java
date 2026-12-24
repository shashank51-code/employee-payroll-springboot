package com.portfolio.payroll;

import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import java.util.Locale;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.*;
import java.util.List;

@Configuration
class SecurityConfiguration {
    @Bean BCryptPasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
    @Bean UserDetailsService users(BCryptPasswordEncoder encoder, ViewerAccountRepository accounts,
            @Value("${payroll.auth.viewer-password}") String viewer,
            @Value("${payroll.auth.hr-password:}") String hr) {
        String viewerHash=encoder.encode(viewer);
        String hrHash=hr.isBlank()?null:encoder.encode(hr);
        return raw -> {
            String username=raw.toLowerCase(Locale.ROOT);
            if(username.equals("viewer")) return User.withUsername(username).password(viewerHash).roles("VIEWER").build();
            if(username.equals("hr") && hrHash!=null) return User.withUsername(username).password(hrHash).roles("HR").build();
            ViewerAccount account=accounts.findById(username).orElseThrow(()->new UsernameNotFoundException("User not found"));
            return User.withUsername(account.username).password(account.passwordHash).roles("VIEWER").build();
        };
    }

    @Bean SecurityFilterChain chain(HttpSecurity http) throws Exception {
        http.cors(Customizer.withDefaults()).csrf(x->x.disable())
            .sessionManagement(x->x.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth->auth
                .requestMatchers(HttpMethod.OPTIONS,"/**").permitAll()
                .requestMatchers("/","/index.html","/styles.css","/app.js","/config.js","/favicon.svg","/actuator/health","/error").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/signup").permitAll()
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
