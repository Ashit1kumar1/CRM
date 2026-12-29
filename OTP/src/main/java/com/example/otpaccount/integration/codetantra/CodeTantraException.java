package com.example.otpaccount.integration.codetantra;

/** CodeTantra could not be reached or returned an error or an unexpected response. */
public class CodeTantraException extends RuntimeException {

    public CodeTantraException(String message) {
        super(message);
    }

    public CodeTantraException(String message, Throwable cause) {
        super(message, cause);
    }
}
