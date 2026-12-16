package ru.malov.bracket.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.server.ResponseStatusException;
import ru.malov.bracket.dto.MatchResult;
import ru.malov.bracket.dto.MatchResultRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BracketServiceTest {

    private final BracketService brackets = new BracketService();

    @ParameterizedTest
    @ValueSource(ints = {4, 8, 16})
    void everyTeamStartsOnceAndWinnersMeetInTheNextRound(int size) {
        var teamIds = LongStream.rangeClosed(1, size).boxed().toList();
        var matches = brackets.draw(teamIds, new Random(42));
        assertThat(matches).hasSize(size - 1);
        var participants = new ArrayList<Long>();
        for (var match : matches) {
            if (match.roundNumber() == 1) {
                participants.add(match.firstTeamId());
                participants.add(match.secondTeamId());
            } else {
                assertThat(match.firstTeamId()).isNull();
                assertThat(match.secondTeamId()).isNull();
            }
            if (match.nextMatchIndex() != null) {
                var next = matches.get(match.nextMatchIndex());
                assertThat(next.roundNumber()).isEqualTo(match.roundNumber() + 1);
                assertThat(next.position()).isEqualTo(match.position() / 2);
            }
        }
        assertThat(participants).containsExactlyInAnyOrderElementsOf(teamIds).isNotEqualTo(teamIds);
        assertThat(matches).filteredOn(match -> match.nextMatchIndex() == null).containsExactly(matches.getLast());
    }

    @Test
    void rejectsWrongSizeAndRepeatedTeams() {
        assertThatThrownBy(() -> brackets.draw(List.of(1L, 2L, 3L))).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> brackets.draw(List.of(1L, 2L, 3L, 1L))).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void adjacentWinnersTakeDifferentSlotsInTheSameMatch() {
        var left = new MatchResultRequest(11L, 12L, 0, 2, 2, false);
        var right = new MatchResultRequest(13L, 14L, 3, 1, 3, false);
        assertThat(brackets.result(left)).isEqualTo(new MatchResult(12L, 1, 0));
        assertThat(brackets.result(right)).isEqualTo(new MatchResult(13L, 1, 1));
    }

    @Test
    void finalHasAWinnerAndNoNextMatch() {
        var request = new MatchResultRequest(11L, 12L, 2, 1, 0, true);
        assertThat(brackets.result(request)).isEqualTo(new MatchResult(11L, null, null));
    }

    @Test
    void rejectsDrawNegativeScoreAndMissingOpponent() {
        for (var request : List.of(
                new MatchResultRequest(1L, 2L, 2, 2, 0, false),
                new MatchResultRequest(1L, 2L, -1, 2, 0, false),
                new MatchResultRequest(1L, null, 2, 0, 0, false))) {
            assertThatThrownBy(() -> brackets.result(request)).isInstanceOf(ResponseStatusException.class);
        }
    }
}
