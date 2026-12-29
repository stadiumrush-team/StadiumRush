package com.stadiumrush.notification.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {
    private final JavaMailSender mail;
    private final String sender;
    private final String siteUrl;

    public EmailService(JavaMailSender mail, @Value("${notification.mail-from}") String sender,
                        @Value("${notification.site-url:http://localhost:4200}") String siteUrl) {
        this.mail = mail;
        this.sender = sender;
        this.siteUrl = siteUrl;
    }

    public void sendConfirmation(String recipient, String ticketNumber) {
        SimpleMailMessage email = new SimpleMailMessage();
        email.setFrom(sender);
        email.setTo(recipient);
        email.setSubject("Votre billet StadiumRush");
        email.setText("Votre billet est confirmé. Numéro : " + ticketNumber
                + "\n\nRetrouvez-le avec son QR code dans votre espace : " + siteUrl + "/mes-billets"
                + "\nPrésentez-le à l'entrée du stade.");
        mail.send(email);
    }
}
