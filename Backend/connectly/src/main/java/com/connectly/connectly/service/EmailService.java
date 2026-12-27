
package com.connectly.connectly.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String senderEmail;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    // Send OTP verification email
    public void sendOtpEmail(String email, String otp) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(senderEmail);
        message.setTo(email);
        message.setSubject("Connectly - Email Verification OTP");

        message.setText(
                "Welcome to Connectly!\n\n" +
                "Your email verification OTP is: " + otp + "\n\n" +
                "This OTP is valid for 5 minutes.\n" +
                "Do not share this OTP with anyone.\n\n" +
                "Thank you,\nConnectly Team"
        );

        try {
            System.out.println("========== EMAIL DEBUG ==========");
            System.out.println("Sender configured: " +
                    (senderEmail != null && !senderEmail.isBlank()));
            System.out.println("Recipient configured: " +
                    (email != null && !email.isBlank()));

            mailSender.send(message);

            System.out.println("OTP EMAIL SENT TO SMTP SUCCESSFULLY");

        } catch (MailException e) {

            System.err.println("========== EMAIL SENDING FAILED ==========");
            e.printStackTrace();

            throw e;
        }
    }

    public void sendPasswordResetOtp(String email, String otp) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(senderEmail);
        message.setTo(email);
        message.setSubject("Connectly - Password Reset OTP");
        message.setText("Your password reset OTP is: " + otp
                + "\n\nIt is valid for 5 minutes. If you did not request it, ignore this email.");
        mailSender.send(message);
    }

    // Send new device login alert
    public void sendNewDeviceLoginAlert(String email) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(senderEmail);
        message.setTo(email);

        message.setSubject(
                "Connectly - New Device Login Attempt"
        );

        message.setText(
                "Hello,\n\n" +
                "Someone attempted to log in to your Connectly account " +
                "from a different device.\n\n" +
                "Your existing registered device is still active. " +
                "The new device login has been blocked.\n\n" +
                "If this was not you, please secure your account.\n\n" +
                "Connectly Security Team"
        );

        mailSender.send(message);
    }

    // Generic email sending
    public void sendEmail(
            String to,
            String subject,
            String text) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(senderEmail);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);

        mailSender.send(message);
    }
}
