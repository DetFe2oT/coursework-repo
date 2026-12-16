package ru.malov.tournament.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

@Component
public class BracketClient {

    public record DrawnMatch(int roundNumber, int position, Long firstTeamId, Long secondTeamId,
                             Integer nextMatchIndex) {
    }

    public record MatchResultRequest(long firstTeamId, long secondTeamId, int firstTeamScore, int secondTeamScore,
                                     int position, boolean finalMatch) {
    }

    public record MatchResult(long winnerId, Integer nextPosition, Integer nextSlot) {
    }

    private final RestClient client;

    public BracketClient(@Value("${bracket.service.url:http://localhost:8081}") String url) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));
        client = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    public List<DrawnMatch> draw(List<Long> teamIds) {
        var matches = post("/api/brackets", teamIds, DrawnMatch[].class);
        if (!validDraw(matches, teamIds)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Сервис вернул некорректную сетку");
        }
        return List.of(matches);
    }

    public MatchResult result(MatchResultRequest request) {
        var result = post("/api/brackets/result", request, MatchResult.class);
        if (result == null || !validResult(request, result)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Сервис вернул некорректный результат матча");
        }
        return result;
    }

    private boolean validResult(MatchResultRequest request, MatchResult result) {
        long expectedWinner = request.firstTeamScore() > request.secondTeamScore()
                ? request.firstTeamId() : request.secondTeamId();
        if (result.winnerId() != expectedWinner) {
            return false;
        }
        if (request.finalMatch()) {
            return result.nextPosition() == null && result.nextSlot() == null;
        }
        return Objects.equals(result.nextPosition(), request.position() / 2)
                && Objects.equals(result.nextSlot(), request.position() % 2);
    }

    private <T> T post(String path, Object request, Class<T> responseType) {
        try {
            return client.post().uri(path).body(request).retrieve().body(responseType);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Сервис сетки недоступен", exception);
        }
    }

    private boolean validDraw(DrawnMatch[] matches, List<Long> teamIds) {
        if (matches == null || matches.length != teamIds.size() - 1) {
            return false;
        }
        var remaining = new HashSet<>(teamIds);
        for (int i = 0; i < matches.length; i++) {
            var match = matches[i];
            if (match == null || match.roundNumber() < 1 || match.position() < 0) {
                return false;
            }
            if (match.roundNumber() == 1) {
                if (!remaining.remove(match.firstTeamId()) || !remaining.remove(match.secondTeamId())) {
                    return false;
                }
            } else if (match.firstTeamId() != null || match.secondTeamId() != null) {
                return false;
            }
            Integer next = match.nextMatchIndex();
            if (next == null) {
                if (i != matches.length - 1) {
                    return false;
                }
            } else if (next <= i || next >= matches.length || matches[next] == null
                    || matches[next].roundNumber() != match.roundNumber() + 1
                    || matches[next].position() != match.position() / 2) {
                return false;
            }
        }
        return remaining.isEmpty();
    }
}
