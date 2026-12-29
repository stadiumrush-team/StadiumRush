package com.stadiumrush.match.domain;

import com.stadiumrush.match.messaging.MatchEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class MatchService {

    private final MatchRepository matchRepository;
    private final StadiumRepository stadiumRepository;
    private final SectionRepository sectionRepository;
    private final SectionPriceRepository sectionPriceRepository;
    private final MatchEventPublisher matchEventPublisher;

    public MatchService(MatchRepository matchRepository,
                        StadiumRepository stadiumRepository,
                        SectionRepository sectionRepository,
                        SectionPriceRepository sectionPriceRepository,
                        MatchEventPublisher matchEventPublisher) {
        this.matchRepository = matchRepository;
        this.stadiumRepository = stadiumRepository;
        this.sectionRepository = sectionRepository;
        this.sectionPriceRepository = sectionPriceRepository;
        this.matchEventPublisher = matchEventPublisher;
    }

    // Créer un match (équipes, date, heure, stade) puis publier « match créé »
    public Match createMatch(String homeTeam, String awayTeam, LocalDateTime kickoff, Long stadiumId) {
        Stadium stadium = stadiumRepository.findById(stadiumId)
                .orElseThrow(() -> new IllegalArgumentException("Stade introuvable : " + stadiumId));

        Match match = new Match();
        match.setHomeTeam(homeTeam);
        match.setAwayTeam(awayTeam);
        match.setKickoff(kickoff);
        match.setStadium(stadium);
        Match saved = matchRepository.save(match);
        matchEventPublisher.matchCreated(saved, sectionRepository.findByStadiumId(stadiumId));
        return saved;
    }

    // Modifier un match (en préservant les ventes existantes)
    public Match updateMatch(Long matchId, String homeTeam, String awayTeam, LocalDateTime kickoff) {
        Match match = getDetail(matchId);
        if (match.getStatus() != MatchStatus.DRAFT) {
            throw new IllegalStateException("Impossible de modifier un match dont les ventes ont commencé");
        }
        match.setHomeTeam(homeTeam);
        match.setAwayTeam(awayTeam);
        match.setKickoff(kickoff);
        return matchRepository.save(match);
    }

    // Définir la période de vente
    public Match defineSalesPeriod(Long matchId, LocalDateTime openAt, LocalDateTime closeAt) {
        if (!openAt.isBefore(closeAt)) {
            throw new IllegalArgumentException("La date d'ouverture doit être avant la date de fermeture");
        }
        Match match = getDetail(matchId);
        if (closeAt.isAfter(match.getKickoff())) {
            throw new IllegalStateException("Les ventes doivent fermer avant le coup d'envoi");
        }
        match.setSalesOpenAt(openAt);
        match.setSalesCloseAt(closeAt);
        return matchRepository.save(match);
    }

    // Ouvrir les ventes : la période et le tarif de chaque section doivent être définis avant
    public Match openSales(Long matchId) {
        Match match = getDetail(matchId);
        if (match.getSalesOpenAt() == null || match.getSalesCloseAt() == null) {
            throw new IllegalStateException("Définissez la période de vente avant d'ouvrir les ventes");
        }
        List<String> unpriced = getSectionsWithPrices(match).stream()
                .filter(s -> s.price() == null)
                .map(s -> s.section().getCode())
                .toList();
        if (!unpriced.isEmpty()) {
            throw new IllegalStateException("Tarif manquant pour la section " + String.join(", ", unpriced));
        }
        match.openSales();
        return matchRepository.save(match);
    }

    // Fermer les ventes (RG07 : les blocages déjà accordés restent valides)
    public Match closeSales(Long matchId) {
        Match match = getDetail(matchId);
        match.closeSales();
        return matchRepository.save(match);
    }

    // Le Seat Service a créé les places du match. Renvoie false si le match n'existe pas
    public boolean markSeatsPrepared(Long matchId) {
        return matchRepository.markSeatsPrepared(matchId) > 0;
    }

    // Définir les tarifs par section
    public SectionPrice definePrice(Long matchId, Long sectionId, BigDecimal price, String currency) {
        Match match = getDetail(matchId);
        Section section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new IllegalArgumentException("Section introuvable : " + sectionId));

        SectionPrice sectionPrice = sectionPriceRepository
                .findByMatchIdAndSectionId(matchId, sectionId)
                .orElse(new SectionPrice());
        sectionPrice.setMatch(match);
        sectionPrice.setSection(section);
        sectionPrice.setPrice(price);
        sectionPrice.setCurrency(currency);
        return sectionPriceRepository.save(sectionPrice);
    }

    // Consulter la liste des matchs (seuls les matchs publiés)
    @Transactional(readOnly = true)
    public List<Match> listPublished() {
        return matchRepository.findByStatusNot(MatchStatus.DRAFT);
    }

    // Tous les matchs, brouillons compris (administrateur)
    @Transactional(readOnly = true)
    public List<Match> listAll() {
        return matchRepository.findAllByOrderByKickoffAsc();
    }

    // Les sections du stade avec le tarif du match, vide tant qu'il n'est pas défini
    @Transactional(readOnly = true)
    public List<PricedSection> getSectionsWithPrices(Match match) {
        Map<Long, SectionPrice> prices = sectionPriceRepository.findByMatchId(match.getId()).stream()
                .collect(Collectors.toMap(p -> p.getSection().getId(), Function.identity()));
        return sectionRepository.findByStadiumIdOrderByCodeAsc(match.getStadium().getId()).stream()
                .map(section -> new PricedSection(section, prices.get(section.getId())))
                .toList();
    }

    public record PricedSection(Section section, SectionPrice price) {
    }

    // Consulter le détail d'un match
    @Transactional(readOnly = true)
    public Match getDetail(Long matchId) {
        return matchRepository.findById(matchId)
                .orElseThrow(() -> new IllegalArgumentException("Match introuvable : " + matchId));
    }

    // Consulter les tarifs par section (inclus dans le détail)
    @Transactional(readOnly = true)
    public List<SectionPrice> getPrices(Long matchId) {
        return sectionPriceRepository.findByMatchId(matchId);
    }
}