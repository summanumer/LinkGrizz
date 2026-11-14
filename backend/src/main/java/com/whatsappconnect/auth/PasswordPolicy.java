package com.whatsappconnect.auth;
import java.nio.charset.StandardCharsets;
/** Shared existing password policy; no new complexity rules. */
public final class PasswordPolicy {
    private PasswordPolicy() {}
    public static void validate(String password) {
        if(password==null||password.length()<8||password.getBytes(StandardCharsets.UTF_8).length>72)
            throw new SignupService.InvalidPassword();
    }
}
