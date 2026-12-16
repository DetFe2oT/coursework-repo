package ru.malov.tournament.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ScoreRequest(
        @NotNull @PositiveOrZero Integer firstTeamScore,
        @NotNull @PositiveOrZero Integer secondTeamScore
) {
}
