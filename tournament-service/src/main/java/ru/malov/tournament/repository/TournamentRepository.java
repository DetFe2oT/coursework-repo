package ru.malov.tournament.repository;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import ru.malov.tournament.entity.TournamentEntity;
import ru.malov.tournament.entity.TournamentStatus;

import java.util.List;
import java.util.Optional;

public interface TournamentRepository extends ListCrudRepository<TournamentEntity, Long> {

    @Query("SELECT * FROM tournaments WHERE id = :id FOR UPDATE")
    Optional<TournamentEntity> findByIdForUpdate(long id);

    List<TournamentEntity> findAllByOrderByTournamentDateDesc();

    List<TournamentEntity> findByStatusOrderByTournamentDateDesc(TournamentStatus status);
}
