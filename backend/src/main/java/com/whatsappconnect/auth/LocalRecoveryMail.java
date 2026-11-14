package com.whatsappconnect.auth;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.UUID;
/** Private ignored local files only; no HTTP mailbox or token logging. */
public final class LocalRecoveryMail implements RecoveryMail {
    private final Path directory;
    private final boolean enabled;
    public LocalRecoveryMail(Path directory,boolean enabled){this.directory=directory;this.enabled=enabled;}
    @Override public void checkAvailable(){if(!enabled)throw new RecoveryService.MailUnavailable();}
    @Override public void send(String recipient,String subject,String link) {
        checkAvailable();
        if(recipient.contains("\r")||recipient.contains("\n"))throw new RecoveryService.InvalidLink();
        try {
            Files.createDirectories(directory);
            Files.writeString(directory.resolve(UUID.randomUUID()+".eml"),
                "To: "+recipient+"\nSubject: "+subject+"\n\n"+link+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
        }catch(IOException e){throw new RecoveryService.MailUnavailable();}
    }
}
