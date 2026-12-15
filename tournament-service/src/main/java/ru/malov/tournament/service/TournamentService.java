package ru.malov.tournament.service;

import org.springframework.dao.OptimisticLockingFailureException;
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
        var tournament = findTournament(id);
        if (token == null || !hashToken(token).equals(tournament.getOrganizerTokenHash())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нужен токен организатора");
        }
        if (tournament.getStatus() != TournamentStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "После жеребьёвки турнир менять нельзя");
        }

        tournament.setName(request.name());
        tournament.setDiscipline(request.discipline());
        tournament.setTournamentDate(request.tournamentDate());
        try {
            return TournamentResponse.from(tournaments.save(tournament));
        } catch (OptimisticLockingFailureException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Турнир уже изменён", exception);
        }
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
