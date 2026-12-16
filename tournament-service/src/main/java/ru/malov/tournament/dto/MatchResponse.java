package ru.malov.tournament.dto;

import ru.malov.tournament.entity.MatchEntity;
import ru.malov.tournament.entity.MatchStatus;

public record MatchResponse(
        long id,
        int roundNumber,
        int position,
        Long firstTeamId,
        Long secondTeamId,
        Integer firstTeamScore,
        Integer secondTeamScore,
        Long winnerId,
        Long nextMatchId,
        MatchStatus status
) {
    public static MatchResponse from(MatchEntity match) {
        return new MatchResponse(match.getId(), match.getRoundNumber(), match.getPosition(),
                match.getFirstTeamId(), match.getSecondTeamId(), match.getFirstTeamScore(),
                match.getSecondTeamScore(), match.getWinnerId(), match.getNextMatchId(), match.getStatus());
    }
}
