package ru.malov.tournament.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import ru.malov.tournament.IntegrationTest;
import ru.malov.tournament.dto.TournamentRequest;
import ru.malov.tournament.entity.TeamEntity;
import ru.malov.tournament.entity.TournamentStatus;
import ru.malov.tournament.repository.TeamRepository;
import ru.malov.tournament.repository.TournamentRepository;
import ru.malov.tournament.service.TournamentService;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class TeamControllerTest {

    private static final String HEADER = "X-Organizer-Token";
    private static final String PATH = "/api/tournaments/{id}/teams";
    private static final String TEAM = "{\"name\":\"  Волки  \"}";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TournamentService tournaments;
    @Autowired
    private TeamRepository teams;
    @Autowired
    private TournamentRepository repository;

    @Test
    void organizerManagesTeamsAndEveryoneCanReadTheList() throws Exception {
        long id = createTournament();
        var result = mvc.perform(post(PATH, id).header(HEADER, "key").contentType(APPLICATION_JSON).content(TEAM))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Волки"))
                .andReturn();
        String path = result.getResponse().getHeader("Location");
        mvc.perform(put(path).header(HEADER, "key").contentType(APPLICATION_JSON).content("{\"name\":\"Рыси\"}"))
                .andExpect(status().isOk());
        mvc.perform(get(PATH, id)).andExpect(jsonPath("$[0].name").value("Рыси"));
        mvc.perform(delete(path).header(HEADER, "key")).andExpect(status().isNoContent());
        mvc.perform(get(PATH, id)).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void rejectsBlankDuplicateAndSeventeenthTeam() throws Exception {
        long id = createTournament();
        teams.save(new TeamEntity(id, "волки"));
        mvc.perform(post(PATH, id).header(HEADER, "key").contentType(APPLICATION_JSON).content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(PATH, id).header(HEADER, "key").contentType(APPLICATION_JSON).content(TEAM))
                .andExpect(status().isConflict());
        for (int i = 2; i <= 16; i++) {
            teams.save(new TeamEntity(id, "Команда " + i));
        }
        mvc.perform(post(PATH, id).header(HEADER, "key").contentType(APPLICATION_JSON).content("{\"name\":\"17\"}"))
                .andExpect(status().isConflict());
        assertThat(teams.count()).isEqualTo(16);
    }

    @Test
    void protectsOtherTournamentsAndLocksTeamsAfterDraw() throws Exception {
        long id = createTournament();
        var team = teams.save(new TeamEntity(id, "Волки"));
        mvc.perform(delete(PATH + "/{teamId}", createTournament(), team.getId()).header(HEADER, "key"))
                .andExpect(status().isNotFound());
        mvc.perform(delete(PATH + "/{teamId}", id, team.getId())).andExpect(status().isForbidden());

        var tournament = repository.findById(id).orElseThrow();
        tournament.setStatus(TournamentStatus.IN_PROGRESS);
        repository.save(tournament);
        mvc.perform(delete(PATH + "/{teamId}", id, team.getId()).header(HEADER, "key"))
                .andExpect(status().isConflict());
        assertThat(teams.existsById(team.getId())).isTrue();
    }

    private long createTournament() {
        return tournaments.create(new TournamentRequest("Кубок", "CS2", LocalDate.of(2027, 5, 1)), "key").id();
    }
}
