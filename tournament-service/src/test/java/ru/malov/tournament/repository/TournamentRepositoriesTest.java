package ru.malov.tournament.repository;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.postgresql.util.PSQLState;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.malov.tournament.entity.MatchEntity;
import ru.malov.tournament.entity.MatchStatus;
import ru.malov.tournament.entity.TeamEntity;
import ru.malov.tournament.entity.TournamentEntity;
import ru.malov.tournament.entity.TournamentStatus;

import java.sql.SQLException;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
class TournamentRepositoriesTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private TournamentRepository tournaments;
    @Autowired
    private TeamRepository teams;
    @Autowired
    private MatchRepository matches;

    @Test
    void startupAppliesAllMigrations(@Autowired Flyway flyway) {
        flyway.validate();
        assertThat(flyway.info().current()).isNotNull();
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    void findsOnlyRequestedStatusWithLatestTournamentFirst() {
        TournamentEntity earlier = createTournament("Весенний кубок");
        TournamentEntity later = createTournament("Летний кубок");
        later.setTournamentDate(earlier.getTournamentDate().plusMonths(3));
        tournaments.save(later);
        TournamentEntity started = createTournament("Лига");
        started.setStatus(TournamentStatus.IN_PROGRESS);
        tournaments.save(started);

        assertThat(tournaments.findByStatusOrderByTournamentDateDesc(TournamentStatus.DRAFT))
                .extracting(TournamentEntity::getId)
                .containsExactly(later.getId(), earlier.getId());
    }

    @Test
    void staleUpdateCannotOverwriteTournament() {
        TournamentEntity tournament = createTournament("Кубок");
        TournamentEntity stale = tournaments.findById(tournament.getId()).orElseThrow();
        tournament.setStatus(TournamentStatus.IN_PROGRESS);
        tournaments.save(tournament);

        stale.setName("Новое название");
        assertThatThrownBy(() -> tournaments.save(stale))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    void teamNamesAreScopedToTournamentAndRenamingPreservesCreationTime() {
        Long tournamentId = createTournament("Кубок").getId();
        Long otherId = createTournament("Лига").getId();
        Long teamId = teams.save(new TeamEntity(tournamentId, "Волки")).getId();
        teams.save(new TeamEntity(otherId, "Волки"));

        TeamEntity team = teams.findByTournamentIdAndId(tournamentId, teamId).orElseThrow();
        assertThat(team.getCreatedAt()).isNotNull();
        team.setName("Соколы");
        teams.save(team);

        assertThat(teams.findByTournamentIdAndId(otherId, teamId)).isEmpty();
        assertThat(teams.findByTournamentIdOrderByIdAsc(tournamentId)).singleElement().satisfies(saved -> {
            assertThat(saved.getName()).isEqualTo("Соколы");
            assertThat(saved.getCreatedAt()).isEqualTo(team.getCreatedAt());
        });
    }

    @Test
    void rejectsDuplicateTeamNameIgnoringCaseAndOuterSpaces() {
        Long id = createTournament("Кубок").getId();
        teams.save(new TeamEntity(id, "Волки"));

        assertSqlError(PSQLState.UNIQUE_VIOLATION, () -> teams.save(new TeamEntity(id, " волки ")));
    }

    @Test
    void bracketKeepsRoundOrderAndDistinguishesZeroFromMissingScore() {
        Long id = createTournament("Кубок").getId();
        Long otherId = createTournament("Лига").getId();
        MatchEntity finalMatch = matches.save(new MatchEntity(id, 2, 0));
        MatchEntity second = matches.save(new MatchEntity(id, 1, 1));
        matches.save(new MatchEntity(otherId, 1, 0));
        MatchEntity first = new MatchEntity(id, 1, 0);
        first.setFirstTeamId(teams.save(new TeamEntity(id, "Волки")).getId());
        first.setSecondTeamId(teams.save(new TeamEntity(id, "Соколы")).getId());
        first.setNextMatchId(finalMatch.getId());
        first.setStatus(MatchStatus.READY);
        matches.save(first);

        first.setFirstTeamScore(0);
        first.setSecondTeamScore(2);
        first.setWinnerId(first.getSecondTeamId());
        first.setStatus(MatchStatus.FINISHED);
        matches.save(first);

        var bracket = matches.findByTournamentIdOrderByRoundNumberAscPositionAsc(id);
        assertThat(bracket).extracting(MatchEntity::getId)
                .containsExactly(first.getId(), second.getId(), finalMatch.getId());
        MatchEntity result = bracket.getFirst();
        assertThat(result.getStatus()).isEqualTo(MatchStatus.FINISHED);
        assertThat(result.getFirstTeamScore()).isZero();
        assertThat(result.getSecondTeamScore()).isEqualTo(2);
        assertThat(result.getWinnerId()).isEqualTo(first.getSecondTeamId());
        assertThat(result.getNextMatchId()).isEqualTo(finalMatch.getId());
        assertThat(bracket.getLast().getFirstTeamScore()).isNull();
        assertThat(matches.findByTournamentIdAndId(otherId, first.getId())).isEmpty();
    }

    @Test
    void rejectsDuplicatePositionWithinRound() {
        Long id = createTournament("Кубок").getId();
        matches.save(new MatchEntity(id, 1, 0));

        assertSqlError(PSQLState.UNIQUE_VIOLATION, () -> matches.save(new MatchEntity(id, 1, 0)));
    }

    @ParameterizedTest
    @CsvSource({"-1, 2", "2, -1"})
    void rejectsNegativeScores(int firstScore, int secondScore) {
        MatchEntity match = new MatchEntity(createTournament("Кубок").getId(), 1, 0);
        match.setFirstTeamScore(firstScore);
        match.setSecondTeamScore(secondScore);

        assertSqlError(PSQLState.CHECK_VIOLATION, () -> matches.save(match));
    }

    @Test
    void rejectsTeamFromAnotherTournament() {
        MatchEntity match = new MatchEntity(createTournament("Кубок").getId(), 1, 0);
        Long otherId = createTournament("Лига").getId();
        match.setFirstTeamId(teams.save(new TeamEntity(otherId, "Волки")).getId());

        assertSqlError(PSQLState.FOREIGN_KEY_VIOLATION, () -> matches.save(match));
    }

    @Test
    void rejectsNextMatchFromAnotherTournament() {
        MatchEntity match = new MatchEntity(createTournament("Кубок").getId(), 1, 0);
        Long otherId = createTournament("Лига").getId();
        match.setNextMatchId(matches.save(new MatchEntity(otherId, 2, 0)).getId());

        assertSqlError(PSQLState.FOREIGN_KEY_VIOLATION, () -> matches.save(match));
    }

    @Test
    void deletingTournamentRemovesItsTeamsAndMatches() {
        TournamentEntity tournament = createTournament("Кубок");
        TeamEntity team = teams.save(new TeamEntity(tournament.getId(), "Волки"));
        MatchEntity match = new MatchEntity(tournament.getId(), 1, 0);
        match.setFirstTeamId(team.getId());
        matches.save(match);

        tournaments.delete(tournament);

        assertThat(teams.findById(team.getId())).isEmpty();
        assertThat(matches.findById(match.getId())).isEmpty();
    }

    private TournamentEntity createTournament(String name) {
        return tournaments.save(new TournamentEntity(name, "CS2", LocalDate.of(2026, 5, 1), "test-hash"));
    }

    private static void assertSqlError(PSQLState expected, ThrowingCallable operation) {
        assertThatThrownBy(operation).rootCause().isInstanceOfSatisfying(SQLException.class,
                error -> assertThat(error.getSQLState()).isEqualTo(expected.getState()));
    }
}
