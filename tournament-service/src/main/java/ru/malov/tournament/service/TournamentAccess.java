package ru.malov.tournament.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import ru.malov.tournament.entity.TournamentEntity;
import ru.malov.tournament.entity.TournamentStatus;
import ru.malov.tournament.repository.TournamentRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Component
class TournamentAccess {

    private final TournamentRepository tournaments;

    TournamentAccess(TournamentRepository tournaments) {
        this.tournaments = tournaments;
    }

    TournamentEntity find(long id) {
        return tournaments.findById(id).orElseThrow(TournamentAccess::notFound);
    }

    TournamentEntity forOrganizer(long id, String token) {
        return checkToken(find(id), token);
    }

    TournamentEntity lockForOrganizer(long id, String token) {
        var tournament = tournaments.findByIdForUpdate(id).orElseThrow(TournamentAccess::notFound);
        return checkToken(tournament, token);
    }

    TournamentEntity lockDraft(long id, String token) {
        var tournament = lockForOrganizer(id, token);
        if (tournament.getStatus() != TournamentStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "После жеребьёвки турнир менять нельзя");
        }
        return tournament;
    }

    private static TournamentEntity checkToken(TournamentEntity tournament, String token) {
        if (token == null || token.isBlank() || !MessageDigest.isEqual(
                hashToken(token).getBytes(StandardCharsets.US_ASCII),
                tournament.getOrganizerTokenHash().getBytes(StandardCharsets.US_ASCII))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нужен токен организатора");
        }
        return tournament;
    }

    static String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Турнир не найден");
    }
}
