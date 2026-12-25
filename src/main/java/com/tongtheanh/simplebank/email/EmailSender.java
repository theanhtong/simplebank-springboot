package com.tongtheanh.simplebank.email;

// The rest of the app only knows this interface, not the email provider.
public interface EmailSender {

    // Throws an exception when the email could not be sent, so the worker can try again.
    void send(EmailMessage message);
}
