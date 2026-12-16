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

@Component
public class BracketClient {

    public record DrawnMatch(int roundNumber, int position, Long firstTeamId, Long secondTeamId,
                             Integer nextMatchIndex) {
    }

    private final RestClient client;

    public BracketClient(@Value("${bracket.service.url:http://localhost:8081}") String url) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));
        client = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    public List<DrawnMatch> draw(List<Long> teamIds) {
        DrawnMatch[] matches;
        try {
            matches = client.post().uri("/api/brackets").body(teamIds).retrieve().body(DrawnMatch[].class);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Сервис сетки недоступен", exception);
        }
        if (!validDraw(matches, teamIds)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Сервис вернул некорректную сетку");
        }
        return List.of(matches);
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
