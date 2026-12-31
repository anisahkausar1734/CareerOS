package com.careeros.careeros_backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.HttpMethod;

@Configuration
public class SecurityConfig {
    @Value("${careeros.mail-validation.enabled:false}") private boolean mailValidation;
    @Value("${careeros.session-validation.enabled:false}") private boolean sessionValidation;
    @Value("${careeros.privacy.single-instance-erase:false}") private boolean privacyValidation;
    @Value("${careeros.release.mode:local}") private String releaseMode;
    @Value("${careeros.ops.admission-enabled:false}") private boolean admissionEnabled;
    @Value("${careeros.ops.max-inflight:8}") private int maxInflight;
    @Value("${careeros.ops.new-csrf-sessions-per-minute:30}") private int csrfSessions;
    @Value("${careeros.ops.aggregate-logging:false}") private boolean aggregateLogging;
    @Value("${server.address:127.0.0.1}") private String bindAddress;
    @Value("${careeros.allowed-origins:http://localhost:5173}") private String allowedOrigins;
    private static boolean isLoopback(String host) { return "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host) || "::1".equals(host) || "[::1]".equals(host); }
    @Bean public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }
    @Bean public SecurityContextRepository securityContextRepository() { return new HttpSessionSecurityContextRepository(); }
    @Bean public CsrfTokenRepository csrfTokenRepository() { return new HttpSessionCsrfTokenRepository(); }
    @Bean public HostedPilotPolicy hostedPilotPolicy(Environment env) { return HostedPilotPolicy.from(env); }
    @Bean public CorsConfigurationSource corsConfigurationSource(HostedPilotPolicy hosted) {
        // Hosted mode is separately gated, same-origin only and restricted to synthetic accounts.
        if (hosted.enabled()) {
            UrlBasedCorsConfigurationSource sameOrigin = new UrlBasedCorsConfigurationSource();
            sameOrigin.registerCorsConfiguration("/api/**", new CorsConfiguration());
            return sameOrigin;
        }
        if (!isLoopback(bindAddress)) throw new IllegalStateException("CareerOS is local-only until production privacy and release review are completed");
        List<String> origins = Arrays.stream(allowedOrigins.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        if (origins.isEmpty() || origins.stream().anyMatch(s -> { URI uri = URI.create(s); return !"http".equals(uri.getScheme()) || !isLoopback(uri.getHost()); }))
            throw new IllegalStateException("Only loopback browser origins are enabled for local testing");
        CorsConfiguration c = new CorsConfiguration(); c.setAllowedOrigins(origins); c.setAllowCredentials(true);
        c.setAllowedMethods(List.of("GET","POST","PUT","PATCH","DELETE","OPTIONS"));
        c.setAllowedHeaders(List.of("Content-Type","X-CSRF-TOKEN","Accept"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource(); source.registerCorsConfiguration("/api/**", c); return source;
    }
    @Bean public FullInviteStartupReadiness fullInviteStartupReadiness(){return new FullInviteStartupReadiness();}
    @Bean public SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository repository, CsrfTokenRepository csrf, HostedPilotPolicy hosted,FullInviteStartupReadiness fullReady) throws Exception {
        if (hosted.enabled()) {
            http.cors(c -> c.disable());
            http.addFilterBefore(new HostedPilotRequestFilter(hosted,fullReady), SecurityContextHolderFilter.class);
            http.headers(h -> h
                .addHeaderWriter(new StaticHeadersWriter("Strict-Transport-Security","max-age=86400"))
                .addHeaderWriter(new StaticHeadersWriter("Referrer-Policy","no-referrer"))
                .contentSecurityPolicy(c -> c.policyDirectives("default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'")));
        } else http.cors(Customizer.withDefaults());
        http.addFilterBefore(new ResumePreviewAdmission.Early(hosted.enabled()||mailValidation||sessionValidation||privacyValidation||!"local".equalsIgnoreCase(releaseMode.strip()),hosted.enabled()||mailValidation||sessionValidation||(!"local".equalsIgnoreCase(releaseMode.strip())&&!(privacyValidation&&"privacy-validation".equalsIgnoreCase(releaseMode.strip()))),hosted.beta().full()),CsrfFilter.class);
        http.addFilterAfter(new ResumePreviewAdmission.Limit(),AuthorizationFilter.class);
        if(admissionEnabled)http.addFilterAfter(new OperationalAdmissionFilter(maxInflight,csrfSessions,aggregateLogging),SecurityContextHolderFilter.class);
        http
            .csrf(c -> c.csrfTokenRepository(csrf).csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
            .securityContext(c -> c.securityContextRepository(repository).requireExplicitSave(true))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, hosted.beta().enabled()?new String[]{"/api/beta/status","/beta","/favicon-dark.svg"}:new String[]{"/api/auth/test"}).permitAll()
                .requestMatchers(HttpMethod.POST, hosted.beta().enabled()?new String[]{"/api/beta/signup"}:new String[]{"/api/auth/login"}).permitAll()
                .requestMatchers(HttpMethod.GET, hosted.validation().enabled()?new String[]{"/api/hosted-validation/capabilities","/hosted-validation"}:new String[]{"/api/auth/test"}).permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/test", "/api/auth/csrf").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/signup", "/api/auth/login", "/api/auth/verification/request", "/api/auth/verification/confirm", "/api/auth/password/reset/request", "/api/auth/password/reset/confirm").permitAll()
                .requestMatchers("/api/admin/**").denyAll() // no public or self-assigned administrator role
                .requestMatchers("/api/**").hasRole("STUDENT")
                .requestMatchers(HttpMethod.GET, SpaRoutes.PUBLIC_PATHS).permitAll()
                .requestMatchers(HttpMethod.GET, "/index.html", "/assets/**", "/favicon.ico","/favicon.svg","/icons.svg").permitAll()
                .requestMatchers(HttpMethod.HEAD, "/healthz", "/readyz").permitAll()
                .anyRequest().denyAll())
            .logout(l -> l.logoutUrl("/api/auth/logout").invalidateHttpSession(true).clearAuthentication(true).deleteCookies("JSESSIONID").logoutSuccessHandler((req,res,a) -> res.setStatus(HttpStatus.NO_CONTENT.value())))
            .requestCache(c -> c.disable());
        return http.build();
    }
}
