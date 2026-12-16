package ru.malov.tournament.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.malov.tournament.dto.TournamentRequest;
import ru.malov.tournament.dto.TournamentResponse;
import ru.malov.tournament.entity.TournamentEntity;
import ru.malov.tournament.entity.TournamentStatus;
import ru.malov.tournament.repository.TournamentRepository;

import java.util.List;

@Service
public class TournamentService {

    private final TournamentRepository tournaments;
    private final TournamentAccess access;
    private final BracketCache cache;

    TournamentService(TournamentRepository tournaments, TournamentAccess access, BracketCache cache) {
        this.tournaments = tournaments;
        this.access = access;
        this.cache = cache;
    }

    public TournamentResponse create(TournamentRequest request, String token) {
        var tournament = new TournamentEntity(request.name(), request.discipline(), request.tournamentDate(),
                TournamentAccess.hashToken(token));
        return TournamentResponse.from(tournaments.save(tournament));
    }

    public List<TournamentResponse> list(TournamentStatus status) {
        var results = status == null
                ? tournaments.findAllByOrderByTournamentDateDesc()
                : tournaments.findByStatusOrderByTournamentDateDesc(status);
        return results.stream().map(TournamentResponse::from).toList();
    }

    public TournamentResponse get(long id) {
        return TournamentResponse.from(access.find(id));
    }

    public TournamentResponse getForOrganizer(long id, String token) {
        return TournamentResponse.from(access.forOrganizer(id, token));
    }

    @Transactional
    public TournamentResponse update(long id, String token, TournamentRequest request) {
        var tournament = access.lockDraft(id, token);
        tournament.setName(request.name());
        tournament.setDiscipline(request.discipline());
        tournament.setTournamentDate(request.tournamentDate());
        return TournamentResponse.from(tournaments.save(tournament));
    }

    @Transactional
    public void delete(long id, String token) {
        var tournament = access.lockForOrganizer(id, token);
        cache.invalidateAfterCommit(tournament);
        tournaments.delete(tournament);
    }
}
