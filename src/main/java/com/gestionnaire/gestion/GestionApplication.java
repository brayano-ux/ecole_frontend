package com.gestionnaire.gestion;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class GestionApplication {

	public static void main(String[] args) throws Exception {
		// Version multi-postes : le serveur de l'école (base partagée) et les postes qui s'y connectent
		if (Serveur.estDemande(args)) {
			Serveur.lancer(args);
			return;
		}
		if (Poste.estDemande(args)) {
			Poste.lancer(args);
			return;
		}
		// Version installable « un poste » : lanceur avec base intégrée, fenêtre et icône de notification
		if (Bureau.estDemande(args)) {
			Bureau.lancer(args);
			return;
		}
		SpringApplication.run(GestionApplication.class, args);
	}

}
