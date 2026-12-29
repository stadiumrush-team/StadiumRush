package com.stadiumrush.booking.domain;

import com.stadiumrush.booking.client.PaymentClient;
import com.stadiumrush.booking.client.PaymentClient.PaymentOutcome;
import com.stadiumrush.booking.client.PaymentClient.PaymentResult;
import com.stadiumrush.booking.client.SeatServiceClient;
import feign.FeignException;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Plusieurs demandes de paiement en même temps pour une réservation : une seule vente, jamais de remboursement
@SpringBootTest
class ConcurrentPaymentTest {

    private static final int REQUESTS = 8;

    @Autowired
    private BookingService service;

    @Autowired
    private BookingRepository repository;

    @MockitoBean
    private PaymentClient paymentClient;

    @MockitoBean
    private SeatServiceClient seatClient;

    @RepeatedTest(5)
    void simultaneousPaymentsConfirmTheBookingOnce() throws Exception {
        Booking booking = repository.saveAndFlush(pendingBooking());
        when(paymentClient.charge(any())).thenReturn(new PaymentResult(PaymentOutcome.SUCCEEDED, "PAY-1", null));
        // Comme seat-service : deux confirmations en même temps de la même place, la seconde reçoit un 409
        AtomicBoolean confirming = new AtomicBoolean();
        FeignException.Conflict conflict = mock(FeignException.Conflict.class);
        when(seatClient.confirmSeat(any(), any())).thenAnswer(call -> {
            if (!confirming.compareAndSet(false, true)) {
                throw conflict;
            }
            Thread.sleep(100);
            confirming.set(false);
            return null;
        });

        List<Future<Booking>> answers = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(REQUESTS)) {
            for (int i = 0; i < REQUESTS; i++) {
                answers.add(pool.submit(() -> service.payBooking(booking.getId(), "client-1", false, "SUCCESS")));
            }
        }

        for (Future<Booking> answer : answers) {
            assertThat(answer.get().getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        }
        assertThat(repository.findById(booking.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        verify(seatClient, times(1)).confirmSeat(any(), any());
    }

    private static Booking pendingBooking() {
        Booking booking = new Booking();
        booking.setId(UUID.randomUUID());
        booking.setMatchId(1L);
        booking.setSeatId(10L);
        booking.setSeatLabel("Section A, rang A, place 12");
        booking.setSectionCode("A");
        booking.setCustomerId("client-1");
        booking.setAmount(new BigDecimal("150.00"));
        booking.setCurrency("MAD");
        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        booking.setLockExpiresAt(LocalDateTime.now().plusMinutes(5));
        return booking;
    }
}
