package ru.malov.bracket.dto;

public record MatchResultRequest(
        Long firstTeamId,
        Long secondTeamId,
        Integer firstTeamScore,
        Integer secondTeamScore,
        Integer position,
        Boolean finalMatch
) {
}
