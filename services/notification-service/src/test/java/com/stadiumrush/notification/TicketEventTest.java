package com.stadiumrush.notification;

import com.stadiumrush.notification.messaging.TicketEventListener;
import com.stadiumrush.notification.messaging.TicketPublisher;
import com.stadiumrush.notification.model.TicketIssued;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

class TicketEventTest {
    private final TicketPublisher publisher = mock(TicketPublisher.class);
    private final TicketEventListener listener = new TicketEventListener(publisher);

    @Test
    void usesTheBuyerAndTicketCodeFromTicketService() {
        listener.receive("""
                {"ticketId":"a","customerId":"buyer","ticketCode":"SR-001",
                 "reservationId":"b","email":"untrusted@example.test"}
                """);
        verify(publisher).publish(new TicketIssued("buyer", "SR-001"));
    }

    @Test
    void rejectsMissingBuyerAndMissingCode() {
        listener.receive("{\"ticketCode\":\"SR-001\"}");
        listener.receive("{\"customerId\":\"buyer\"}");
        verifyNoInteractions(publisher);
    }
}
