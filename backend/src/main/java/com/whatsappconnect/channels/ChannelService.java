package com.whatsappconnect.channels;

import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import com.whatsappconnect.database.*;
import com.whatsappconnect.integrations.meta.*;

@Service @Profile("database")
public class ChannelService {
    private final AccountTransactions accounts;
    private final ChannelRepository repository;
    private final MetaAppService apps;
    private final CredentialCipher cipher;
    private final MetaConfiguration.Settings settings;
    public ChannelService(AccountTransactions accounts,ChannelRepository repository,MetaAppService apps,CredentialCipher cipher,MetaConfiguration.Settings settings) {
        this.accounts=accounts;this.repository=repository;this.apps=apps;this.cipher=cipher;this.settings=settings;
    }
    public record Listing(List<ChannelRepository.Channel> channels,boolean canManage,boolean providerConfigured,String graphVersion,
                          boolean embeddedSignupEnabled,boolean webhookSupported) {}
    private record State(UUID account,ChannelRepository.Channel row,ChannelRepository.Credential credential,MetaAppService.Access app) {}
    public Listing list(UUID user) {
        return accounts.withAccount(user,AccountRole.VIEWER,s->new Listing(repository.list(s),
            s.context().role().ordinal()>=AccountRole.ADMIN.ordinal(),apps.configured(s),settings.version(),false,true));
    }
    private State state(UUID user,UUID id,long revision) {
        return accounts.withAccount(user,AccountRole.ADMIN,s->{
            var row=repository.find(s,id);repository.checkRevision(row,revision);
            return new State(s.context().accountId(),row,repository.credential(s,id),apps.access(s));
        });
    }
    private void sameWorkspace(UUID user,State state,java.util.function.Consumer<AccountTransactions.AccountScope> action) {
        accounts.withAccount(user,AccountRole.ADMIN,s->{
            if(!s.context().accountId().equals(state.account()))throw new ChannelFailure(404,"Channel not found.");
            apps.assertCurrent(s,state.app());
            action.accept(s);return null;
        });
    }
    public ChannelRepository.Channel create(UUID user,String name,String phone,String waba,String token) {
        var prepared=accounts.withAccount(user,AccountRole.ADMIN,s->Map.entry(s.context().accountId(),apps.access(s)));
        UUID account=prepared.getKey();var access=prepared.getValue();
        var inspected=access.client().inspect(token,phone,waba);UUID id=UUID.randomUUID();
        String encrypted=cipher.encrypt(account,id,token);
        return accounts.withAccount(user,AccountRole.ADMIN,s->{
            if(!account.equals(s.context().accountId()))throw new ChannelFailure(409,"Workspace membership changed. Reload and try again.");
            apps.assertCurrent(s,access);
            repository.create(s,id,name.strip(),encrypted,phone,waba,access.appId(),inspected);return repository.find(s,id);
        });
    }
    public ChannelRepository.Channel patch(UUID user,UUID id,long revision,String name,String token) {
        if(token==null) {
            return accounts.withAccount(user,AccountRole.ADMIN,s->{
                repository.checkRevision(repository.find(s,id),revision);repository.rename(s,id,revision,name.strip());return repository.find(s,id);
            });
        }
        State state=state(user,id,revision);var meta=state.app().client();
        var result=meta.inspect(token,state.credential().phone(),state.credential().waba());
        String encrypted=cipher.encrypt(state.account(),id,token);
        sameWorkspace(user,state,s->{
            repository.health(s,id,revision,result,null,false,false);
            s.jdbc().update("UPDATE public.channels SET name=? WHERE account_id=? AND id=?",name.strip(),state.account(),id);
            repository.replace(s,id,encrypted,state.app().appId());
        });
        return current(user,id);
    }
    public ChannelRepository.Channel inspect(UUID user,UUID id,long revision,String action,String pin) {
        State state=state(user,id,revision);var meta=state.app().client();
        if(!state.app().appId().equals(state.credential().appId()))throw new ChannelFailure(409,"Replace the token to bind this channel to the configured Meta app.");
        String token=cipher.decrypt(state.account(),id,state.credential().encryptedToken());
        MetaClient.Inspection result;
        try {result=meta.inspect(token,state.credential().phone(),state.credential().waba());}
        catch(ChannelFailure failure) {
            sameWorkspace(user,state,s->repository.health(s,id,revision,null,failure.getMessage(),failure.status()==400,false));
            throw failure;
        }
        // Mutations are explicit. No auto-registration or subscription while testing.
        if(action.equals("subscribe")){meta.subscribe(token,state.credential().waba());result=meta.inspect(token,state.credential().phone(),state.credential().waba());}
        if(action.equals("register"))meta.register(token,state.credential().phone(),pin);
        final var checked=result;
        sameWorkspace(user,state,s->{
            repository.health(s,id,revision,checked,null,false,action.equals("reconnect"));
            if(action.equals("register"))repository.registered(s,id);
        });
        return current(user,id);
    }
    public ChannelRepository.Channel disconnect(UUID user,UUID id,long revision) {
        return accounts.withAccount(user,AccountRole.ADMIN,s->{repository.checkRevision(repository.find(s,id),revision);repository.disable(s,id,revision);return repository.find(s,id);});
    }
    private ChannelRepository.Channel current(UUID user,UUID id) {
        return accounts.withAccount(user,AccountRole.ADMIN,s->repository.find(s,id));
    }
}
