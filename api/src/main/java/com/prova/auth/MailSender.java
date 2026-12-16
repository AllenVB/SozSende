package com.prova.auth;

/** Delivers sign-in codes. Only a log-based sender exists yet; see DECISIONS.md. */
public interface MailSender {

    void sendSignInCode(String email, String code);
}
