package com.whatsappconnect.auth;
/** Delivery boundary. Local capture is deliberately not real email delivery. */
public interface RecoveryMail {
    void checkAvailable();
    void send(String recipient,String subject,String link);
}
