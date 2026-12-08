package org.example.equipmentlending.setup;

import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import java.util.Properties;

/** Connect and authenticate only. Never sends a message. */
public final class EmailConnectionCheck {
    private EmailConnectionCheck() {}
    public static void test(String address, String password) throws Exception {
        InternetAddress parsed = new InternetAddress(address, true);
        parsed.validate();
        if (!address.equals(parsed.getAddress()) || !address.contains("@") || password == null || password.length()!=16)
            throw new IllegalArgumentException("Enter a valid email address and a 16-character Google app password.");
        Properties p = new Properties();
        p.setProperty("mail.smtp.host", "smtp.gmail.com");
        p.setProperty("mail.smtp.port", "587");
        p.setProperty("mail.smtp.auth", "true");
        p.setProperty("mail.smtp.starttls.enable", "true");
        p.setProperty("mail.smtp.starttls.required", "true");
        p.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        p.setProperty("mail.smtp.connectiontimeout", "10000");
        p.setProperty("mail.smtp.timeout", "10000");
        p.setProperty("mail.smtp.writetimeout", "10000");
        try (Transport t = Session.getInstance(p).getTransport("smtp")) {
            t.connect("smtp.gmail.com", 587, address, password);
        }
    }
    public static String describe(Throwable failure) {
        for(Throwable t=failure;t!=null;t=t.getCause()) {
            if(t instanceof AuthenticationFailedException) return "Gmail rejected the email address or app password. No changes were saved.";
            if(t instanceof IllegalArgumentException || t instanceof jakarta.mail.internet.AddressException)
                return "Enter a valid email address and a 16-character Google app password.";
        }
        return "Unable to verify or save email settings. Check your connection and try again.";
    }
}
