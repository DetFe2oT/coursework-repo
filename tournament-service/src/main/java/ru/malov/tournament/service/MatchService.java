package ru.malov.tournament.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import ru.malov.tournament.client.BracketClient;
import ru.malov.tournament.dto.MatchResponse;
import ru.malov.tournament.dto.ScoreRequest;
import ru.malov.tournament.entity.MatchEntity;
import ru.malov.tournament.entity.MatchStatus;
import ru.malov.tournament.entity.TournamentEntity;
import ru.malov.tournament.entity.TournamentStatus;
import ru.malov.tournament.repository.MatchRepository;
import ru.malov.tournament.repository.TournamentRepository;

import java.util.Objects;

@Service
public class MatchService {

    private final TournamentAccess access;
    private final TournamentRepository tournaments;
    private final MatchRepository matches;
    private final BracketClient client;
    private final BracketCache cache;
    private final TransactionTemplate transactions;
    private final Counter finishedMatches;
    private final Counter finishedTournaments;

    MatchService(TournamentAccess access, TournamentRepository tournaments, MatchRepository matches,
                 BracketClient client, BracketCache cache, TransactionTemplate transactions, MeterRegistry metrics) {
        this.access = access;
        this.tournaments = tournaments;
        this.matches = matches;
        this.client = client;
        this.cache = cache;
        this.transactions = transactions;
        this.finishedMatches = metrics.counter("tourneyhub.matches.finished");
        this.finishedTournaments = metrics.counter("tourneyhub.tournaments.finished");
    }

    public MatchResponse recordResult(long tournamentId, long matchId, String token, ScoreRequest score) {
        var tournament = access.forOrganizer(tournamentId, token);
        var match = readyMatch(tournament, matchId);
        if (score.firstTeamScore().equals(score.secondTeamScore())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ничья недопустима");
        }
        var result = client.result(new BracketClient.MatchResultRequest(
                match.getFirstTeamId(), match.getSecondTeamId(), score.firstTeamScore(), score.secondTeamScore(),
                match.getPosition(), match.getNextMatchId() == null));

        // За время HTTP-запроса сетку могли сбросить или записать результат этого же матча.
        var saved = transactions.execute(status -> {
            var current = access.lockForOrganizer(tournamentId, token);
            var active = readyMatch(current, matchId);
            // Счёт соседнего матча тоже меняет версию турнира, но не мешает сыграть этот матч.
            if (!current.getVersion().equals(tournament.getVersion())
                    && (!active.getFirstTeamId().equals(match.getFirstTeamId())
                    || !active.getSecondTeamId().equals(match.getSecondTeamId())
                    || !Objects.equals(active.getNextMatchId(), match.getNextMatchId()))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Матч уже изменён");
            }
            active.setFirstTeamScore(score.firstTeamScore());
            active.setSecondTeamScore(score.secondTeamScore());
            active.setWinnerId(result.winnerId());
            active.setStatus(MatchStatus.FINISHED);
            if (active.getNextMatchId() == null) {
                current.setStatus(TournamentStatus.FINISHED);
            } else {
                advanceWinner(active, result);
            }
            cache.invalidateAfterCommit(current);
            tournaments.save(current);
            return MatchResponse.from(matches.save(active));
        });
        finishedMatches.increment();
        if (saved.nextMatchId() == null) {
            finishedTournaments.increment();
        }
        return saved;
    }

    private MatchEntity readyMatch(TournamentEntity tournament, long matchId) {
        var match = matches.findByTournamentIdAndId(tournament.getId(), matchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Матч не найден"));
        if (tournament.getStatus() != TournamentStatus.IN_PROGRESS || match.getStatus() == MatchStatus.FINISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Турнир или матч уже завершён");
        }
        if (match.getStatus() != MatchStatus.READY
                || match.getFirstTeamId() == null || match.getSecondTeamId() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Нужно дождаться обоих соперников");
        }
        if (match.getFirstTeamScore() != null || match.getSecondTeamScore() != null || match.getWinnerId() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Результат матча уже записан");
        }
        return match;
    }

    private void advanceWinner(MatchEntity match, BracketClient.MatchResult result) {
        var next = matches.findByTournamentIdAndId(match.getTournamentId(), match.getNextMatchId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Следующий матч не найден"));
        boolean firstSlot = result.nextSlot() == 0;
        if (next.getRoundNumber() != match.getRoundNumber() + 1 || next.getPosition() != result.nextPosition()
                || next.getStatus() != MatchStatus.WAITING
                || (firstSlot ? next.getFirstTeamId() : next.getSecondTeamId()) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Нельзя перевести победителя в следующий матч");
        }
        if (firstSlot) {
            next.setFirstTeamId(result.winnerId());
        } else {
            next.setSecondTeamId(result.winnerId());
        }
        if (next.getFirstTeamId() != null && next.getSecondTeamId() != null) {
            next.setStatus(MatchStatus.READY);
        }
        matches.save(next);
    }
}
