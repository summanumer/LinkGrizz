package com.whatsappconnect.security;

import java.io.IOException;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.env.Environment;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

/** Java owns auth; every unfinished business API stays denied. */
@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {
    @Bean
    SecurityFilterChain foundationSecurity(HttpSecurity http,Environment environment, org.springframework.beans.factory.ObjectProvider<com.whatsappconnect.auth.SessionService> sessions) throws Exception {
        boolean database=environment.matchesProfiles("database");
        if(database) {
            var cookies=new CookieCsrfTokenRepository();
            cookies.setCookieName("WC_CSRF");cookies.setCookiePath("/");
            cookies.setCookieCustomizer(builder->builder.httpOnly(true).sameSite("Lax"));
            http.csrf(csrf->csrf.csrfTokenRepository(cookies).ignoringRequestMatchers("/api/integrations/meta/webhook/*"));
            Set<String> origins=Arrays.stream(environment.getProperty("wc.auth.allowed-origins",
                "http://localhost:3001,http://127.0.0.1:3001").split(","))
                .map(String::strip).collect(Collectors.toUnmodifiableSet());
            http.addFilterBefore(new SignupOriginFilter(origins),CsrfFilter.class);
            http.addFilterBefore(new SessionIdentityFilter(sessions.getObject()),org.springframework.security.web.authentication.AnonymousAuthenticationFilter.class);
        }
        return http
                .authorizeHttpRequests(authorize -> {
                        if(database) {
                            authorize.requestMatchers(HttpMethod.GET,"/api/auth/csrf").permitAll();
                            authorize.requestMatchers(HttpMethod.GET,"/api/integrations/meta/webhook/*").permitAll();
                            authorize.requestMatchers(HttpMethod.POST,"/api/integrations/meta/webhook/*").permitAll();
                            authorize.requestMatchers(HttpMethod.GET,"/api/workspace/meta-app").authenticated();
                            authorize.requestMatchers(HttpMethod.PUT,"/api/workspace/meta-app").authenticated();
                            authorize.requestMatchers(HttpMethod.POST,"/api/workspace/meta-app/test").authenticated();
                            authorize.requestMatchers("/api/workspace/http-signing","/api/workspace/http-signing/*","/api/workspace/http-contacts","/api/workspace/flows/*/http/**").authenticated();
                            authorize.requestMatchers(HttpMethod.GET,"/api/workspace/flows","/api/workspace/flows/*").authenticated();
                            authorize.requestMatchers(HttpMethod.POST,"/api/workspace/flows","/api/workspace/flows/*/activate","/api/workspace/flows/*/pause").authenticated();
                            authorize.requestMatchers(HttpMethod.PUT,"/api/workspace/flows/*").authenticated();
                            authorize.requestMatchers("/api/workspace/contact-fields","/api/workspace/contacts","/api/workspace/contacts/*","/api/workspace/variables","/api/workspace/media","/api/workspace/media/*/content").authenticated();
                            authorize.requestMatchers(HttpMethod.GET,"/api/workspace/channels").authenticated();
                            authorize.requestMatchers(HttpMethod.POST,"/api/workspace/channels/whatsapp/manual","/api/workspace/channels/*/test","/api/workspace/channels/*/subscribe","/api/workspace/channels/*/register","/api/workspace/channels/*/reconnect","/api/workspace/channels/*/disconnect").authenticated();
                            authorize.requestMatchers(HttpMethod.PATCH,"/api/workspace/channels/*").authenticated();
                            authorize.requestMatchers(HttpMethod.POST,"/api/auth/sign-up/email","/api/auth/sign-in/email","/api/auth/request-password-reset","/api/auth/reset-password","/api/auth/verify-email").permitAll();
                            authorize.requestMatchers(HttpMethod.GET,"/api/auth/get-session","/api/auth-context","/api/dashboard/home").authenticated();
                            authorize.requestMatchers(HttpMethod.POST,"/api/auth/sign-out","/api/auth/send-verification-email","/api/auth/change-password","/api/auth/revoke-sessions").authenticated();
                        }
                        authorize
                        .requestMatchers(HttpMethod.GET, "/actuator/health",
                                "/actuator/health/liveness", "/actuator/health/readiness").permitAll()
                        .anyRequest().denyAll(); })
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                // Keep Spring's CSRF protection for unsafe requests.
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) ->
                                writeError(response, 401, "unauthorized"))
                        .accessDeniedHandler((request, response, exception) ->
                                writeError(response, 403, "forbidden")))
                .build();
    }

    private static void writeError(HttpServletResponse response, int status, String code) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write("{\"error\":\"" + code + "\"}");
    }
}
