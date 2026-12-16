package com.prova.privacy;

import com.prova.auth.AppleAccountRevoker;
import com.prova.common.ApiException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Account deletion (SPEC 8, App Store 5.1.1(v)): when an Apple ID is linked, Apple's authorization is revoked
 * first, outside any database transaction, and the data is deleted only after that succeeded.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AccountDeletionService {

    private final AccountService accounts;
    private final AppleAccountRevoker apple;

    public void delete(UUID userId, String appleAuthorizationCode) {
        String appleSubject = accounts.appleSubject(userId);
        if (appleSubject != null) {
            if (appleAuthorizationCode == null || appleAuthorizationCode.isBlank()) {
                throw ApiException.badRequest("APPLE_REAUTH_REQUIRED",
                        "Confirm with Apple once more so that the app's Apple authorization can be revoked");
            }
            apple.revoke(appleAuthorizationCode, appleSubject);
            log.info("Account {}: Apple authorization revoked", userId);
        }
        accounts.delete(userId);
    }
}
