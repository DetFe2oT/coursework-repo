package ru.malov.tournament.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.malov.tournament.dto.TournamentRequest;
import ru.malov.tournament.dto.TournamentResponse;
import ru.malov.tournament.entity.TournamentStatus;
import ru.malov.tournament.service.TournamentService;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Турниры")
@RequestMapping("/api/tournaments")
public class TournamentController {

    static final String ORGANIZER_TOKEN_HEADER = "X-Organizer-Token";

    private final TournamentService tournaments;

    public TournamentController(TournamentService tournaments) {
        this.tournaments = tournaments;
    }

    @PostMapping
    @Operation(summary = "Создать турнир")
    @ApiResponse(responseCode = "201", description = "Черновик создан", useReturnTypeSchema = true, headers = {
            @Header(name = "Location", description = "Путь к турниру"),
            @Header(name = ORGANIZER_TOKEN_HEADER, description = "Токен выдаётся один раз"),
            @Header(name = "X-Organizer-Link", description = "Закрытая ссылка организатора")
    })
    public ResponseEntity<TournamentResponse> create(@Valid @RequestBody TournamentRequest request) {
        String token = UUID.randomUUID().toString();
        TournamentResponse tournament = tournaments.create(request, token);
        return ResponseEntity.created(URI.create("/api/tournaments/" + tournament.id()))
                .header(ORGANIZER_TOKEN_HEADER, token)
                .header("X-Organizer-Link", "/organizer.html#" + tournament.id() + "/" + token)
                .cacheControl(CacheControl.noStore())
                .body(tournament);
    }

    @GetMapping
    @Operation(summary = "Показать турниры по дате проведения")
    public List<TournamentResponse> list(@RequestParam(required = false) TournamentStatus status) {
        return tournaments.list(status);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Открыть турнир")
    public TournamentResponse get(@PathVariable long id) {
        return tournaments.get(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Изменить черновик", security = @SecurityRequirement(name = "organizer"))
    public TournamentResponse update(@PathVariable long id,
            @Parameter(hidden = true) @RequestHeader(name = ORGANIZER_TOKEN_HEADER, required = false) String token,
            @Valid @RequestBody TournamentRequest request) {
        return tournaments.update(id, token, request);
    }

    @GetMapping("/{id}/organizer")
    @Operation(summary = "Проверить доступ организатора", security = @SecurityRequirement(name = "organizer"))
    public ResponseEntity<TournamentResponse> organizer(@PathVariable long id,
            @Parameter(hidden = true) @RequestHeader(name = ORGANIZER_TOKEN_HEADER, required = false) String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tournaments.getForOrganizer(id, token));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить турнир и его результаты", security = @SecurityRequirement(name = "organizer"))
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id,
            @Parameter(hidden = true) @RequestHeader(name = ORGANIZER_TOKEN_HEADER, required = false) String token) {
        tournaments.delete(id, token);
    }
}
