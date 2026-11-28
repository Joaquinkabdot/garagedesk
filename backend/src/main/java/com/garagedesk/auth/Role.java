package com.garagedesk.auth;

/**
 * ADMIN manages everything; RECEPTION books appointments, invoices and receives stock;
 * MECHANIC works the floor (reads the schedule, moves jobs through their statuses).
 */
public enum Role {
    ADMIN,
    RECEPTION,
    MECHANIC
}
