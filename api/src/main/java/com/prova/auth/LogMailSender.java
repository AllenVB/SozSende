package com.prova.auth;

import lombok.extern.slf4j.Slf4j;

/**
 * Development sender: writes the code to the log so it can be typed in. The e-mail address itself is
 * never logged (SPEC 8), only a short hash to tell requests apart.
 */
@Slf4j
public class LogMailSender implements MailSender {

    @Override
    public void sendSignInCode(String email, String code) {
        log.info("Sign-in code for {}…: {}", Hashing.sha256(email).substring(0, 8), code);
    }
}
