package com.stadiumrush.booking.web;

import com.stadiumrush.booking.domain.BookingExceptions.BookingAccessDeniedException;
import com.stadiumrush.booking.domain.BookingExceptions.BookingConflictException;
import com.stadiumrush.booking.domain.BookingExceptions.BookingNotFoundException;
import com.stadiumrush.booking.domain.BookingExceptions.ExternalServiceUnavailableException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler({BookingNotFoundException.class, IllegalArgumentException.class})
    public ProblemDetail notFound(RuntimeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(BookingAccessDeniedException.class)
    public ProblemDetail forbidden(BookingAccessDeniedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler({BookingConflictException.class, IllegalStateException.class})
    public ProblemDetail conflict(RuntimeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ProblemDetail concurrentUpdate(ObjectOptimisticLockingFailureException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "La réservation a été modifiée simultanément, veuillez rafraîchir");
    }

    @ExceptionHandler(ExternalServiceUnavailableException.class)
    public ProblemDetail serviceUnavailable(ExternalServiceUnavailableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }
}
