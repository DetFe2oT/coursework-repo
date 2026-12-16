package ru.malov.tournament.service;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.malov.tournament.dto.MatchResponse;
import ru.malov.tournament.entity.TournamentEntity;
import ru.malov.tournament.repository.MatchRepository;

import java.util.List;

import static ru.malov.tournament.config.CacheConfig.BRACKETS;

@Component
public class BracketCache {

    private final MatchRepository matches;
    private final ApplicationEventPublisher events;

    BracketCache(MatchRepository matches, ApplicationEventPublisher events) {
        this.matches = matches;
        this.events = events;
    }

    // Поздний ответ на старый запрос не перезапишет сетку новой версии.
    @Cacheable(cacheNames = BRACKETS, key = "#id + ':' + #version", unless = "#result.length == 0")
    public MatchResponse[] read(long id, long version) {
        return load(id).toArray(MatchResponse[]::new);
    }

    List<MatchResponse> load(long id) {
        return matches.findByTournamentIdOrderByRoundNumberAscPositionAsc(id).stream()
                .map(MatchResponse::from).toList();
    }

    void invalidateAfterCommit(TournamentEntity tournament) {
        events.publishEvent(new Changed(tournament.getId(), tournament.getVersion()));
    }

    public record Changed(long id, long version) {
    }

    @TransactionalEventListener
    @CacheEvict(cacheNames = BRACKETS, key = "#event.id() + ':' + #event.version()")
    public void evict(Changed event) {
        // Spring удалит прежнюю версию только после успешной фиксации транзакции.
    }
}
