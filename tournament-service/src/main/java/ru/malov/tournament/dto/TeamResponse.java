package ru.malov.tournament.dto;

import ru.malov.tournament.entity.TeamEntity;

public record TeamResponse(long id, String name) {
    public static TeamResponse from(TeamEntity team) {
        return new TeamResponse(team.getId(), team.getName());
    }
}
