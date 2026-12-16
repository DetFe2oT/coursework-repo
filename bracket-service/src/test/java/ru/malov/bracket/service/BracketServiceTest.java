package ru.malov.bracket.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.server.ResponseStatusException;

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
}
