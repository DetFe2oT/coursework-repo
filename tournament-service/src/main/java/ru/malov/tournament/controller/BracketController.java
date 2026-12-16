package ru.malov.tournament.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.malov.tournament.dto.MatchResponse;
import ru.malov.tournament.service.BracketService;

import java.util.List;

import static ru.malov.tournament.controller.TournamentController.ORGANIZER_TOKEN_HEADER;

@RestController
@Tag(name = "Сетка")
@RequestMapping("/api/tournaments/{id}/bracket")
public class BracketController {

    private final BracketService brackets;

    public BracketController(BracketService brackets) {
        this.brackets = brackets;
    }

    @GetMapping
    @Operation(summary = "Показать матчи по раундам")
    public List<MatchResponse> get(@PathVariable long id) {
        return brackets.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Провести жеребьёвку", security = @SecurityRequirement(name = "organizer"))
    public List<MatchResponse> draw(@PathVariable long id,
            @Parameter(hidden = true) @RequestHeader(name = ORGANIZER_TOKEN_HEADER, required = false) String token) {
        return brackets.draw(id, token);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Сбросить сетку до первого результата", security = @SecurityRequirement(name = "organizer"))
    public void reset(@PathVariable long id,
            @Parameter(hidden = true) @RequestHeader(name = ORGANIZER_TOKEN_HEADER, required = false) String token) {
        brackets.reset(id, token);
    }
}
