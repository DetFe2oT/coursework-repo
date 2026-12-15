package ru.malov.tournament.dto;

import jakarta.validation.constraints.NotBlank;

public record TeamRequest(@NotBlank String name) {
    public TeamRequest {
        name = name == null ? null : name.strip();
    }
}
