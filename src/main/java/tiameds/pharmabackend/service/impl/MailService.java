package tiameds.pharmabackend.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MailService {

    private static final String PRODUCT_NAME = "Tiameds Pharma";

    // Tells the recipient which module of the product the OTP came from.
    private static final String MODULE_NAME = "Pharma Module";

    private final JavaMailSender mailSender;

    public void sendOtp(String to,String otp){

        sendOtpMail(
                to,
                "Login",
                "Your login OTP is : " + otp);
    }

    public void sendVerificationOtp(String to,String otp){

        sendOtpMail(
                to,
                "Email Verification",
                "Your email verification OTP is : " + otp);
    }

    public void sendPasswordResetOtp(String to,String otp){

        sendOtpMail(
                to,
                "Password Reset",
                "Your password reset OTP is : " + otp
                        + "\n\nIf you did not request a password reset, ignore this email."
                        + " Your password will not change.");
    }

    /**
     * Subject: "Tiameds Pharma - Pharma Module OTP | <purpose>"
     */
    private void sendOtpMail(String to, String purpose, String body){

        SimpleMailMessage message =
                new SimpleMailMessage();

        message.setTo(to);
        message.setSubject(
                PRODUCT_NAME + " - " + MODULE_NAME + " OTP | " + purpose);
        message.setText(
                PRODUCT_NAME + " - " + MODULE_NAME + " OTP"
                        + "\nPurpose: " + purpose
                        + "\n\n" + body
                        + "\nValid for 5 minutes"
                        + "\n\nDo not share this OTP with anyone."
                        + "\n\n- " + PRODUCT_NAME);

        mailSender.send(message);
    }
}
