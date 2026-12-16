package com.prova.auth;

import com.prova.common.ApiException;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Six-digit sign-in codes: hashed at rest, short-lived, limited tries and limited requests per hour. */
@Service
@RequiredArgsConstructor
public class EmailCodeService {

    static final int CODE_LENGTH = 6;

    private final JdbcClient jdbc;
    private final MailSender mail;
    private final SecurityProperties properties;
    private final Clock clock;

    public static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public void requestCode(String rawEmail) {
        String email = normalize(rawEmail);
        String emailHash = Hashing.sha256(email);
        Instant now = clock.instant();
        long recent = jdbc.sql("select count(*) from email_codes where email_hash = :h and created_at > :since")
                .param("h", emailHash).param("since", Timestamp.from(now.minus(Duration.ofHours(1))))
                .query(Long.class).single();
        if (recent >= properties.emailCodesPerHour()) {
            throw ApiException.tooManyRequests("TOO_MANY_CODES", "Too many codes requested, try again later");
        }
        String code = Hashing.randomDigits(CODE_LENGTH);
        jdbc.sql("""
                insert into email_codes (id, email_hash, code_hash, expires_at, attempts, created_at)
                values (:id, :h, :code, :expires, 0, :now)
                """)
                .param("id", UUID.randomUUID()).param("h", emailHash).param("code", codeHash(email, code))
                .param("expires", Timestamp.from(now.plus(properties.emailCodeTtl())))
                .param("now", Timestamp.from(now)).update();
        mail.sendSignInCode(email, code);
    }

    /**
     * Returns the normalised e-mail when the code is right; a wrong code uses up one try. Runs in its own
     * transaction so that a caller's rollback cannot undo the try counter (which would defeat the lock).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = ApiException.class)
    public String verify(String rawEmail, String code) {
        String email = normalize(rawEmail);
        Instant now = clock.instant();
        record Pending(UUID id, String codeHash, int attempts) {
        }
        Pending pending = jdbc.sql("""
                select id, code_hash, attempts from email_codes
                where email_hash = :h and consumed_at is null and expires_at > :now
                order by created_at desc limit 1 for update
                """)
                .param("h", Hashing.sha256(email)).param("now", Timestamp.from(now))
                .query((rs, i) -> new Pending(rs.getObject(1, UUID.class), rs.getString(2), rs.getInt(3)))
                .optional().orElseThrow(EmailCodeService::invalid);
        if (pending.attempts() >= properties.emailCodeMaxAttempts()) {
            throw invalid();
        }
        boolean ok = code != null && MessageDigest.isEqual(
                pending.codeHash().getBytes(StandardCharsets.UTF_8),
                codeHash(email, code.trim()).getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            jdbc.sql("update email_codes set attempts = attempts + 1 where id = :id").param("id", pending.id())
                    .update();
            throw invalid();
        }
        jdbc.sql("update email_codes set consumed_at = :now where id = :id")
                .param("now", Timestamp.from(now)).param("id", pending.id()).update();
        return email;
    }

    private static String codeHash(String email, String code) {
        return Hashing.sha256(email + ":" + code);
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CODE", "Code is invalid or expired");
    }
}
