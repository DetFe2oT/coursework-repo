package ru.malov.tournament.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.ReadOnlyProperty;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.time.LocalDate;

@Table("tournaments")
public class TournamentEntity {

    @Id
    private Long id;
    private String name;
    private String discipline;
    private LocalDate tournamentDate;
    private TournamentStatus status = TournamentStatus.DRAFT;
    private final String organizerTokenHash;

    @Version
    private Long version;

    @ReadOnlyProperty
    private Instant createdAt;

    public TournamentEntity(String name, String discipline, LocalDate tournamentDate, String organizerTokenHash) {
        this.name = name;
        this.discipline = discipline;
        this.tournamentDate = tournamentDate;
        this.organizerTokenHash = organizerTokenHash;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDiscipline() {
        return discipline;
    }

    public void setDiscipline(String discipline) {
        this.discipline = discipline;
    }

    public LocalDate getTournamentDate() {
        return tournamentDate;
    }

    public void setTournamentDate(LocalDate tournamentDate) {
        this.tournamentDate = tournamentDate;
    }

    public TournamentStatus getStatus() {
        return status;
    }

    public void setStatus(TournamentStatus status) {
        this.status = status;
    }

    public String getOrganizerTokenHash() {
        return organizerTokenHash;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
