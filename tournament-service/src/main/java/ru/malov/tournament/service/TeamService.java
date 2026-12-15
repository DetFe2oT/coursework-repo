package ru.malov.tournament.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.malov.tournament.dto.TeamResponse;
import ru.malov.tournament.entity.TeamEntity;
import ru.malov.tournament.repository.TeamRepository;

import java.util.List;
import java.util.Objects;

@Service
public class TeamService {

    private static final int MAX_TEAMS = 16;

    private final TournamentService tournaments;
    private final TeamRepository teams;

    public TeamService(TournamentService tournaments, TeamRepository teams) {
        this.tournaments = tournaments;
        this.teams = teams;
    }

    public List<TeamResponse> list(long tournamentId) {
        tournaments.get(tournamentId);
        return teams.findByTournamentIdOrderByIdAsc(tournamentId).stream().map(TeamResponse::from).toList();
    }

    @Transactional
    public TeamResponse add(long tournamentId, String token, String name) {
        tournaments.lockDraft(tournamentId, token);
        return save(new TeamEntity(tournamentId, name));
    }

    @Transactional
    public TeamResponse rename(long tournamentId, long teamId, String token, String name) {
        tournaments.lockDraft(tournamentId, token);
        var team = findTeam(tournamentId, teamId);
        team.setName(name);
        return save(team);
    }

    @Transactional
    public void delete(long tournamentId, long teamId, String token) {
        tournaments.lockDraft(tournamentId, token);
        teams.delete(findTeam(tournamentId, teamId));
    }

    private TeamEntity findTeam(long tournamentId, long teamId) {
        return teams.findByTournamentIdAndId(tournamentId, teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Команда не найдена"));
    }

    private TeamResponse save(TeamEntity team) {
        var participants = teams.findByTournamentIdOrderByIdAsc(team.getTournamentId());
        if (team.getId() == null && participants.size() >= MAX_TEAMS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "В турнире уже 16 команд");
        }
        for (var other : participants) {
            if (!Objects.equals(other.getId(), team.getId()) && other.getName().equalsIgnoreCase(team.getName())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Команда с таким названием уже есть");
            }
        }
        return TeamResponse.from(teams.save(team));
    }
}
