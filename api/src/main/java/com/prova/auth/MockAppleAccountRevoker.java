package com.prova.auth;

import com.prova.common.ApiException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.http.HttpStatus;

/** Local development and tests: accepts {@code mock:<subject>} and remembers what it revoked. */
public class MockAppleAccountRevoker implements AppleAccountRevoker {

    private final List<String> revoked = new CopyOnWriteArrayList<>();

    @Override
    public void revoke(String authorizationCode, String appleSubject) {
        String[] parts = authorizationCode == null ? new String[0] : authorizationCode.split(":", 2);
        if (parts.length < 2 || !"mock".equals(parts[0]) || parts[1].isBlank()) {
            throw ApiException.badRequest("APPLE_CODE_INVALID", "Apple authorization code is invalid or expired");
        }
        if (!parts[1].equals(appleSubject)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "APPLE_ACCOUNT_MISMATCH",
                    "The Apple ID does not belong to this account");
        }
        revoked.add(appleSubject);
    }

    public List<String> revokedSubjects() {
        return List.copyOf(revoked);
    }
}
