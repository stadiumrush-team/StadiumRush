package com.stadiumrush.ticket.domain;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/** One ticket per confirmed sale: reservationId is unique. */
@Entity
@Table(indexes = {@Index(columnList = "clientId"), @Index(columnList = "matchId")})
public class Ticket {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    @Id
    private UUID id;
    @Column(unique = true, nullable = false)
    private String ticketCode;
    @Column(unique = true, nullable = false)
    private UUID reservationId;
    private String clientId;
    private Long matchId;
    private Long seatId;
    private String matchLabel;
    private String stadiumName;
    private String seatLabel;
    private Instant issuedAt;

    protected Ticket() {
    }

    public Ticket(UUID reservationId, String clientId, Long matchId, Long seatId, String matchLabel,
                  String stadiumName, String seatLabel) {
        this.id = UUID.randomUUID();
        this.ticketCode = newCode();
        this.reservationId = reservationId;
        this.clientId = clientId;
        this.matchId = matchId;
        this.seatId = seatId;
        this.matchLabel = matchLabel;
        this.stadiumName = stadiumName;
        this.seatLabel = seatLabel;
        this.issuedAt = Instant.now();
    }

    private static String newCode() {
        StringBuilder code = new StringBuilder("SR-");
        for (int i = 0; i < 10; i++) {
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    public UUID getId() { return id; }
    public String getTicketCode() { return ticketCode; }
    public UUID getReservationId() { return reservationId; }
    public String getClientId() { return clientId; }
    public Long getMatchId() { return matchId; }
    public Long getSeatId() { return seatId; }
    public String getMatchLabel() { return matchLabel; }
    public String getStadiumName() { return stadiumName; }
    public String getSeatLabel() { return seatLabel; }
    public Instant getIssuedAt() { return issuedAt; }
}
