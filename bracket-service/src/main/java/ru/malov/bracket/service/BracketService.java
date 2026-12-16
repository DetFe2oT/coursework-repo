package ru.malov.bracket.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import ru.malov.bracket.dto.DrawnMatch;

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
}
