package com.prova.auth;

import com.prova.user.User;
import com.prova.user.UserRepository;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guest, Apple and e-mail sign-in. A guest who signs in keeps everything done so far: the guest is
 * upgraded in place, or, if the identity already has an account, its data is moved there (SPEC 8).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository users;
    private final TokenService tokens;
    private final AppleTokenVerifier apple;
    private final EmailCodeService emailCodes;
    private final JdbcClient jdbc;
    private final Clock clock;

    /** Creates a guest account: one rehearsal is allowed before a real account is required (SPEC 8). */
    @Transactional
    public TokenPair createGuest() {
        User user = users.save(User.guest(clock.instant()));
        return tokens.issue(user);
    }

    @Transactional
    public TokenPair signInWithApple(String identityToken, Optional<UUID> caller) {
        AppleTokenVerifier.AppleIdentity identity = apple.verify(identityToken);
        String email = identity.email() == null ? null : EmailCodeService.normalize(identity.email());
        Optional<User> existing = users.findByAppleSubAndDeletedAtIsNull(identity.subject())
                .or(() -> email == null ? Optional.empty() : users.findActiveByEmail(email));
        User user = resolve(existing, caller, u -> u.linkApple(identity.subject(), email));
        if (user.getAppleSub() == null) {
            user.linkApple(identity.subject(), user.getEmail() == null ? email : null);
        }
        return tokens.issue(user);
    }

    @Transactional
    public TokenPair signInWithEmail(String rawEmail, String code, Optional<UUID> caller) {
        String email = emailCodes.verify(rawEmail, code);
        User user = resolve(users.findActiveByEmail(email), caller, u -> u.linkEmail(email));
        return tokens.issue(user);
    }

    private User resolve(Optional<User> existing, Optional<UUID> caller, java.util.function.Consumer<User> link) {
        Optional<User> guest = caller.flatMap(users::findById).filter(User::isGuest);
        if (existing.isPresent()) {
            User target = existing.get();
            guest.filter(g -> !g.getId().equals(target.getId())).ifPresent(g -> mergeGuest(g, target));
            return target;
        }
        if (guest.isPresent()) {
            link.accept(guest.get());
            return guest.get();
        }
        User created = User.guest(clock.instant());
        link.accept(created);
        return users.save(created);
    }

    /** Moves a guest's attempts, own questions, usage, consents, profile and lesson progress to an existing account. */
    private void mergeGuest(User guest, User target) {
        var ids = new java.util.HashMap<String, Object>();
        ids.put("guest", guest.getId());
        ids.put("target", target.getId());
        jdbc.sql("update attempts set user_id = :target where user_id = :guest").params(ids).update();
        // The moved attempts refer to these, so they must not be deleted with the guest.
        jdbc.sql("update questions set owner_user_id = :target where owner_user_id = :guest").params(ids).update();
        jdbc.sql("""
                insert into deleted_usage (user_id, day, analyses, free_follow_ups)
                select :target, day, analyses, free_follow_ups from deleted_usage where user_id = :guest
                on conflict (user_id, day) do update set analyses = deleted_usage.analyses + excluded.analyses,
                  free_follow_ups = deleted_usage.free_follow_ups + excluded.free_follow_ups
                """).params(ids).update();
        jdbc.sql("update consents set user_id = :target where user_id = :guest").params(ids).update();
        jdbc.sql("""
                update profiles set user_id = :target where user_id = :guest
                  and not exists (select 1 from profiles where user_id = :target)
                """).params(ids).update();
        jdbc.sql("""
                insert into lesson_progress (user_id, lesson_id, best_score, completed_at, review_at)
                select :target, lesson_id, best_score, completed_at, review_at from lesson_progress
                where user_id = :guest on conflict do nothing
                """).params(ids).update();
        users.delete(guest);
        users.flush();
        log.info("Guest {} merged into account {}", guest.getId(), target.getId());
    }
}
