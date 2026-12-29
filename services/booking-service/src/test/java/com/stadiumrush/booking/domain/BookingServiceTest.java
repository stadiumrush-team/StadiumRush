package com.stadiumrush.booking.domain;

import com.stadiumrush.booking.client.MatchServiceClient;
import com.stadiumrush.booking.client.MatchServiceClient.MatchSummaryResponse;
import com.stadiumrush.booking.client.MatchServiceClient.SectionPriceResponse;
import com.stadiumrush.booking.client.PaymentClient;
import com.stadiumrush.booking.client.PaymentClient.PaymentOutcome;
import com.stadiumrush.booking.client.PaymentClient.PaymentResult;
import com.stadiumrush.booking.client.SeatServiceClient;
import com.stadiumrush.booking.client.SeatServiceClient.LockSeatRequest;
import com.stadiumrush.booking.client.SeatServiceClient.ReservationRequest;
import com.stadiumrush.booking.client.SeatServiceClient.SeatDetailResponse;
import com.stadiumrush.booking.domain.BookingExceptions.BookingAccessDeniedException;
import com.stadiumrush.booking.domain.BookingExceptions.BookingConflictException;
import com.stadiumrush.booking.domain.BookingExceptions.BookingNotFoundException;
import com.stadiumrush.booking.domain.BookingExceptions.ExternalServiceUnavailableException;
import com.stadiumrush.booking.messaging.BookingEventPublisher;
import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.support.TransactionOperations;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BookingServiceTest {

    private BookingRepository repository;
    private SeatServiceClient seatClient;
    private MatchServiceClient matchClient;
    private PaymentClient paymentClient;
    private BookingEventPublisher publisher;
    private BookingService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        repository = mock(BookingRepository.class);
        seatClient = mock(SeatServiceClient.class);
        matchClient = mock(MatchServiceClient.class);
        paymentClient = mock(PaymentClient.class);
        publisher = mock(BookingEventPublisher.class);

        ObjectProvider<BookingEventPublisher> provider = mock(ObjectProvider.class);
        org.mockito.Mockito.doAnswer(inv -> {
            java.util.function.Consumer<BookingEventPublisher> consumer = inv.getArgument(0);
            consumer.accept(publisher);
            return null;
        }).when(provider).ifAvailable(any());

        when(repository.saveAndFlush(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        service = new BookingService(repository, seatClient, matchClient, paymentClient, provider,
                TransactionOperations.withoutTransaction());
    }

    private void stubOpenMatchAndPrice(Long matchId, String sectionCode, BigDecimal price, String currency) {
        when(matchClient.getMatch(matchId)).thenReturn(new MatchSummaryResponse(
                matchId, "PSG", "OM", LocalDateTime.now().plusDays(10),
                "Parc des Princes", "Paris", "SALES_OPEN",
                LocalDateTime.now().minusHours(1), LocalDateTime.now().plusDays(5)));
        when(matchClient.getPrices(matchId)).thenReturn(List.of(
                new SectionPriceResponse(sectionCode, "Tribune", price, currency)));
    }

    private SeatDetailResponse seatDetail(Long seatId, Long matchId, String section, UUID resId, LocalDateTime expiresAt) {
        return new SeatDetailResponse(seatId, matchId, section, "A", 12,
                "Section " + section + ", rang A, place 12",
                resId == null ? "AVAILABLE" : "LOCKED", resId, expiresAt);
    }

    private FeignException.Conflict feignConflict() {
        Request req = Request.create(Request.HttpMethod.POST, "/internal/seats/10/lock",
                Map.of(), new byte[0], StandardCharsets.UTF_8, new RequestTemplate());
        return new FeignException.Conflict("Conflict", req, new byte[0], Map.of());
    }

    private Booking pendingBooking(String customerId, LocalDateTime expiresAt) {
        Booking b = new Booking();
        b.setId(UUID.randomUUID());
        b.setMatchId(1L);
        b.setSeatId(10L);
        b.setSeatLabel("Section A, rang A, place 12");
        b.setSectionCode("A");
        b.setCustomerId(customerId);
        b.setAmount(new BigDecimal("35.00"));
        b.setCurrency("EUR");
        b.setStatus(BookingStatus.PENDING_PAYMENT);
        b.setLockExpiresAt(expiresAt);
        when(repository.findById(b.getId())).thenReturn(Optional.of(b));
        when(repository.findByIdForUpdate(b.getId())).thenReturn(Optional.of(b));
        return b;
    }

    @Test
    void createBookingLocksSeatAndStoresServerPrice() {
        stubOpenMatchAndPrice(1L, "A", new BigDecimal("49.90"), "MAD");
        when(seatClient.getSeat(10L)).thenReturn(seatDetail(10L, 1L, "A", null, null));
        LocalDateTime expires = LocalDateTime.now().plusMinutes(5);
        when(seatClient.lockSeat(eq(10L), any(LockSeatRequest.class))).thenAnswer(inv -> {
            LockSeatRequest req = inv.getArgument(1);
            return seatDetail(10L, 1L, "A", req.reservationId(), expires);
        });

        Booking created = service.createBooking(1L, 10L, "client-1", "key-1");

        assertThat(created.getStatus()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(created.getAmount()).isEqualByComparingTo("49.90");
        assertThat(created.getCurrency()).isEqualTo("MAD");
        assertThat(created.getLockExpiresAt()).isEqualTo(expires);
        assertThat(created.getId()).isNotNull();
        verify(seatClient).lockSeat(eq(10L), any(LockSeatRequest.class));
    }

    @Test
    void createBookingIsIdempotentByKey() {
        Booking existing = pendingBooking("client-1", LocalDateTime.now().plusMinutes(4));
        when(repository.findByIdempotencyKey("idem-1")).thenReturn(Optional.of(existing));

        Booking result = service.createBooking(1L, 10L, "client-1", "idem-1");

        assertThat(result.getId()).isEqualTo(existing.getId());
        verify(seatClient, never()).lockSeat(any(), any());
    }

    @Test
    void createBookingRefusesIdempotencyKeyUsedByAnotherUser() {
        Booking existing = pendingBooking("client-1", LocalDateTime.now().plusMinutes(4));
        when(repository.findByIdempotencyKey("idem-1")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.createBooking(1L, 10L, "client-2", "idem-1"))
                .isInstanceOf(BookingConflictException.class);
    }

    @Test
    void createBookingRefusesWhenSalesClosed() {
        when(matchClient.getMatch(1L)).thenReturn(new MatchSummaryResponse(
                1L, "PSG", "OM", LocalDateTime.now().plusDays(10),
                "Parc des Princes", "Paris", "SALES_CLOSED", null, null));

        assertThatThrownBy(() -> service.createBooking(1L, 10L, "client-1", null))
                .isInstanceOf(BookingConflictException.class)
                .hasMessageContaining("ventes ne sont pas ouvertes");
        verify(seatClient, never()).lockSeat(any(), any());
    }

    @Test
    void createBookingRefusesWhenSeatBelongsToDifferentMatch() {
        stubOpenMatchAndPrice(1L, "A", new BigDecimal("35.00"), "EUR");
        when(seatClient.getSeat(10L)).thenReturn(seatDetail(10L, 99L, "A", null, null));

        assertThatThrownBy(() -> service.createBooking(1L, 10L, "client-1", null))
                .isInstanceOf(BookingNotFoundException.class);
        verify(seatClient, never()).lockSeat(any(), any());
    }

    @Test
    void createBookingTranslatesSeatConflictToBookingConflict() {
        stubOpenMatchAndPrice(1L, "A", new BigDecimal("35.00"), "EUR");
        when(seatClient.getSeat(10L)).thenReturn(seatDetail(10L, 1L, "A", null, null));
        when(seatClient.lockSeat(eq(10L), any(LockSeatRequest.class))).thenThrow(feignConflict());

        assertThatThrownBy(() -> service.createBooking(1L, 10L, "client-1", null))
                .isInstanceOf(BookingConflictException.class)
                .hasMessageContaining("vient d'être prise");
    }

    @Test
    void createBookingCompensatesSeatLockWhenSaveFails() {
        stubOpenMatchAndPrice(1L, "A", new BigDecimal("35.00"), "EUR");
        when(seatClient.getSeat(10L)).thenReturn(seatDetail(10L, 1L, "A", null, null));
        when(seatClient.lockSeat(eq(10L), any(LockSeatRequest.class))).thenAnswer(inv -> {
            LockSeatRequest req = inv.getArgument(1);
            return seatDetail(10L, 1L, "A", req.reservationId(), LocalDateTime.now().plusMinutes(5));
        });
        when(repository.saveAndFlush(any(Booking.class))).thenThrow(new RuntimeException("DB down"));

        assertThatThrownBy(() -> service.createBooking(1L, 10L, "client-1", null))
                .isInstanceOf(RuntimeException.class);
        verify(seatClient).releaseSeat(eq(10L), any(ReservationRequest.class));
    }

    @Test
    void payBookingConfirmsAndPublishesEvent() {
        Booking booking = pendingBooking("client-1", LocalDateTime.now().plusMinutes(4));
        when(paymentClient.charge(any())).thenReturn(new PaymentResult(PaymentOutcome.SUCCEEDED, "PAY-123", "OK"));

        Booking confirmed = service.payBooking(booking.getId(), "client-1", false, "SUCCESS");

        assertThat(confirmed.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(confirmed.getPaymentReference()).isEqualTo("PAY-123");
        verify(seatClient).confirmSeat(eq(10L), eq(new ReservationRequest(booking.getId())));
        verify(publisher).bookingConfirmed(confirmed);
    }

    @Test
    void payBookingIsIdempotentWhenAlreadyConfirmed() {
        Booking booking = pendingBooking("client-1", LocalDateTime.now().plusMinutes(4));
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setPaymentReference("PAY-123");

        Booking result = service.payBooking(booking.getId(), "client-1", false, "SUCCESS");

        assertThat(result.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        verify(paymentClient, never()).charge(any());
    }

    @Test
    void payBookingReleasesSeatImmediatelyWhenRefused() {
        Booking booking = pendingBooking("client-1", LocalDateTime.now().plusMinutes(4));
        when(paymentClient.charge(any())).thenReturn(new PaymentResult(PaymentOutcome.REFUSED, "PAY-ERR", "Fonds insuffisants"));

        Booking failed = service.payBooking(booking.getId(), "client-1", false, "REFUSED");

        assertThat(failed.getStatus()).isEqualTo(BookingStatus.PAYMENT_FAILED);
        assertThat(failed.getFailureReason()).isEqualTo("Fonds insuffisants");
        verify(seatClient).releaseSeat(eq(10L), eq(new ReservationRequest(booking.getId())));
        verify(publisher).bookingCancelled(failed, "Fonds insuffisants");
    }

    @Test
    void payBookingKeepsPendingWhenPaymentUnavailable() {
        Booking booking = pendingBooking("client-1", LocalDateTime.now().plusMinutes(4));
        when(paymentClient.charge(any())).thenReturn(new PaymentResult(PaymentOutcome.UNAVAILABLE, null, "Timeout"));

        assertThatThrownBy(() -> service.payBooking(booking.getId(), "client-1", false, "FAILURE"))
                .isInstanceOf(ExternalServiceUnavailableException.class);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        verify(seatClient, never()).releaseSeat(any(), any());
    }

    @Test
    void payBookingExpiresWhenLockElapsed() {
        Booking booking = pendingBooking("client-1", LocalDateTime.now().minusSeconds(5));

        assertThatThrownBy(() -> service.payBooking(booking.getId(), "client-1", false, "SUCCESS"))
                .isInstanceOf(BookingConflictException.class);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.EXPIRED);
        verify(paymentClient, never()).charge(any());
        verify(seatClient).releaseSeat(eq(10L), eq(new ReservationRequest(booking.getId())));
    }

    @Test
    void confirmAfterPaymentRequestsRefundWhenSeatConfirmReturns409() {
        Booking booking = pendingBooking("client-1", LocalDateTime.now().plusMinutes(1));
        when(seatClient.confirmSeat(eq(10L), any())).thenThrow(feignConflict());

        Booking result = service.confirmAfterPayment(booking.getId(), "PAY-LATE");

        assertThat(result.getStatus()).isEqualTo(BookingStatus.REFUND_REQUIRED);
        assertThat(result.getPaymentReference()).isEqualTo("PAY-LATE");
        verify(publisher).refundRequested(eq(result), any());
        verify(publisher, never()).bookingConfirmed(any());
    }

    @Test
    void confirmAfterPaymentRequestsRefundWhenLocalLockExpired() {
        Booking booking = pendingBooking("client-1", LocalDateTime.now().minusSeconds(2));

        Booking result = service.confirmAfterPayment(booking.getId(), "PAY-LATE-2");

        assertThat(result.getStatus()).isEqualTo(BookingStatus.REFUND_REQUIRED);
        verify(seatClient, never()).confirmSeat(any(), any());
        verify(publisher).refundRequested(eq(result), any());
    }

    @Test
    void paymentEventConfirmsOnlyWithTheBookingAmount() {
        Booking booking = pendingBooking("client-1", LocalDateTime.now().plusMinutes(4));

        assertThatThrownBy(() -> service.confirmAfterPaymentEvent(
                booking.getId(), "PAY-1", new BigDecimal("0.01"), booking.getCurrency()))
                .isInstanceOf(BookingConflictException.class);
        assertThatThrownBy(() -> service.confirmAfterPaymentEvent(
                booking.getId(), "PAY-1", booking.getAmount(), "XXX"))
                .isInstanceOf(BookingConflictException.class);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        verify(seatClient, never()).confirmSeat(any(), any());

        Booking confirmed = service.confirmAfterPaymentEvent(
                booking.getId(), "PAY-1", booking.getAmount(), booking.getCurrency());
        assertThat(confirmed.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void handlePaymentFailureDoesNotOverwriteConfirmedBooking() {
        Booking booking = pendingBooking("client-1", LocalDateTime.now().plusMinutes(4));
        booking.setStatus(BookingStatus.CONFIRMED);

        Booking result = service.handlePaymentFailure(booking.getId(), "PAY-X", "Late failure");

        assertThat(result.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        verify(seatClient, never()).releaseSeat(any(), any());
    }

    @Test
    void cancelBookingReleasesSeatAndPublishesEvent() {
        Booking booking = pendingBooking("client-1", LocalDateTime.now().plusMinutes(4));

        Booking cancelled = service.cancelBooking(booking.getId(), "client-1", false);

        assertThat(cancelled.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        verify(seatClient).releaseSeat(eq(10L), eq(new ReservationRequest(booking.getId())));
        verify(publisher).bookingCancelled(eq(cancelled), any());
    }

    @Test
    void getBookingDeniesAccessToAnotherCustomer() {
        Booking booking = pendingBooking("client-1", LocalDateTime.now().plusMinutes(4));

        assertThatThrownBy(() -> service.getBooking(booking.getId(), "client-2", false))
                .isInstanceOf(BookingAccessDeniedException.class);
        assertThat(service.getBooking(booking.getId(), "admin-1", true)).isSameAs(booking);
    }

    @Test
    void markExpiredFromSeatEventIgnoresAlreadyConfirmedBooking() {
        Booking booking = pendingBooking("client-1", LocalDateTime.now().plusMinutes(4));
        booking.setStatus(BookingStatus.CONFIRMED);

        boolean changed = service.markExpiredFromSeatEvent(booking.getId());

        assertThat(changed).isFalse();
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }
}
