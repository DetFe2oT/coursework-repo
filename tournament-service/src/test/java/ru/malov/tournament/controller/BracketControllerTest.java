package ru.malov.tournament.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import ru.malov.tournament.IntegrationTest;
import ru.malov.tournament.dto.TournamentRequest;
import ru.malov.tournament.entity.MatchEntity;
import ru.malov.tournament.entity.MatchStatus;
import ru.malov.tournament.entity.TeamEntity;
import ru.malov.tournament.entity.TournamentStatus;
import ru.malov.tournament.repository.MatchRepository;
import ru.malov.tournament.repository.TeamRepository;
import ru.malov.tournament.repository.TournamentRepository;
import ru.malov.tournament.service.TournamentService;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class BracketControllerTest {

    private static final String PATH = "/api/tournaments/{id}/bracket";
    private static final String HEADER = "X-Organizer-Token";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TournamentService tournaments;
    @Autowired
    private TournamentRepository repository;
    @Autowired
    private TeamRepository teams;
    @Autowired
    private MatchRepository matches;

    @Test
    void onlyOrganizerCanResetAndResetKeepsTeams() throws Exception {
        long id = createTournament(TournamentStatus.IN_PROGRESS);
        var team = teams.save(new TeamEntity(id, "Волки"));
        var finalMatch = matches.save(new MatchEntity(id, 2, 0));
        var semifinal = new MatchEntity(id, 1, 0);
        semifinal.setFirstTeamId(team.getId());
        semifinal.setNextMatchId(finalMatch.getId());
        matches.save(semifinal);
        var other = matches.save(new MatchEntity(createTournament(TournamentStatus.IN_PROGRESS), 1, 0));

        mvc.perform(post(PATH, id).header(HEADER, "key")).andExpect(status().isConflict());
        mvc.perform(delete(PATH, id).header(HEADER, "wrong")).andExpect(status().isForbidden());
        mvc.perform(get(PATH, id)).andExpect(jsonPath("$[0].nextMatchId").value(finalMatch.getId()));
        mvc.perform(delete(PATH, id).header(HEADER, "key")).andExpect(status().isNoContent());
        mvc.perform(get(PATH, id)).andExpect(jsonPath("$").isEmpty());

        assertThat(tournaments.get(id).status()).isEqualTo(TournamentStatus.DRAFT);
        assertThat(teams.existsById(team.getId())).isTrue();
        assertThat(matches.existsById(other.getId())).isTrue();
    }

    @Test
    void refusesToResetWhenAMatchHasBeenPlayed() throws Exception {
        long id = createTournament(TournamentStatus.IN_PROGRESS);
        var played = new MatchEntity(id, 1, 0);
        played.setFirstTeamScore(0);
        played.setSecondTeamScore(1);
        played.setStatus(MatchStatus.FINISHED);
        matches.save(played);
        mvc.perform(delete(PATH, id).header(HEADER, "key")).andExpect(status().isConflict());
        assertThat(tournaments.get(id).status()).isEqualTo(TournamentStatus.IN_PROGRESS);
        assertThat(matches.findById(played.getId()).orElseThrow().getFirstTeamScore()).isZero();
    }

    @Test
    void rejectsDrawBeforeCallingBracketServiceForInvalidRequests() throws Exception {
        long id = createTournament(TournamentStatus.DRAFT);
        mvc.perform(post(PATH, id)).andExpect(status().isForbidden());
        mvc.perform(post(PATH, id).header(HEADER, "key")).andExpect(status().isConflict());
        assertThat(tournaments.get(id).status()).isEqualTo(TournamentStatus.DRAFT);
        assertThat(matches.count()).isZero();
    }

    @Test
    void unavailableBracketServiceLeavesDraftAndScoresUntouched() throws Exception {
        long draft = createTournament(TournamentStatus.DRAFT);
        for (int i = 1; i <= 4; i++) {
            teams.save(new TeamEntity(draft, "Команда " + i));
        }
        mvc.perform(post(PATH, draft).header(HEADER, "key")).andExpect(status().isServiceUnavailable());
        assertThat(tournaments.get(draft).status()).isEqualTo(TournamentStatus.DRAFT);
        assertThat(matches.count()).isZero();

        long active = createTournament(TournamentStatus.IN_PROGRESS);
        var match = new MatchEntity(active, 1, 0);
        match.setFirstTeamId(teams.save(new TeamEntity(active, "Волки")).getId());
        match.setSecondTeamId(teams.save(new TeamEntity(active, "Соколы")).getId());
        match.setStatus(MatchStatus.READY);
        matches.save(match);
        mvc.perform(post("/api/tournaments/{id}/matches/{matchId}/result", active, match.getId())
                        .header(HEADER, "key").contentType(APPLICATION_JSON)
                        .content("{\"firstTeamScore\":0,\"secondTeamScore\":1}"))
                .andExpect(status().isServiceUnavailable());
        var saved = matches.findById(match.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(MatchStatus.READY);
        assertThat(saved.getFirstTeamScore()).isNull();
        assertThat(saved.getSecondTeamScore()).isNull();
        assertThat(saved.getWinnerId()).isNull();
        assertThat(tournaments.get(active).status()).isEqualTo(TournamentStatus.IN_PROGRESS);
    }

    private long createTournament(TournamentStatus status) {
        var request = new TournamentRequest("Кубок", "CS2", LocalDate.of(2027, 5, 1));
        long id = tournaments.create(request, "key").id();
        if (status != TournamentStatus.DRAFT) {
            var tournament = repository.findById(id).orElseThrow();
            tournament.setStatus(status);
            repository.save(tournament);
        }
        return id;
    }
}
