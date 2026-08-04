package com.gestionnaire.gestion;

import org.springframework.boot.SpringApplication;

public class TestGestionApplication {

	public static void main(String[] args) {
		SpringApplication.from(GestionApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
