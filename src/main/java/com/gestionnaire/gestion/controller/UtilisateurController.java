package com.gestionnaire.gestion.controller;


import com.gestionnaire.gestion.entity.Utilisateur;
import com.gestionnaire.gestion.repository.UtilisateurRepository;

import org.springframework.web.bind.annotation.*;

import java.util.List;



@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins="http://localhost:4200")
public class UtilisateurController {


    private final UtilisateurRepository repository;


    public UtilisateurController(UtilisateurRepository repository){
        this.repository=repository;
    }



    @PostMapping
    public Utilisateur ajouter(@RequestBody Utilisateur user){

        return repository.save(user);

    }



    @GetMapping
    public List<Utilisateur> liste(){ // <-- Remplacé List<User> par List<Utilisateur>

        return repository.findAll();

    }


}