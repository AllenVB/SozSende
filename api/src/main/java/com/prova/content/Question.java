package com.prova.content;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnTransformer;

@Entity
@Table(name = "questions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Question {

    @Id
    private String id;

    private String role;

    private short difficulty;

    private String text;

    /** jsonb read as text; JSON columns are parsed explicitly instead of through Hibernate type mapping. */
    @Column(name = "expected_points", columnDefinition = "jsonb", insertable = false, updatable = false)
    @ColumnTransformer(read = "expected_points::text")
    private String expectedPointsJson;

    @Column(name = "prep_seconds")
    private int prepSeconds;

    @Column(name = "owner_user_id", insertable = false, updatable = false)
    private java.util.UUID ownerUserId;

    @Column(name = "review_status")
    private String reviewStatus;
}
