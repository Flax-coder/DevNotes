package io.github.flaxcoder.devnotes.services;

public interface EmailService {
    void sendSimpleEmail(String to, String subject, String text);
}
