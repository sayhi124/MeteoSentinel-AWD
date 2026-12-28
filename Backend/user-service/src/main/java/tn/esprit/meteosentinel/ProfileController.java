package tn.esprit.meteosentinel;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.integration.SqlOutbox;

@RestController
@RequestMapping("/api/users/me")
public class ProfileController {
    private final JdbcTemplate db;
    private final SqlOutbox events;

    public ProfileController(JdbcTemplate db, SqlOutbox events) { this.db = db; this.events = events; }

    public record Profile(@NotBlank @Size(max=16) String locale, @NotNull Units units,
                          @NotBlank @Pattern(regexp="[A-Za-z0-9_-]{1,64}") String favoriteCity) {}
    public enum Units { METRIC, IMPERIAL }

    private String subject(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return jwt.getSubject();
    }

    @PostMapping @Transactional
    public ResponseEntity<Profile> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Profile input) {
        try {
            db.update("INSERT INTO profiles (subject_id, locale, units, favorite_city) VALUES (?, ?, ?, ?)",
                    subject(jwt), input.locale(), input.units().name(), input.favoriteCity());
        } catch (DuplicateKeyException ex) { throw new ResponseStatusException(HttpStatus.CONFLICT, "Profile already exists"); }
        events.enqueue("PreferencesChanged", "", Map.of("operation", "created"));
        return ResponseEntity.created(URI.create("/api/users/me")).body(input);
    }

    @GetMapping
    public Profile get(@AuthenticationPrincipal Jwt jwt) {
        return db.query("SELECT locale, units, favorite_city FROM profiles WHERE subject_id=?",
                (r, n) -> new Profile(r.getString(1), Units.valueOf(r.getString(2)), r.getString(3)), subject(jwt))
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PutMapping({"", "/preferences"}) @Transactional
    public Profile update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Profile input) {
        if (db.update("UPDATE profiles SET locale=?, units=?, favorite_city=? WHERE subject_id=?",
                input.locale(), input.units().name(), input.favoriteCity(), subject(jwt)) == 0)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        events.enqueue("PreferencesChanged", "", Map.of("operation", "updated"));
        return input;
    }

    @DeleteMapping @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void delete(@AuthenticationPrincipal Jwt jwt) {
        if (db.update("DELETE FROM profiles WHERE subject_id=?", subject(jwt)) == 0)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        events.enqueue("ProfileDeleted", "", Map.of("operation", "deleted"));
    }
}
