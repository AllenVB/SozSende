package com.prova.user;

import com.prova.content.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "profiles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Profile {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_role")
    private Role targetRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "experience_level")
    private ExperienceLevel experienceLevel;

    @Column(name = "interview_date")
    private LocalDate interviewDate;

    @Column(name = "daily_reminder")
    private LocalTime dailyReminder;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static Profile empty(UUID userId, Instant now) {
        Profile p = new Profile();
        p.userId = userId;
        p.updatedAt = now;
        return p;
    }

    /** Replaces all fields: the client always sends the whole profile, null clears a field. */
    public void update(Role role, ExperienceLevel level, LocalDate interviewDate, LocalTime reminder, Instant now) {
        this.targetRole = role;
        this.experienceLevel = level;
        this.interviewDate = interviewDate;
        this.dailyReminder = reminder;
        this.updatedAt = now;
    }
}
