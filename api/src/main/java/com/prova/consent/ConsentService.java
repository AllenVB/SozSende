package com.prova.consent;

import com.prova.common.ApiException;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ConsentService {

    private final ConsentRepository consents;
    private final ConsentProperties properties;
    private final Clock clock;

    public record ConsentView(ConsentType type, String textVersion, java.time.Instant grantedAt,
            java.time.Instant revokedAt) {
    }

    /** Records consent to the current text version; an older version is rejected (SPEC 8). */
    @Transactional
    public ConsentView grant(UUID userId, ConsentType type, String textVersion) {
        String current = properties.currentVersion(type);
        if (!current.equals(textVersion)) {
            throw ApiException.conflict("CONSENT_VERSION_OUTDATED", "Consent text version is outdated");
        }
        List<Consent> active = consents.findByUserIdAndTypeAndRevokedAtIsNull(userId, type);
        for (Consent c : active) {
            if (c.getTextVersion().equals(current)) {
                return view(c);
            }
            c.revoke(clock.instant());
        }
        return view(consents.save(Consent.grant(userId, type, current, clock.instant())));
    }

    @Transactional
    public void revoke(UUID userId, ConsentType type) {
        consents.findByUserIdAndTypeAndRevokedAtIsNull(userId, type).forEach(c -> c.revoke(clock.instant()));
    }

    @Transactional(readOnly = true)
    public boolean hasActive(UUID userId, ConsentType type) {
        String current = properties.currentVersion(type);
        return consents.findByUserIdAndTypeAndRevokedAtIsNull(userId, type).stream()
                .anyMatch(c -> c.getTextVersion().equals(current));
    }

    @Transactional(readOnly = true)
    public List<ConsentView> history(UUID userId) {
        return consents.findByUserIdOrderByGrantedAtAsc(userId).stream().map(ConsentService::view).toList();
    }

    public void requireActive(UUID userId, ConsentType type) {
        if (!hasActive(userId, type)) {
            throw ApiException.forbidden("CONSENT_REQUIRED", "Consent " + type + " is required");
        }
    }

    private static ConsentView view(Consent c) {
        return new ConsentView(c.getType(), c.getTextVersion(), c.getGrantedAt(), c.getRevokedAt());
    }
}
