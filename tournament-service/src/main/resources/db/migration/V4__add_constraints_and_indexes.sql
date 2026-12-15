CREATE UNIQUE INDEX uq_teams_tournament_name
    ON teams (tournament_id, lower(btrim(name)));

ALTER TABLE matches
    ADD CONSTRAINT uq_matches_tournament_round_position
        UNIQUE (tournament_id, round_number, position),
    ADD CONSTRAINT chk_matches_nonnegative_scores
        CHECK (first_team_score >= 0 AND second_team_score >= 0);

CREATE INDEX idx_tournaments_status_date
    ON tournaments (status, tournament_date DESC);
