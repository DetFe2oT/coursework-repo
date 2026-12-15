package ru.malov.tournament.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.malov.tournament.dto.TournamentRequest;
import ru.malov.tournament.dto.TournamentResponse;
import ru.malov.tournament.entity.TournamentEntity;
import ru.malov.tournament.entity.TournamentStatus;
import ru.malov.tournament.repository.TournamentRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

@Service
public class TournamentService {

    private final TournamentRepository tournaments;

    public TournamentService(TournamentRepository tournaments) {
        this.tournaments = tournaments;
    }

    public TournamentResponse create(TournamentRequest request, String token) {
        var tournament = new TournamentEntity(request.name(), request.discipline(), request.tournamentDate(),
                hashToken(token));
        return TournamentResponse.from(tournaments.save(tournament));
    }

    public List<TournamentResponse> list(TournamentStatus status) {
        var results = status == null
                ? tournaments.findAllByOrderByTournamentDateDesc()
                : tournaments.findByStatusOrderByTournamentDateDesc(status);
        return results.stream().map(TournamentResponse::from).toList();
    }

    public TournamentResponse get(long id) {
        return TournamentResponse.from(findTournament(id));
    }

    @Transactional
    public TournamentResponse update(long id, String token, TournamentRequest request) {
        var tournament = lockDraft(id, token);
        tournament.setName(request.name());
        tournament.setDiscipline(request.discipline());
        tournament.setTournamentDate(request.tournamentDate());
        return TournamentResponse.from(tournaments.save(tournament));
    }

    @Transactional
    public void delete(long id, String token) {
        tournaments.delete(lockForOrganizer(id, token));
    }

    TournamentEntity lockDraft(long id, String token) {
        var tournament = lockForOrganizer(id, token);
        if (tournament.getStatus() != TournamentStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "После жеребьёвки турнир менять нельзя");
        }
        return tournament;
    }

    private TournamentEntity lockForOrganizer(long id, String token) {
        var tournament = tournaments.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Турнир не найден"));
        if (token == null || !hashToken(token).equals(tournament.getOrganizerTokenHash())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нужен токен организатора");
        }
        return tournament;
    }

    private TournamentEntity findTournament(long id) {
        return tournaments.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Турнир не найден"));
    }

    private static String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
