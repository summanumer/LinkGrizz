package com.whatsappconnect.flows;

import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import com.whatsappconnect.database.*;

@Service @Profile("database")
public class FlowService {
    private final AccountTransactions accounts;private final FlowRepository repository;
    public FlowService(AccountTransactions accounts,FlowRepository repository){this.accounts=accounts;this.repository=repository;}
    public record Listing(List<FlowRepository.Summary> flows,boolean canManage,boolean hasMore) {}
    public Listing list(UUID user){return accounts.withAccount(user,AccountRole.VIEWER,s->{var rows=repository.list(s);return new Listing(rows.stream().limit(200).toList(),s.context().role().ordinal()>=AccountRole.AGENT.ordinal(),rows.size()>200);});}
    public FlowRepository.Draft get(UUID user,UUID id){return accounts.withAccount(user,AccountRole.VIEWER,s->repository.find(s,id,false));}
    public FlowRepository.Draft create(UUID user,String name,List<UUID> channels){return accounts.withAccount(user,AccountRole.AGENT,s->{repository.validateChannels(s,channels,false);UUID id=repository.create(s,name.strip(),channels);return repository.find(s,id,false);});}
    public FlowRepository.Draft save(UUID user,UUID id,FlowController.Update input){return accounts.withAccount(user,AccountRole.AGENT,s->{
        var current=repository.find(s,id,true);revision(current,input.expectedRevision());
        if(!current.status().equals("draft"))throw new FlowFailure(409,"Pause this bot before editing it.");
        var channels=input.channelIds()==null?current.channelIds():input.channelIds();repository.validateChannels(s,channels,false);
        if(input.nodes()==null&&input.messages()==null)throw FlowGraph.invalid("Provide the bot graph.");
        if(input.nodes()!=null&&input.messages()!=null)throw FlowGraph.invalid("Provide nodes or the legacy message list, not both.");
        var nodes=input.nodes()!=null?input.nodes():FlowRepository.linear(input.messages());FlowGraph.draft(nodes);repository.save(s,id,input,nodes,channels);return repository.find(s,id,false);
    });}
    public FlowRepository.Draft status(UUID user,UUID id,long revision,boolean active){return accounts.withAccount(user,AccountRole.AGENT,s->{var current=repository.findOpen(s,id,true);revision(current,revision);
        if(active){repository.validateChannels(s,current.channelIds(),true);FlowGraph.steps(current.nodes());
            FlowActivation.validate(s,current.nodes());
            if(current.triggerType().equals("manual"))throw FlowGraph.invalid("Choose a keyword or first-message trigger before activation.");if(current.triggerType().equals("keyword")&&current.keywords().isEmpty())throw FlowGraph.invalid("Add at least one keyword before activation.");}
        if(current.status().equals("active")==active)throw new FlowFailure(409,active?"This bot is already active.":"This bot is already inactive.");
        repository.status(s,id,active);return repository.find(s,id,false);});}
    private void revision(FlowRepository.Draft current,long expected){if(current.revision()!=expected)throw new FlowFailure(409,"This bot changed. Reload it before saving again.");}
}
