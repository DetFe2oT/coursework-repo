package ru.malov.bracket.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import ru.malov.bracket.dto.DrawnMatch;
import ru.malov.bracket.dto.MatchResult;
import ru.malov.bracket.dto.MatchResultRequest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

@Service
public class BracketService {

    public List<DrawnMatch> draw(List<Long> teamIds) {
        return draw(teamIds, ThreadLocalRandom.current());
    }

    List<DrawnMatch> draw(List<Long> teamIds, RandomGenerator random) {
        if (!List.of(4, 8, 16).contains(teamIds.size())
                || teamIds.stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(teamIds).size() != teamIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Нужны 4, 8 или 16 разных команд");
        }

        var shuffled = new ArrayList<>(teamIds);
        Collections.shuffle(shuffled, random);
        var matches = new ArrayList<DrawnMatch>();
        int round = 1;
        for (int count = teamIds.size() / 2; count > 0; count /= 2) {
            int nextRoundStart = matches.size() + count;
            for (int position = 0; position < count; position++) {
                Long first = round == 1 ? shuffled.get(position * 2) : null;
                Long second = round == 1 ? shuffled.get(position * 2 + 1) : null;
                Integer next = count == 1 ? null : nextRoundStart + position / 2;
                matches.add(new DrawnMatch(round, position, first, second, next));
            }
            round++;
        }
        return matches;
    }

    public MatchResult result(MatchResultRequest request) {
        if (request.firstTeamId() == null || request.firstTeamId() <= 0
                || request.secondTeamId() == null || request.secondTeamId() <= 0
                || request.firstTeamId().equals(request.secondTeamId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "В матче нужны две разные команды");
        }
        if (request.position() == null || request.position() < 0 || request.finalMatch() == null
                || (request.finalMatch() && request.position() != 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Некорректная позиция матча");
        }
        Integer first = request.firstTeamScore();
        Integer second = request.secondTeamScore();
        if (first == null || second == null || first < 0 || second < 0 || first.equals(second)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Укажите неотрицательный счёт без ничьей");
        }

        long winner = first > second ? request.firstTeamId() : request.secondTeamId();
        if (request.finalMatch()) {
            return new MatchResult(winner, null, null);
        }
        return new MatchResult(winner, request.position() / 2, request.position() % 2);
    }
}
