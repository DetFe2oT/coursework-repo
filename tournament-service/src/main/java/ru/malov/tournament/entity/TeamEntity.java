package ru.malov.tournament.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.ReadOnlyProperty;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

@Table("teams")
public class TeamEntity {

    @Id
    private Long id;
    private final Long tournamentId;
    private String name;

    @ReadOnlyProperty
    private Instant createdAt;

    public TeamEntity(Long tournamentId, String name) {
        this.tournamentId = tournamentId;
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public Long getTournamentId() {
        return tournamentId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
