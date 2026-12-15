package ru.malov.tournament.dto;

import ru.malov.tournament.entity.TournamentEntity;
import ru.malov.tournament.entity.TournamentStatus;

import java.time.LocalDate;

public record TournamentResponse(
        Long id,
        String name,
        String discipline,
        LocalDate tournamentDate,
        TournamentStatus status
) {
    public static TournamentResponse from(TournamentEntity tournament) {
        return new TournamentResponse(tournament.getId(), tournament.getName(), tournament.getDiscipline(),
                tournament.getTournamentDate(), tournament.getStatus());
    }
}
