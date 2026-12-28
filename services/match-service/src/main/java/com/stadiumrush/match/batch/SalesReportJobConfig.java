package com.stadiumrush.match.batch;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.support.ListItemReader;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import com.stadiumrush.match.client.BookingClient;
import com.stadiumrush.match.client.BookingInfo;
import com.stadiumrush.match.domain.Match;
import com.stadiumrush.match.domain.MatchRepository;
import com.stadiumrush.match.domain.MatchStatus;
import com.stadiumrush.match.domain.SalesReport;
import com.stadiumrush.match.domain.SalesReportRepository;

// Configuration du Job Spring Batch qui calcule les rapports de ventes
@Configuration
public class SalesReportJobConfig {

    // 1. Reader : lit les matchs publiés (tous sauf DRAFT)
    // @StepScope : la liste est relue à chaque lancement du Job
    @Bean
    @StepScope
    public ListItemReader<Match> salesReportReader(MatchRepository matchRepository) {
        return new ListItemReader<>(matchRepository.findByStatusNot(MatchStatus.DRAFT));
    }

    // 2. Processor : pour un match, appelle le Booking Service et calcule le rapport
    @Bean
    public ItemProcessor<Match, SalesReport> salesReportProcessor(BookingClient bookingClient) {
        return match -> {
            List<BookingInfo> bookings = bookingClient.getBookingsByMatch(match.getId());

            int sold = 0;
            int pending = 0;
            int cancelled = 0;
            BigDecimal revenue = BigDecimal.ZERO;

            for (BookingInfo booking : bookings) {
                if (booking.status() == null) {
                    continue;
                }
                switch (booking.status()) {
                    case "CONFIRMED" -> {
                        sold++;
                        if (booking.amount() != null) {
                            revenue = revenue.add(booking.amount());
                        }
                    }
                    case "PENDING_PAYMENT" -> pending++;
                    case "PAYMENT_FAILED", "CANCELLED", "EXPIRED", "REFUND_REQUIRED" -> cancelled++;
                    default -> {
                        // statut inconnu : on l'ignore
                    }
                }
            }

            LocalDateTime now = LocalDateTime.now();
            SalesReport report = new SalesReport();
            report.setMatch(match);
            report.setGeneratedAt(now);
            report.setPeriodStart(match.getSalesOpenAt());
            report.setPeriodEnd(now);
            report.setSoldCount(sold);
            report.setConfirmedRevenue(revenue);
            report.setPendingPayments(pending);
            report.setCancelledPayments(cancelled);
            return report;
        };
    }

    // 3. Writer : enregistre les rapports dans la base
    @Bean
    public ItemWriter<SalesReport> salesReportWriter(SalesReportRepository salesReportRepository) {
        return chunk -> salesReportRepository.saveAll(chunk.getItems());
    }

    // Step : Reader -> Processor -> Writer, par paquets de 10 matchs
    @Bean
    public Step salesReportStep(JobRepository jobRepository,
                                PlatformTransactionManager transactionManager,
                                ListItemReader<Match> salesReportReader,
                                ItemProcessor<Match, SalesReport> salesReportProcessor,
                                ItemWriter<SalesReport> salesReportWriter) {
        return new StepBuilder("salesReportStep", jobRepository)
                .<Match, SalesReport>chunk(10)
                .transactionManager(transactionManager)
                .reader(salesReportReader)
                .processor(salesReportProcessor)
                .writer(salesReportWriter)
                .build();

    }

    // Job : tout le travail, avec une seule étape
    @Bean
    public Job salesReportJob(JobRepository jobRepository, Step salesReportStep) {
        return new JobBuilder("salesReportJob", jobRepository)
                .start(salesReportStep)
                .build();
    }
}