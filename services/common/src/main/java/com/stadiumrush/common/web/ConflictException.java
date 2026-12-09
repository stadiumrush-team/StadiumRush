package com.stadiumrush.common.web;

/** A business rule refused the operation, for example a seat that is already locked. Mapped to 409. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
