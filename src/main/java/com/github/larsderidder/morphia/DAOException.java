package com.github.larsderidder.morphia;

/**
 * Exception thrown by DAO operations.
 */
public class DAOException extends Exception {

    public DAOException(String message) {
        super(message);
    }

    public DAOException(String message, Throwable cause) {
        super(message, cause);
    }
}
