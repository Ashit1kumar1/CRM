package com.example.otpaccount.notification;

public interface SmsSender {

    void send(String mobileNumber, String message);
}
