package org.example.notes.model;

/** The database could not be locked in time; the caller may retry later. */
public class ServiceBusyException extends RuntimeException {
    public ServiceBusyException(String message, Throwable cause) {
        super(message, cause);
    }
}
