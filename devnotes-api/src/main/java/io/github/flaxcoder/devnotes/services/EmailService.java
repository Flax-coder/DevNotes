package io.github.flaxcoder.devnotes.services;

public interface EmailService {
    void sendSimpleEmail(String to, String subject, String text);

    /** Email con versione HTML (link cliccabili, pulsanti) e versione testo per chi non legge l'HTML. */
    void sendHtmlEmail(String to, String subject, String text, String html);
}
