package cr.ac.utn.helpdesk.security;

import cr.ac.utn.helpdesk.service.AuditService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.session.HttpSessionEventPublisher;

import java.util.Collection;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final CustomAccessDeniedHandler accessDeniedHandler;
    private final LoginAttemptService loginAttemptService;
    private final AuditService auditService;

    public SecurityConfig(CustomAccessDeniedHandler accessDeniedHandler,
                          LoginAttemptService loginAttemptService,
                          AuditService auditService) {
        this.accessDeniedHandler = accessDeniedHandler;
        this.loginAttemptService = loginAttemptService;
        this.auditService = auditService;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    public static void expirarSesionesDeUsuarios(SessionRegistry sessionRegistry, Collection<String> usernames) {
        if (sessionRegistry == null || usernames == null || usernames.isEmpty()) {
            return;
        }
        for (Object principal : sessionRegistry.getAllPrincipals()) {
            if (principal instanceof UserDetails userDetails && usernames.contains(userDetails.getUsername())) {
                for (SessionInformation info : sessionRegistry.getAllSessions(principal, false)) {
                    info.expireNow();
                }
            }
        }
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(Customizer.withDefaults())

            .headers(headers -> headers
                .frameOptions(frame -> frame.deny())
                .contentTypeOptions(Customizer.withDefaults())
                .httpStrictTransportSecurity(hsts -> hsts
                    .includeSubDomains(true)
                    .maxAgeInSeconds(31536000)
                )
                .contentSecurityPolicy(csp -> csp
                    .policyDirectives(
                        "default-src 'self'; " +
                        "script-src 'self' https://cdn.jsdelivr.net; " +
                        "style-src 'self' https://cdn.jsdelivr.net; " +
                        "font-src 'self' https://cdn.jsdelivr.net data:; " +
                        "img-src 'self' data:; " +
                        "form-action 'self'; " +
                        "object-src 'none'; " +
                        "base-uri 'self'; " +
                        "frame-ancestors 'none'"
                    )
                )
                .referrerPolicy(referrer -> referrer
                    .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)
                )
            )

            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/css/**", "/js/**", "/images/**", "/access-denied").permitAll()

                .requestMatchers("/admin/**").hasRole("SUPERADMIN")

                .requestMatchers(HttpMethod.GET, "/tickets/report/critical").hasAuthority("VIEW_REPORTS")
                .requestMatchers("/tickets/new", "/tickets/create").hasAuthority("TICKET_CREATE")
                .requestMatchers("/tickets/*/edit").hasAuthority("TICKET_EDIT")
                .requestMatchers(HttpMethod.POST, "/tickets/*/assign", "/tickets/*/status", "/tickets/*/comment").hasAuthority("TICKET_EDIT")
                .requestMatchers(HttpMethod.POST, "/tickets/*/delete").hasAuthority("TICKET_DELETE")
                .requestMatchers(HttpMethod.GET, "/tickets", "/tickets/*").authenticated()
                .requestMatchers("/tickets/**").denyAll()

                .requestMatchers(HttpMethod.GET, "/users").authenticated()
                .requestMatchers("/users/**").denyAll()

                .requestMatchers("/", "/dashboard").authenticated()
                .anyRequest().authenticated()
            )

            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/dashboard", true)
                .failureUrl("/login?error=true")
                .permitAll()
            )

            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout=true")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .permitAll()
            )

            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                .maximumSessions(1)
                .sessionRegistry(sessionRegistry())
                .expiredUrl("/login?expired=true")
            )

            .exceptionHandling(ex -> ex
                .accessDeniedHandler(accessDeniedHandler)
            )

            .addFilterBefore(new LoginRateLimitFilter(loginAttemptService, auditService),
                    UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
