package ru.malov.tournament.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("matches")
public class MatchEntity {

    @Id
    private Long id;
    private final Long tournamentId;
    private final int roundNumber;
    private final int position;
    private Long firstTeamId;
    private Long secondTeamId;
    private Integer firstTeamScore;
    private Integer secondTeamScore;
    private Long winnerId;
    private Long nextMatchId;
    private MatchStatus status = MatchStatus.WAITING;

    public MatchEntity(Long tournamentId, int roundNumber, int position) {
        this.tournamentId = tournamentId;
        this.roundNumber = roundNumber;
        this.position = position;
    }

    public Long getId() {
        return id;
    }

    public Long getTournamentId() {
        return tournamentId;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public int getPosition() {
        return position;
    }

    public Long getFirstTeamId() {
        return firstTeamId;
    }

    public void setFirstTeamId(Long firstTeamId) {
        this.firstTeamId = firstTeamId;
    }

    public Long getSecondTeamId() {
        return secondTeamId;
    }

    public void setSecondTeamId(Long secondTeamId) {
        this.secondTeamId = secondTeamId;
    }

    public Integer getFirstTeamScore() {
        return firstTeamScore;
    }

    public void setFirstTeamScore(Integer firstTeamScore) {
        this.firstTeamScore = firstTeamScore;
    }

    public Integer getSecondTeamScore() {
        return secondTeamScore;
    }

    public void setSecondTeamScore(Integer secondTeamScore) {
        this.secondTeamScore = secondTeamScore;
    }

    public Long getWinnerId() {
        return winnerId;
    }

    public void setWinnerId(Long winnerId) {
        this.winnerId = winnerId;
    }

    public Long getNextMatchId() {
        return nextMatchId;
    }

    public void setNextMatchId(Long nextMatchId) {
        this.nextMatchId = nextMatchId;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public void setStatus(MatchStatus status) {
        this.status = status;
    }
}
