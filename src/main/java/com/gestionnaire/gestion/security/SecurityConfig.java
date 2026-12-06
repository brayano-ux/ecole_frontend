package com.gestionnaire.gestion.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Droits par rôle :
 *  - ADMIN       : tout, y compris les comptes et les sauvegardes
 *  - DIRECTEUR   : tout sauf comptes et sauvegardes ; gère les années scolaires
 *  - SECRETAIRE  : scolarité (élèves, inscriptions, classes...) et finances
 *  - ENSEIGNANT  : consultation, saisie des notes et des absences
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String ADMIN = "ADMIN";
    private static final String DIRECTEUR = "DIRECTEUR";
    private static final String SECRETAIRE = "SECRETAIRE";
    private static final String ENSEIGNANT = "ENSEIGNANT";

    private final JwtAuthFilter jwtAuthFilter;
    private final List<String> originesAutorisees;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter, @Value("${app.cors.origins}") String origines) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.originesAutorisees = Arrays.stream(origines.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        // Premier lancement : ouvert seulement tant qu'aucun compte n'existe (vérifié par le contrôleur)
                        .requestMatchers("/api/installation").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/api/auth/**").authenticated()

                        // Administration
                        .requestMatchers("/api/comptes/**", "/api/sauvegardes/**").hasRole(ADMIN)

                        // Finances : jamais visibles par les enseignants
                        .requestMatchers("/api/paiements/**", "/api/depenses/**", "/api/recettes/**", "/api/frais/**")
                            .hasAnyRole(ADMIN, DIRECTEUR, SECRETAIRE)

                        // Années scolaires : lecture pour tous, gestion par la direction
                        .requestMatchers(HttpMethod.GET, "/api/annees/**").authenticated()
                        .requestMatchers("/api/annees/**").hasAnyRole(ADMIN, DIRECTEUR)

                        // Paramètres de l'établissement (en-tête des bulletins) : lecture pour tous, gestion par la direction
                        .requestMatchers(HttpMethod.GET, "/api/etablissement/**").authenticated()
                        .requestMatchers("/api/etablissement/**").hasAnyRole(ADMIN, DIRECTEUR)

                        // Notes et absences : saisies aussi par les enseignants
                        .requestMatchers(HttpMethod.GET, "/api/notes/**", "/api/absences/**").authenticated()
                        .requestMatchers("/api/notes/**", "/api/absences/**")
                            .hasAnyRole(ADMIN, DIRECTEUR, SECRETAIRE, ENSEIGNANT)

                        // Décisions de fin d'année : direction uniquement
                        .requestMatchers(HttpMethod.PUT, "/api/bulletins/decisions/**").hasAnyRole(ADMIN, DIRECTEUR)

                        // Tout le reste : lecture pour tout compte connecté, écriture pour la scolarité
                        .requestMatchers(HttpMethod.GET, "/api/**").authenticated()
                        .requestMatchers("/api/**").hasAnyRole(ADMIN, DIRECTEUR, SECRETAIRE)

                        // Pages de l'application (HTML/JS/CSS) : publiques, l'API reste protégée ci-dessus
                        .anyRequest().permitAll()
                )
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(originesAutorisees);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "X-Requested-With"));
        config.setExposedHeaders(List.of("Content-Disposition"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
