package ru.malov.bracket.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.malov.bracket.dto.DrawnMatch;
import ru.malov.bracket.dto.MatchResult;
import ru.malov.bracket.dto.MatchResultRequest;
import ru.malov.bracket.service.BracketService;

import java.util.List;

@RestController
public class BracketController {

    private final BracketService brackets;

    public BracketController(BracketService brackets) {
        this.brackets = brackets;
    }

    @PostMapping("/api/brackets")
    public List<DrawnMatch> draw(@RequestBody List<Long> teamIds) {
        return brackets.draw(teamIds);
    }

    @PostMapping("/api/brackets/result")
    public MatchResult result(@RequestBody MatchResultRequest request) {
        return brackets.result(request);
    }
}
