package ru.malov.tournament.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import ru.malov.tournament.IntegrationTest;
import ru.malov.tournament.entity.TournamentEntity;
import ru.malov.tournament.entity.TournamentStatus;
import ru.malov.tournament.repository.TournamentRepository;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class TournamentControllerTest {

    private static final String API = "/api/tournaments";
    private static final String TOKEN = "X-Organizer-Token";
    private static final String UPDATE = """
            {"name":"Лига","discipline":"Dota 2","tournamentDate":"2027-06-10"}
            """;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TournamentRepository tournaments;

    @Test
    void organizerCanEditDraftAndPublicViewHidesToken() throws Exception {
        var created = createTournament();
        String path = created.getHeader("Location");
        String token = created.getHeader(TOKEN);
        assertThat(tournaments.findAll().getFirst().getOrganizerTokenHash()).isNotEqualTo(token);

        mvc.perform(put(path).header(TOKEN, token).contentType(APPLICATION_JSON).content(UPDATE))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(TOKEN));

        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(TOKEN))
                .andExpect(jsonPath("$.name").value("Лига"))
                .andExpect(jsonPath("$.discipline").value("Dota 2"))
                .andExpect(jsonPath("$.tournamentDate").value("2027-06-10"))
                .andExpect(jsonPath("$.organizerToken").doesNotExist())
                .andExpect(jsonPath("$.organizerTokenHash").doesNotExist());
    }

    @Test
    void listsAllTournamentsOrFiltersByStatus() throws Exception {
        createTournament();
        var started = new TournamentEntity("Лига", "CS2", LocalDate.of(2027, 8, 1), "test-hash");
        started.setStatus(TournamentStatus.IN_PROGRESS);
        tournaments.save(started);

        mvc.perform(get(API))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", contains("Лига", "Кубок")))
                .andExpect(jsonPath("$[*].organizerTokenHash").isEmpty());
        mvc.perform(get(API).param("status", "DRAFT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", contains("Кубок")));
    }

    @Test
    void rejectsMissingOrWrongOrganizerToken() throws Exception {
        String path = createTournament().getHeader("Location");
        mvc.perform(put(path).contentType(APPLICATION_JSON).content(UPDATE))
                .andExpect(status().isForbidden());
        mvc.perform(put(path).header(TOKEN, "wrong").contentType(APPLICATION_JSON).content(UPDATE))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value("Нужен токен организатора"));
        assertThat(tournaments.findAll().getFirst().getName()).isEqualTo("Кубок");
    }

    @Test
    void rejectsEditingAfterDraw() throws Exception {
        var created = createTournament();
        var tournament = tournaments.findAll().getFirst();
        tournament.setStatus(TournamentStatus.IN_PROGRESS);
        tournaments.save(tournament);

        mvc.perform(put(created.getHeader("Location")).header(TOKEN, created.getHeader(TOKEN))
                        .contentType(APPLICATION_JSON).content(UPDATE))
                .andExpect(status().isConflict());
    }

    @Test
    void organizerLinkIsPrivateAndWorksOnlyForItsTournament() throws Exception {
        var first = createTournament();
        var second = createTournament();
        String path = first.getHeader("Location");
        String token = first.getHeader(TOKEN);
        String id = path.substring(path.lastIndexOf('/') + 1);
        assertThat(first.getHeader("X-Organizer-Link")).isEqualTo("/organizer.html#" + id + "/" + token);
        assertThat(first.getHeader("Cache-Control")).contains("no-store");

        mvc.perform(get(path + "/organizer").header(TOKEN, token))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(TOKEN))
                .andExpect(header().doesNotExist("X-Organizer-Link"));
        mvc.perform(get(path + "/organizer").header(TOKEN, second.getHeader(TOKEN)))
                .andExpect(status().isForbidden());
        mvc.perform(post(path + "/teams").header(TOKEN, second.getHeader(TOKEN))
                        .contentType(APPLICATION_JSON).content("{\"name\":\"Волки\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get(path)).andExpect(header().doesNotExist("X-Organizer-Link"));
    }

    @Test
    void onlyOrganizerCanDeleteTournament() throws Exception {
        var created = createTournament();
        String path = created.getHeader("Location");
        mvc.perform(delete(path).header(TOKEN, "wrong")).andExpect(status().isForbidden());
        mvc.perform(delete(path).header(TOKEN, created.getHeader(TOKEN))).andExpect(status().isNoContent());
        mvc.perform(get(path)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsBlankName() throws Exception {
        mvc.perform(post(API).contentType(APPLICATION_JSON).content("""
                        {"name":"  ","discipline":"CS2","tournamentDate":"2027-05-01"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.fields[0]").value("name"));
        assertThat(tournaments.count()).isZero();
    }

    @Test
    void openApiDescribesOrganizerAccessAndPublicReads() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.organizer.name").value(TOKEN))
                .andExpect(jsonPath("$.paths['/api/tournaments'].post.responses['201'].headers['X-Organizer-Token']").exists())
                .andExpect(jsonPath("$.paths['/api/tournaments/{tournamentId}/teams'].post.security[0].organizer").exists())
                .andExpect(jsonPath("$.paths['/api/tournaments/{id}'].get.security").doesNotExist());
    }

    private MockHttpServletResponse createTournament() throws Exception {
        return mvc.perform(post(API).contentType(APPLICATION_JSON).content("""
                        {"name":" Кубок ","discipline":"CS2","tournamentDate":"2027-05-01"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(header().exists(TOKEN))
                .andExpect(jsonPath("$.name").value("Кубок"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.organizerTokenHash").doesNotExist())
                .andReturn().getResponse();
    }
}
