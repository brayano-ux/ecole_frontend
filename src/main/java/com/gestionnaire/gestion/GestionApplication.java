package com.gestionnaire.gestion;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class GestionApplication {

	public static void main(String[] args) {
		// Version installable : lanceur avec base intégrée, fenêtre et icône de notification
		if (Bureau.estDemande(args)) {
			Bureau.lancer(args);
			return;
		}
		SpringApplication.run(GestionApplication.class, args);
	}

}
