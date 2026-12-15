package com.prova.content;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "reading_texts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReadingText {

    @Id
    private String id;

    private short level;

    private String title;

    private String text;

    @Column(name = "word_count")
    private int wordCount;

    @Column(name = "review_status")
    private String reviewStatus;
}
