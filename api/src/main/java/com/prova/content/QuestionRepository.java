package com.prova.content;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface QuestionRepository extends JpaRepository<Question, String> {

    @Query("""
            select q from Question q
            where q.ownerUserId is null and (?1 is null or q.role = ?1) and (?2 is null or q.difficulty = ?2)
            order by q.role, q.difficulty, q.id
            """)
    List<Question> search(String role, Short difficulty);
}
