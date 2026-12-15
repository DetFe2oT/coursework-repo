package ru.malov.tournament.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record TournamentRequest(
        @NotBlank String name,
        @NotBlank String discipline,
        @NotNull LocalDate tournamentDate
) {
    public TournamentRequest {
        name = name == null ? null : name.strip();
        discipline = discipline == null ? null : discipline.strip();
    }
}
