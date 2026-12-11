package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.service.BulletinService;

import com.gestionnaire.gestion.dto.AffectationMatiereResponse;
import com.gestionnaire.gestion.dto.MatiereRequest;
import com.gestionnaire.gestion.dto.MatiereRequest.ClasseCoefficient;
import com.gestionnaire.gestion.dto.MatiereResponse;
import com.gestionnaire.gestion.entity.AffectationMatiere;
import com.gestionnaire.gestion.entity.Classe;
import com.gestionnaire.gestion.entity.Enseignant;
import com.gestionnaire.gestion.entity.Matiere;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.*;
import jakarta.validation.Valid;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/matieres")
public class MatiereController {

    private final MatiereRepository matiereRepository;
    private final NoteRepository noteRepository;
    private final AffectationMatiereRepository affectationRepository;
    private final ClasseRepository classeRepository;
    private final EnseignantRepository enseignantRepository;
    private final InscriptionRepository inscriptionRepository;

    public MatiereController(MatiereRepository matiereRepository, NoteRepository noteRepository,
                             AffectationMatiereRepository affectationRepository, ClasseRepository classeRepository,
                             EnseignantRepository enseignantRepository, InscriptionRepository inscriptionRepository) {
        this.matiereRepository = matiereRepository;
        this.noteRepository = noteRepository;
        this.affectationRepository = affectationRepository;
        this.classeRepository = classeRepository;
        this.enseignantRepository = enseignantRepository;
        this.inscriptionRepository = inscriptionRepository;
    }

    @GetMapping
    public List<MatiereResponse> getAll() {
        Map<Long, List<AffectationMatiere>> parMatiere = affectationRepository.findAll().stream()
                .collect(Collectors.groupingBy(a -> a.getMatiere().getId()));
        return matiereRepository.findAll().stream()
                .sorted(Comparator.comparing(Matiere::getNom, String.CASE_INSENSITIVE_ORDER))
                .map(m -> toResponse(m, parMatiere.getOrDefault(m.getId(), List.of())))
                .toList();
    }

    /** Crée la matière et, en même temps, son coefficient dans chaque classe choisie. */
    @PostMapping
    @Transactional
    public MatiereResponse create(@Valid @RequestBody MatiereRequest request) {
        String nom = request.nom().trim();
        verifierNomLibre(nom, null);
        if ((request.classes() == null || request.classes().isEmpty()) && classeRepository.count() > 0) {
            throw Erreurs.invalide("Choisissez au moins une classe et indiquez le coefficient de « " + nom + " » dans cette classe.");
        }
        Matiere nouvelle = new Matiere(nom, request.coefficient() != null ? request.coefficient() : 1);
        nouvelle.setGroupe(groupe(request.groupe()));
        Matiere matiere = matiereRepository.save(nouvelle);
        synchroniser(matiere, request.classes() == null ? List.of() : request.classes());
        return toResponse(matiere, affectationRepository.findByMatiereId(matiere.getId()));
    }

    @PutMapping("/{id}")
    @Transactional
    public MatiereResponse update(@PathVariable Long id, @Valid @RequestBody MatiereRequest request) {
        Matiere matiere = trouver(id);
        String nom = request.nom().trim();
        verifierNomLibre(nom, id);
        matiere.setNom(nom);
        if (request.coefficient() != null) {
            matiere.setCoefficient(request.coefficient());
        }
        matiere.setGroupe(groupe(request.groupe()));
        matiereRepository.save(matiere);
        if (request.classes() != null) {
            if (request.classes().isEmpty() && classeRepository.count() > 0) {
                throw Erreurs.invalide("Une matière doit être enseignée dans au moins une classe.");
            }
            synchroniser(matiere, request.classes());
        }
        return toResponse(matiere, affectationRepository.findByMatiereId(id));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public void delete(@PathVariable Long id) {
        Matiere matiere = trouver(id);
        if (noteRepository.existsByMatiereId(id)) {
            throw Erreurs.conflit("Impossible de supprimer « " + matiere.getNom() + " » : des notes ont été saisies dans cette matière.");
        }
        // Sans notes, ses coefficients par classe disparaissent avec elle
        affectationRepository.deleteAll(affectationRepository.findByMatiereId(id));
        matiereRepository.delete(matiere);
    }

    /** Crée ou met à jour le coefficient de la matière dans chaque classe listée ; retire les classes absentes de la liste. */
    private void synchroniser(Matiere matiere, List<ClasseCoefficient> demandes) {
        Map<Long, ClasseCoefficient> parClasse = new LinkedHashMap<>();
        for (ClasseCoefficient c : demandes) {
            if (parClasse.put(c.classeId(), c) != null) {
                throw Erreurs.invalide("Une même classe est indiquée deux fois.");
            }
        }
        Map<Long, AffectationMatiere> existantes = affectationRepository.findByMatiereId(matiere.getId()).stream()
                .collect(Collectors.toMap(a -> a.getClasse().getId(), Function.identity()));

        for (AffectationMatiere a : existantes.values()) {
            if (!parClasse.containsKey(a.getClasse().getId())) {
                if (aDesNotes(matiere, a.getClasse())) {
                    throw Erreurs.conflit("Impossible de retirer « " + matiere.getNom() + " » de " + a.getClasse().getNom()
                            + " : des notes y ont été saisies dans cette matière.");
                }
                affectationRepository.delete(a);
            }
        }
        for (ClasseCoefficient c : parClasse.values()) {
            AffectationMatiere a = existantes.get(c.classeId());
            if (a == null) {
                Classe classe = classeRepository.findById(c.classeId())
                        .orElseThrow(() -> Erreurs.invalide("Classe introuvable."));
                a = new AffectationMatiere(classe, matiere, c.coefficient());
            } else {
                a.setCoefficient(c.coefficient());
            }
            a.setEnseignant(enseignant(c.enseignantId()));
            a.setCompetence(AffectationMatiereController.competence(c.competence()));
            affectationRepository.save(a);
        }
    }

    /** Des notes de cette matière existent-elles pour des élèves inscrits dans cette classe (l'année de la note) ? */
    private boolean aDesNotes(Matiere matiere, Classe classe) {
        return noteRepository.findByMatiereId(matiere.getId()).stream().anyMatch(n ->
                inscriptionRepository.findByEleveIdAndAnneeScolaire(n.getEleve().getId(), n.getAnneeScolaire())
                        .map(i -> i.getClasse().getId().equals(classe.getId()))
                        .orElse(false));
    }

    /** Groupes proposés à l'enregistrement d'une matière (ordre et libellés du bulletin : BulletinService.GROUPES). */
    public static final java.util.Set<String> GROUPES = BulletinService.GROUPES.keySet();

    private static String groupe(String g) {
        if (g == null || g.isBlank()) {
            throw Erreurs.invalide("Choisissez le groupe de la matière : enseignement général, technique, scientifique, "
                    + "professionnel, complémentaire ou divers.");
        }
        String v = g.trim().toUpperCase();
        if (!GROUPES.contains(v)) throw Erreurs.invalide("Groupe de matière inconnu : " + g + ".");
        return v;
    }

    private Enseignant enseignant(Long id) {
        if (id == null) return null;
        return enseignantRepository.findById(id).orElseThrow(() -> Erreurs.invalide("Enseignant introuvable."));
    }

    private void verifierNomLibre(String nom, Long idActuel) {
        boolean pris = matiereRepository.findAll().stream()
                .anyMatch(m -> m.getNom().equalsIgnoreCase(nom) && !m.getId().equals(idActuel));
        if (pris) throw Erreurs.conflit("Une matière nommée « " + nom + " » existe déjà.");
    }

    private Matiere trouver(Long id) {
        return matiereRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Matière introuvable."));
    }

    private MatiereResponse toResponse(Matiere m, List<AffectationMatiere> affectations) {
        List<AffectationMatiereResponse> classes = affectations.stream()
                .sorted(Comparator.comparing(a -> a.getClasse().getNom(), String.CASE_INSENSITIVE_ORDER))
                .map(AffectationMatiereController::toResponse)
                .toList();
        return new MatiereResponse(m.getId(), m.getNom(), m.getCoefficient(), classes,
                m.getGroupe() != null ? m.getGroupe() : "COMPLEMENTAIRE");
    }
}
