package ru.malov.tournament.repository;

import org.springframework.data.repository.ListCrudRepository;
import ru.malov.tournament.entity.TeamEntity;

import java.util.List;
import java.util.Optional;

public interface TeamRepository extends ListCrudRepository<TeamEntity, Long> {

    List<TeamEntity> findByTournamentIdOrderByIdAsc(Long tournamentId);

    Optional<TeamEntity> findByTournamentIdAndId(Long tournamentId, Long id);
}
