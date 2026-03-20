package com.baseagent.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

@Configuration
public class SecurityConfig {

    private static final String API_KEY_HEADER = "X-API-Key";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, AgentProperties agentProperties) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/health").permitAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(new ApiKeyAuthFilter(agentProperties), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private static class ApiKeyAuthFilter extends OncePerRequestFilter {
        private final AgentProperties agentProperties;

        private ApiKeyAuthFilter(AgentProperties agentProperties) {
            this.agentProperties = agentProperties;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request,
                                        jakarta.servlet.http.HttpServletResponse response,
                                        jakarta.servlet.FilterChain filterChain) throws IOException, jakarta.servlet.ServletException {
            if ("/health".equals(request.getRequestURI())) {
                filterChain.doFilter(request, response);
                return;
            }

            String configuredKey = agentProperties.getApiKey();
            if (configuredKey == null || configuredKey.isBlank()) {
                response.sendError(500);
                return;
            }

            String providedKey = request.getHeader(API_KEY_HEADER);
            if (providedKey == null || !MessageDigest.isEqual(
                    providedKey.getBytes(StandardCharsets.UTF_8),
                    configuredKey.getBytes(StandardCharsets.UTF_8))) {
                response.sendError(401);
                return;
            }

            AbstractAuthenticationToken authentication = new AbstractAuthenticationToken(
                    List.of(new SimpleGrantedAuthority("ROLE_API"))) {
                @Override
                public Object getCredentials() {
                    return "redacted";
                }

                @Override
                public Object getPrincipal() {
                    return "api-key";
                }
            };
            authentication.setAuthenticated(true);
            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(authentication);

            filterChain.doFilter(request, response);
        }
    }
}
