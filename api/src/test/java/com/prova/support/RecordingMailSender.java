package com.prova.support;

import com.prova.auth.MailSender;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Keeps the last code per address so tests can sign in. */
public class RecordingMailSender implements MailSender {

    private final Map<String, String> lastCode = new ConcurrentHashMap<>();

    @Override
    public void sendSignInCode(String email, String code) {
        lastCode.put(email, code);
    }

    public String lastCode(String email) {
        return lastCode.get(email);
    }
}
