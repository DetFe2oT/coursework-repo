package ru.malov.tournament.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import ru.malov.tournament.dto.MatchResponse;
import ru.malov.tournament.dto.ScoreRequest;
import ru.malov.tournament.dto.TeamRequest;
import ru.malov.tournament.dto.TeamResponse;
import ru.malov.tournament.dto.TournamentRequest;
import ru.malov.tournament.dto.TournamentResponse;
import ru.malov.tournament.entity.MatchStatus;
import ru.malov.tournament.entity.TournamentStatus;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TournamentLifecycleIT {

    private static final String HEADER = "X-Organizer-Token";
    private final RestClient api = RestClient.create(System.getProperty("tourneyhub.url", "http://127.0.0.1:18080"));
    private String path;
    private String token;

    @AfterEach
    void removeTestTournament() {
        if (path != null && token != null) {
            api.delete().uri(path).header(HEADER, token).retrieve().toBodilessEntity();
        }
    }

    @Test
    void eightTeamsPlaySevenMatchesAndProduceOneChampion() throws Exception {
        var matches = startTournament(8);
        assertThat(matches).hasSize(7);
        var teams = teams();
        assertThat(teams).hasSize(8);
        assertThat(Arrays.stream(matches).filter(match -> match.roundNumber() == 1)
                .flatMap(match -> Stream.of(match.firstTeamId(), match.secondTeamId())))
                .containsExactlyInAnyOrderElementsOf(Arrays.stream(teams).map(TeamResponse::id).toList());
        checkViewerAccess(matches[0]);
        assertThatThrownBy(this::draw).isInstanceOf(HttpClientErrorException.Conflict.class);
        assertThat(bracket()).containsExactly(matches);
        assertThat(submit(matches[6], 1, 0)).isEqualTo(409);
        assertThat(submit(matches[0], 1, 1)).isEqualTo(400);

        String project = System.getProperty("tourneyhub.restartProject");
        for (int i = 0; i < matches.length; i++) {
            if (project != null && i == teams.length / 2) {
                restartAfterQuarterfinals(project);
                assertThat(teams()).containsExactly(teams);
                assertThat(bracket()).containsExactly(matches);
            }
            var match = matches[i];
            assertThat(match.status()).isEqualTo(MatchStatus.READY);
            assertThat(submit(match, 0, 2)).isEqualTo(200);
            matches = bracket();
            assertThat(matches[i].status()).isEqualTo(MatchStatus.FINISHED);
            assertThat(matches[i].winnerId()).isEqualTo(match.secondTeamId());
            if (match.nextMatchId() != null) {
                var next = nextMatch(matches, match);
                Long advanced = match.position() % 2 == 0 ? next.firstTeamId() : next.secondTeamId();
                assertThat(advanced).isEqualTo(match.secondTeamId());
            }
        }

        var tournament = api.get().uri(path).retrieve().body(TournamentResponse.class);
        assertThat(tournament.status()).isEqualTo(TournamentStatus.FINISHED);
        assertThat(matches[6].nextMatchId()).isNull();
        assertThat(matches[6].winnerId()).isNotNull();
        assertThat(submit(matches[6], 2, 0)).isEqualTo(409);
        assertThat(bracket()).containsExactly(matches);
    }

    @Test
    void concurrentScoresOnlyAdvanceOneWinnerPerMatch() throws Exception {
        var matches = startTournament(8);
        assertThat(submitTogether(matches[0], matches[0])).containsExactlyInAnyOrder(200, 409);
        var saved = bracket();
        var winner = saved[0].winnerId();
        var expected = saved[0].firstTeamScore() == 1 ? matches[0].firstTeamId() : matches[0].secondTeamId();
        assertThat(winner).isEqualTo(expected);
        var semifinal = nextMatch(saved, matches[0]);
        assertThat(semifinal.firstTeamId()).isEqualTo(winner);
        assertThat(semifinal.secondTeamId()).isNull();
        assertThat(semifinal.status()).isEqualTo(MatchStatus.WAITING);

        assertThat(submitTogether(matches[2], matches[3])).containsExactly(200, 200);
        var other = nextMatch(bracket(), matches[2]);
        assertThat(other.firstTeamId()).isEqualTo(matches[2].firstTeamId());
        assertThat(other.secondTeamId()).isEqualTo(matches[3].secondTeamId());
        assertThat(other.status()).isEqualTo(MatchStatus.READY);
    }

    private void checkViewerAccess(MatchResponse match) {
        var response = api.get().uri(path).retrieve().toEntity(String.class);
        assertThat(response.getHeaders().containsHeader(HEADER)).isFalse();
        assertThat(response.getHeaders().containsHeader("X-Organizer-Link")).isFalse();
        assertThat(response.getBody()).doesNotContain(token);
        assertThatThrownBy(() -> api.get().uri(path + "/organizer").retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);
        assertThatThrownBy(() -> api.post().uri(path + "/matches/{matchId}/result", match.id())
                .body(new ScoreRequest(1, 0)).retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);
        assertThatThrownBy(() -> api.delete().uri(path).header(HEADER, "wrong").retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);
    }

    private void restartAfterQuarterfinals(String project) throws Exception {
        var process = new ProcessBuilder("docker", "compose", "-f", "../docker-compose.yml",
                "--env-file", "../.env.example", "-p", project,
                "up", "--no-build", "--force-recreate", "--wait", "--wait-timeout", "90",
                "postgres", "redis", "bracket-service", "tournament-service")
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .start();
        assertThat(process.waitFor()).as("Перезапуск контейнеров турнира").isZero();
    }

    private MatchResponse[] startTournament(int count) {
        var created = api.post().uri("/api/tournaments")
                .body(new TournamentRequest("Тестовый кубок", "CS2", LocalDate.of(2027, 5, 1)))
                .retrieve().toBodilessEntity();
        path = created.getHeaders().getFirst("Location");
        token = created.getHeaders().getFirst(HEADER);
        for (int i = 1; i <= count; i++) {
            api.post().uri(path + "/teams").header(HEADER, token)
                    .body(new TeamRequest("Команда " + i)).retrieve().toBodilessEntity();
        }
        return draw();
    }

    private MatchResponse[] draw() {
        return api.post().uri(path + "/bracket").header(HEADER, token).retrieve().body(MatchResponse[].class);
    }

    private MatchResponse[] bracket() {
        return api.get().uri(path + "/bracket").retrieve().body(MatchResponse[].class);
    }

    private TeamResponse[] teams() {
        return api.get().uri(path + "/teams").retrieve().body(TeamResponse[].class);
    }

    private MatchResponse nextMatch(MatchResponse[] matches, MatchResponse current) {
        return Arrays.stream(matches).filter(match -> match.id() == current.nextMatchId()).findFirst().orElseThrow();
    }

    private int submit(MatchResponse match, int first, int second) {
        return api.post().uri(path + "/matches/{matchId}/result", match.id()).header(HEADER, token)
                .body(new ScoreRequest(first, second))
                .exchange((request, response) -> response.getStatusCode().value());
    }

    private List<Integer> submitTogether(MatchResponse first, MatchResponse second) throws Exception {
        var start = new CyclicBarrier(2);
        try (var workers = Executors.newVirtualThreadPerTaskExecutor()) {
            var left = workers.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return submit(first, 1, 0);
            });
            var right = workers.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return submit(second, 0, 1);
            });
            return List.of(left.get(10, TimeUnit.SECONDS), right.get(10, TimeUnit.SECONDS));
        }
    }
}
