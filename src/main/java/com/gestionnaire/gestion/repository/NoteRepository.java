package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.Note;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NoteRepository extends JpaRepository<Note, Long> {
    List<Note> findByEleveId(Long eleveId);
    List<Note> findByAnneeScolaire(String anneeScolaire);
    List<Note> findByEleveIdAndSequenceInAndAnneeScolaire(Long eleveId, List<String> sequences, String anneeScolaire);
    Optional<Note> findByEleveIdAndMatiereIdAndSequenceAndAnneeScolaire(Long eleveId, Long matiereId, String sequence, String anneeScolaire);
    boolean existsByEleveId(Long eleveId);
    boolean existsByMatiereId(Long matiereId);
    List<Note> findByMatiereId(Long matiereId);
}