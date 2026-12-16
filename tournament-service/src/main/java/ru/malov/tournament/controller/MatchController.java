package ru.malov.tournament.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import ru.malov.tournament.dto.MatchResponse;
import ru.malov.tournament.dto.ScoreRequest;
import ru.malov.tournament.service.MatchService;

import static ru.malov.tournament.controller.TournamentController.ORGANIZER_TOKEN_HEADER;

@RestController
@Tag(name = "Сетка")
public class MatchController {

    private final MatchService matches;

    public MatchController(MatchService matches) {
        this.matches = matches;
    }

    @PostMapping("/api/tournaments/{id}/matches/{matchId}/result")
    @Operation(summary = "Записать счёт матча", security = @SecurityRequirement(name = "organizer"))
    public MatchResponse recordResult(@PathVariable long id, @PathVariable long matchId,
            @Parameter(hidden = true) @RequestHeader(name = ORGANIZER_TOKEN_HEADER, required = false) String token,
            @Valid @RequestBody ScoreRequest score) {
        return matches.recordResult(id, matchId, token, score);
    }
}
