package com.gestionnaire.gestion.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Sert les pages de l'application (frontend Angular compilé) depuis le dossier app.frontend.dir.
 * Les autres postes du réseau ouvrent simplement http://IP-DU-SERVEUR:8080.
 * Toute adresse inconnue (hors /api) renvoie index.html pour que la navigation Angular fonctionne.
 */
@Configuration
public class FrontendConfig implements WebMvcConfigurer {

    private final Path dossier;

    public FrontendConfig(@Value("${app.frontend.dir}") String dossier) {
        this.dossier = Paths.get(dossier).toAbsolutePath().normalize();
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // Adresse racine (http://serveur:8080/) : page d'accueil de l'application
        registry.addViewController("/").setViewName("forward:/index.html");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations(dossier.toUri().toString())
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String chemin, Resource emplacement) throws IOException {
                        if (chemin.startsWith("api/")) {
                            return null;
                        }
                        Resource demande = emplacement.createRelative(chemin);
                        if (demande.exists() && demande.isReadable()) {
                            return demande;
                        }
                        Resource index = new FileSystemResource(dossier.resolve("index.html"));
                        return index.exists() ? index : null;
                    }
                });
    }
}
