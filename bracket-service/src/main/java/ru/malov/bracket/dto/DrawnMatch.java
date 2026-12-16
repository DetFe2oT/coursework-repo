package ru.malov.bracket.dto;

public record DrawnMatch(int roundNumber, int position, Long firstTeamId, Long secondTeamId, Integer nextMatchIndex) {
}
