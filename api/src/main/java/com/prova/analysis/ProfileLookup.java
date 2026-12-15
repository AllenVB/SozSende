package com.prova.analysis;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Target role and experience level used as evaluation context. */
@Component
@RequiredArgsConstructor
public class ProfileLookup {

    private final JdbcClient jdbc;

    public record RoleLevel(String role, String level) {
    }

    public RoleLevel find(UUID userId) {
        return jdbc.sql("select target_role, experience_level from profiles where user_id = :id")
                .param("id", userId)
                .query((rs, i) -> new RoleLevel(rs.getString(1), rs.getString(2)))
                .optional().orElse(new RoleLevel(null, null));
    }
}
