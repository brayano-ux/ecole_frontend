package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.Note;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NoteRepository extends JpaRepository<Note, Long> {
    List<Note> findByEleveIdAndTrimestreAndAnneeScolaire(Long eleveId, String trimestre, String anneeScolaire);
}