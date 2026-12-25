package com.tongtheanh.simplebank.support;

import com.tongtheanh.simplebank.email.EmailMessage;
import com.tongtheanh.simplebank.email.EmailSender;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Primary;

// Keeps emails in memory instead of sending them.
@Primary
@TestComponent
public class FakeEmailSender implements EmailSender {

    private final List<EmailMessage> sent = new CopyOnWriteArrayList<>();
    private final Set<String> broken = ConcurrentHashMap.newKeySet();

    @Override
    public void send(EmailMessage message) {
        if (broken.contains(message.to())) {
            throw new IllegalStateException("Email server is down");
        }
        sent.add(message);
    }

    public List<EmailMessage> sentTo(String email) {
        return sent.stream().filter(message -> message.to().equals(email)).toList();
    }

    public String lastTokenTo(String email) {
        return sentTo(email).getLast().text().replaceAll("(?s).*token=(\\S+).*", "$1");
    }

    public void breakFor(String email) {
        broken.add(email);
    }

    public void repairFor(String email) {
        broken.remove(email);
    }
}
