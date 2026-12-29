package com.stadiumrush.match.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.stadiumrush.match.domain.SalesReportRepository;

// API des rapports de ventes (réservée à l'ADMIN)
@Tag(name = "Rapports de ventes")
@RestController
public class SalesReportController {

    private final JobOperator jobOperator;
    private final Job salesReportJob;
    private final SalesReportRepository salesReportRepository;

    public SalesReportController(JobOperator jobOperator,
                                 Job salesReportJob,
                                 SalesReportRepository salesReportRepository) {
        this.jobOperator = jobOperator;
        this.salesReportJob = salesReportJob;
        this.salesReportRepository = salesReportRepository;
    }

    @Operation(summary = "Calculer un rapport de ventes pour chaque match publié",
            description = "Rôle ADMIN. Lance le Job Spring Batch.")
    @PostMapping("/matches/sales-reports/run")
    public String run() throws Exception {
        // "time" change à chaque appel : Spring accepte de relancer le Job
        JobParameters parameters = new JobParametersBuilder()
                .addLong("time", System.currentTimeMillis())
                .toJobParameters();
        JobExecution execution = jobOperator.start(salesReportJob, parameters);
        return "Job " + execution.getStatus();
    }

    @Operation(summary = "Les rapports d'un match, du plus récent au plus ancien", description = "Rôle ADMIN.")
    @GetMapping("/matches/{id}/sales-reports")
    public List<SalesReportResponse> list(@PathVariable Long id) {
        return salesReportRepository.findByMatchIdOrderByGeneratedAtDesc(id)
                .stream()
                .map(SalesReportResponse::from)
                .toList();
    }
}