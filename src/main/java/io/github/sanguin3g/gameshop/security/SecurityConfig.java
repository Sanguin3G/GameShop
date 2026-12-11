package io.github.sanguin3g.gameshop.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Who may open which page. Everything not listed needs a login.
 * <p>
 * Compared with the JSP version, where each servlet checked the session by hand, the rules
 * live in one place and are enforced before any controller runs.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            UserDetailsService userDetailsService,
                                            @Value("${gameshop.remember-me-key}") String rememberMeKey) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        // Browsing, profiles and the cart are open to guests; login is asked for at checkout.
                        .requestMatchers("/", "/games/**", "/discover/**", "/search/**", "/about", "/cart/**", "/u/**",
                                "/login", "/register", "/error",
                                "/css/**", "/js/**", "/images/**", "/favicon.ico").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .defaultSuccessUrl("/", false) // go back to the page that asked for login
                        .permitAll())
                .rememberMe(remember -> remember
                        .key(rememberMeKey)
                        .userDetailsService(userDetailsService)
                        .tokenValiditySeconds(14 * 24 * 60 * 60))
                .logout(logout -> logout
                        .logoutSuccessUrl("/?logout"));
        // CSRF protection stays on (the default). Forms get the token from Thymeleaf automatically;
        // HTMX requests send it in a header (see layout.html).
        return http.build();
    }

    /** BCrypt with the default strength (10), the same cost as the seeded demo hashes. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
