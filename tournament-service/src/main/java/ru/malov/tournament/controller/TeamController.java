package ru.malov.tournament.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.malov.tournament.dto.TeamRequest;
import ru.malov.tournament.dto.TeamResponse;
import ru.malov.tournament.service.TeamService;

import java.net.URI;
import java.util.List;

import static ru.malov.tournament.controller.TournamentController.ORGANIZER_TOKEN_HEADER;

@RestController
@Tag(name = "Команды")
@RequestMapping("/api/tournaments/{tournamentId}/teams")
public class TeamController {

    private final TeamService teams;

    public TeamController(TeamService teams) {
        this.teams = teams;
    }

    @GetMapping
    @Operation(summary = "Показать участников турнира")
    public List<TeamResponse> list(@PathVariable long tournamentId) {
        return teams.list(tournamentId);
    }

    @PostMapping
    @Operation(summary = "Добавить команду", security = @SecurityRequirement(name = "organizer"))
    @ApiResponse(responseCode = "201", description = "Команда добавлена", useReturnTypeSchema = true)
    public ResponseEntity<TeamResponse> add(@PathVariable long tournamentId,
            @Parameter(hidden = true) @RequestHeader(name = ORGANIZER_TOKEN_HEADER, required = false) String token,
            @Valid @RequestBody TeamRequest request) {
        var team = teams.add(tournamentId, token, request.name());
        return ResponseEntity.created(URI.create("/api/tournaments/" + tournamentId + "/teams/" + team.id()))
                .body(team);
    }

    @PutMapping("/{teamId}")
    @Operation(summary = "Переименовать команду", security = @SecurityRequirement(name = "organizer"))
    public TeamResponse rename(@PathVariable long tournamentId, @PathVariable long teamId,
            @Parameter(hidden = true) @RequestHeader(name = ORGANIZER_TOKEN_HEADER, required = false) String token,
            @Valid @RequestBody TeamRequest request) {
        return teams.rename(tournamentId, teamId, token, request.name());
    }

    @DeleteMapping("/{teamId}")
    @Operation(summary = "Удалить команду", security = @SecurityRequirement(name = "organizer"))
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long tournamentId, @PathVariable long teamId,
            @Parameter(hidden = true) @RequestHeader(name = ORGANIZER_TOKEN_HEADER, required = false) String token) {
        teams.delete(tournamentId, teamId, token);
    }
}
