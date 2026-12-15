package ru.malov.tournament.repository;

import org.springframework.data.repository.ListCrudRepository;
import ru.malov.tournament.entity.TournamentEntity;
import ru.malov.tournament.entity.TournamentStatus;

import java.util.List;

public interface TournamentRepository extends ListCrudRepository<TournamentEntity, Long> {

    List<TournamentEntity> findAllByOrderByTournamentDateDesc();

    List<TournamentEntity> findByStatusOrderByTournamentDateDesc(TournamentStatus status);
}
