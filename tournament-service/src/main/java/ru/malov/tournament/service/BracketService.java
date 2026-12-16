package ru.malov.tournament.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import ru.malov.tournament.client.BracketClient;
import ru.malov.tournament.dto.MatchResponse;
import ru.malov.tournament.entity.MatchEntity;
import ru.malov.tournament.entity.MatchStatus;
import ru.malov.tournament.entity.TeamEntity;
import ru.malov.tournament.entity.TournamentStatus;
import ru.malov.tournament.repository.MatchRepository;
import ru.malov.tournament.repository.TeamRepository;
import ru.malov.tournament.repository.TournamentRepository;

import java.util.List;

@Service
public class BracketService {

    private final TournamentAccess access;
    private final TournamentRepository tournaments;
    private final TeamRepository teams;
    private final MatchRepository matches;
    private final BracketClient client;
    private final BracketCache cache;
    private final TransactionTemplate transactions;

    BracketService(TournamentAccess access, TournamentRepository tournaments, TeamRepository teams,
                   MatchRepository matches, BracketClient client, BracketCache cache, TransactionTemplate transactions) {
        this.access = access;
        this.tournaments = tournaments;
        this.teams = teams;
        this.matches = matches;
        this.client = client;
        this.cache = cache;
        this.transactions = transactions;
    }

    public List<MatchResponse> get(long id) {
        var tournament = access.find(id);
        return List.of(cache.read(id, tournament.getVersion()));
    }

    public List<MatchResponse> draw(long id, String token) {
        var tournament = access.forOrganizer(id, token);
        if (tournament.getStatus() != TournamentStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Жеребьёвка уже проведена");
        }
        var participants = teamIds(id);
        if (!List.of(4, 8, 16).contains(participants.size())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Для жеребьёвки нужно 4, 8 или 16 команд");
        }

        // Пока ждём ответ второго сервиса, не держим блокировку в PostgreSQL.
        var draw = client.draw(participants);
        return transactions.execute(status -> {
            var current = access.lockDraft(id, token);
            if (!current.getVersion().equals(tournament.getVersion()) || !teamIds(id).equals(participants)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Турнир изменился во время жеребьёвки");
            }
            saveMatches(id, draw);
            cache.invalidateAfterCommit(current);
            current.setStatus(TournamentStatus.IN_PROGRESS);
            tournaments.save(current);
            return cache.load(id);
        });
    }

    @Transactional
    public void reset(long id, String token) {
        var tournament = access.lockForOrganizer(id, token);
        if (tournament.getStatus() != TournamentStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Нет активной сетки для сброса");
        }
        var bracket = matches.findByTournamentIdOrderByRoundNumberAscPositionAsc(id);
        for (var match : bracket) {
            if (match.getStatus() == MatchStatus.FINISHED || match.getWinnerId() != null
                    || match.getFirstTeamScore() != null || match.getSecondTeamScore() != null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Уже есть результаты матчей");
            }
        }
        matches.deleteByTournamentId(id);
        cache.invalidateAfterCommit(tournament);
        tournament.setStatus(TournamentStatus.DRAFT);
        tournaments.save(tournament);
    }

    private List<Long> teamIds(long id) {
        return teams.findByTournamentIdOrderByIdAsc(id).stream().map(TeamEntity::getId).toList();
    }

    private void saveMatches(long id, List<BracketClient.DrawnMatch> draw) {
        // Сначала сохраняем финал, чтобы у предыдущих матчей уже был ID следующего.
        long[] ids = new long[draw.size()];
        for (int i = draw.size() - 1; i >= 0; i--) {
            var fixture = draw.get(i);
            var match = new MatchEntity(id, fixture.roundNumber(), fixture.position());
            if (fixture.roundNumber() == 1) {
                match.setFirstTeamId(fixture.firstTeamId());
                match.setSecondTeamId(fixture.secondTeamId());
                match.setStatus(MatchStatus.READY);
            }
            if (fixture.nextMatchIndex() != null) {
                match.setNextMatchId(ids[fixture.nextMatchIndex()]);
            }
            ids[i] = matches.save(match).getId();
        }
    }
}
