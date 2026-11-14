package com.whatsappconnect.auth;

import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.*;

@Configuration(proxyBeanMethods=false)
@Profile("database")
public class AuthConfiguration {
    @Bean RecoveryMail recoveryMail(org.springframework.core.env.Environment environment) {
        boolean enabled=environment.matchesProfiles("local","test");
        return new LocalRecoveryMail(java.nio.file.Path.of(environment.getProperty("wc.mail.directory",environment.getProperty("WC_MAIL_DIRECTORY","local-data/mail"))),enabled);
    }
    @Bean RecoveryService recoveryService(@Qualifier("authDataSource") DataSource source,PasswordEncoder encoder,
            RecoveryMail mail,org.springframework.core.env.Environment environment) {
        return new RecoveryService(source,encoder,mail,environment.getProperty("wc.auth.frontend-origin","http://127.0.0.1:3001"));
    }
    @Bean PasswordEncoder passwordEncoder() {
        return new DelegatingPasswordEncoder("bcrypt",Map.of("bcrypt",new BCryptPasswordEncoder(12)));
    }
    @Bean SignupRepository signupRepository(@Qualifier("authDataSource") DataSource source) {
        return new SignupRepository(source);
    }
    @Bean SignupService signupService(@Qualifier("authDataSource") DataSource source,
                                     SignupRepository repository,PasswordEncoder encoder) {
        return new SignupService(source,repository,encoder);
    }
}
