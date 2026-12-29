package com.stadiumrush.notification.model;

// FAILED emails are still retried automatically
public enum DeliveryStatus {
    PENDING, SENT, FAILED
}
