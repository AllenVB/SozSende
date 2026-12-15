package com.prova.content;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReadingTextRepository extends JpaRepository<ReadingText, String> {

    List<ReadingText> findAllByOrderByLevelAscIdAsc();

    List<ReadingText> findByLevelOrderByIdAsc(short level);
}
