package com.prova.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    private UUID id;

    @Column(name = "apple_sub")
    private String appleSub;

    private String email;

    @Column(name = "is_guest", nullable = false)
    private boolean guest;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    public static User guest(Instant now) {
        User u = new User();
        u.id = UUID.randomUUID();
        u.guest = true;
        u.createdAt = now;
        return u;
    }

    public void linkApple(String sub, String email) {
        this.appleSub = sub;
        if (email != null) {
            this.email = email;
        }
        this.guest = false;
    }

    public void linkEmail(String email) {
        this.email = email;
        this.guest = false;
    }

    /** Erases identifying data; the row stays so that foreign keys and audit counts remain valid. */
    public void anonymize(Instant now) {
        this.appleSub = null;
        this.email = null;
        this.deletedAt = now;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }
}
