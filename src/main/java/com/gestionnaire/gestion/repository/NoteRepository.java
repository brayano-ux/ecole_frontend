package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.Note;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NoteRepository extends JpaRepository<Note, Long> {
    List<Note> findByEleveId(Long eleveId);
    List<Note> findByEleveIdAndSequenceInAndAnneeScolaire(Long eleveId, List<String> sequences, String anneeScolaire);
}