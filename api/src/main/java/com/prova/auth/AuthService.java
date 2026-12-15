package com.prova.auth;

import com.prova.user.User;
import com.prova.user.UserRepository;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final TokenService tokens;
    private final Clock clock;

    /** Creates a guest account: one rehearsal is allowed before a real account is required (SPEC 8). */
    @Transactional
    public TokenPair createGuest() {
        User user = users.save(User.guest(clock.instant()));
        return tokens.issue(user);
    }
}
