package com.stadiumrush.ticket.web;

import com.stadiumrush.ticket.domain.TicketExceptions.BookingNotConfirmedException;
import com.stadiumrush.ticket.domain.TicketExceptions.BookingServiceUnavailableException;
import com.stadiumrush.ticket.domain.TicketExceptions.TicketAccessDeniedException;
import com.stadiumrush.ticket.domain.TicketExceptions.TicketAlreadyUsedException;
import com.stadiumrush.ticket.domain.TicketExceptions.TicketNotFoundException;
import com.stadiumrush.ticket.domain.TicketExceptions.WrongMatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(TicketNotFoundException.class)
    public ProblemDetail handleNotFound(TicketNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(TicketAlreadyUsedException.class)
    public ProblemDetail handleAlreadyUsed(TicketAlreadyUsedException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(WrongMatchException.class)
    public ProblemDetail handleWrongMatch(WrongMatchException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(BookingNotConfirmedException.class)
    public ProblemDetail handleNotConfirmed(BookingNotConfirmedException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(BookingServiceUnavailableException.class)
    public ProblemDetail handleBookingUnavailable(BookingServiceUnavailableException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    @ExceptionHandler(TicketAccessDeniedException.class)
    public ProblemDetail handleAccessDenied(TicketAccessDeniedException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleBadRequest(IllegalArgumentException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Données du billet invalides");
    }
}
