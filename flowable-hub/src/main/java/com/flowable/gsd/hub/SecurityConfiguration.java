package com.flowable.gsd.hub;

import com.flowable.autoconfigure.hub.security.HubHttpSecurityCustomizer;
import com.flowable.autoconfigure.hub.security.servlet.ActuatorRequestMatcher;
import com.flowable.autoconfigure.hub.security.servlet.HubPathRequest;
import com.flowable.hub.engine.api.idm.HubPrivileges;
import com.flowable.hub.security.spring.web.authentication.AjaxAuthenticationFailureHandler;
import com.flowable.hub.security.spring.web.authentication.AjaxAuthenticationSuccessHandler;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.actuate.info.InfoEndpoint;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.util.matcher.DispatcherTypeRequestMatcher;

/**
 * Sign-in to Hub with its own users (admin/test), as in Flowable's Hub application: the Hub starter
 * brings no security of its own. Basic authentication only; the Hub application's OAuth2 variant is left out.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SecurityConfiguration {

    /** Actuator: health and info for everyone, the rest for Hub admins, with HTTP basic. */
    @Bean
    @Order(6)
    public SecurityFilterChain actuatorSecurity(HttpSecurity http) {
        http
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                .securityMatcher(new ActuatorRequestMatcher())
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(EndpointRequest.to(InfoEndpoint.class, HealthEndpoint.class)).permitAll()
                        .requestMatchers(EndpointRequest.toAnyEndpoint()).hasAuthority(HubPrivileges.ACCESS_ADMIN)
                        .anyRequest().denyAll())
                .httpBasic(Customizer.withDefaults());
        return http.build();
    }

    /** Hub's UI and REST API: the login form of the Hub frontend posts to /auth/login. */
    @Bean
    @Order(10)
    public SecurityFilterChain hubSecurity(HttpSecurity http, ObjectProvider<HubHttpSecurityCustomizer> hubCustomizers) {
        for (HubHttpSecurityCustomizer customizer : hubCustomizers.orderedStream().toList()) {
            customizer.customize(http);
        }
        http
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .logout(logout -> logout.logoutUrl("/auth/logout").logoutSuccessUrl("/"))
                // Answer 401 instead of redirecting to a login page or showing the browser's basic auth popup
                .exceptionHandling(exceptions -> exceptions
                        .defaultAuthenticationEntryPointFor((request, response, e) -> {
                        }, new DispatcherTypeRequestMatcher(DispatcherType.ERROR))
                        .defaultAuthenticationEntryPointFor(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED), AnyRequestMatcher.INSTANCE))
                .formLogin(form -> form
                        .loginProcessingUrl("/auth/login")
                        .successHandler(new AjaxAuthenticationSuccessHandler())
                        .failureHandler(new AjaxAuthenticationFailureHandler()))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HubPathRequest.toStaticResources().atCommonLocations()).permitAll()
                        .anyRequest().authenticated())
                .httpBasic(Customizer.withDefaults());
        return http.build();
    }
}
