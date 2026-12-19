package com.whatsappconnect.flows;

import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Repository;
import com.whatsappconnect.database.AccountTransactions.AccountScope;
import tools.jackson.databind.json.JsonMapper;

@Repository @org.springframework.context.annotation.Profile("database")
public class FlowRepository {
    private final com.whatsappconnect.flows.http.HttpConfigVault vault;
    public FlowRepository(com.whatsappconnect.flows.http.HttpConfigVault vault){this.vault=vault;}
    private final JsonMapper json=JsonMapper.builder().build();
    public record Summary(UUID id,String name,String description,String status,String triggerType,long revision,Instant updatedAt,List<UUID> channelIds,int stepCount,String lastDeliveryStatus,String lastDeliveryError) {}
    public record Draft(UUID id,String name,String description,String status,String triggerType,List<String> keywords,List<String> messages,long revision,Instant updatedAt,List<UUID> channelIds,List<FlowGraph.Node> nodes,String matchMode) {}
    public List<UUID> channels(AccountScope s,UUID id){return s.jdbc().queryForList("SELECT channel_id FROM public.flow_channels WHERE account_id=? AND flow_id=? ORDER BY channel_id",UUID.class,s.context().accountId(),id);}
    public List<Summary> list(AccountScope s){return s.jdbc().query("""
        SELECT f.*, (SELECT count(*) FROM public.flow_nodes n WHERE n.flow_id=f.id AND n.node_type IN ('send_message','send_media','send_link_button','ask_question','ask_buttons','http_request')) AS step_count,
          d.status AS delivery_status,d.last_error AS delivery_error
        FROM public.flows f LEFT JOIN LATERAL (SELECT status,last_error FROM public.bot_deliveries d WHERE d.account_id=f.account_id AND d.flow_id=f.id ORDER BY created_at DESC,id DESC LIMIT 1) d ON true
        WHERE f.account_id=? ORDER BY f.updated_at DESC,f.id LIMIT 201
        """,(r,n)->new Summary(r.getObject("id",UUID.class),r.getString("name"),r.getString("description"),r.getString("status"),r.getString("trigger_type"),r.getLong("revision"),r.getTimestamp("updated_at").toInstant(),channels(s,r.getObject("id",UUID.class)),r.getInt("step_count"),r.getString("delivery_status"),r.getString("delivery_error")),s.context().accountId());}
    public Draft find(AccountScope s,UUID id,boolean lock) {return find(s,id,lock,true);}
    public Draft findOpen(AccountScope s,UUID id,boolean lock) {return find(s,id,lock,false);}
    private Draft find(AccountScope s,UUID id,boolean lock,boolean masked) {
        var rows=s.jdbc().query("SELECT * FROM public.flows WHERE account_id=? AND id=?"+(lock?" FOR UPDATE":""),(r,n)->{
            var config=json.readTree(r.getString("trigger_config"));var keywords=new ArrayList<String>();config.path("keywords").forEach(w->keywords.add(w.asString()));
            return new Draft(id,r.getString("name"),r.getString("description"),r.getString("status"),r.getString("trigger_type"),keywords,List.of(),r.getLong("revision"),r.getTimestamp("updated_at").toInstant(),List.of(),List.of(),config.path("match_mode").asString("has_word"));
        },s.context().accountId(),id);
        if(rows.isEmpty())throw new FlowFailure(404,"Flow not found in this workspace.");var f=rows.getFirst();
        var nodes=s.jdbc().query("SELECT * FROM public.flow_nodes WHERE flow_id=? ORDER BY CASE node_type WHEN 'start' THEN 0 WHEN 'end' THEN 2 ELSE 1 END,created_at,node_key",(r,n)->{
            var config=json.readTree(r.getString("config"));String type=r.getString("node_type");
            if(!Set.of("start","send_message","send_media","send_link_button","ask_question","ask_buttons","http_request","end").contains(type))throw new FlowFailure(409,"This bot uses a step type not supported by this editor.");
            return new FlowGraph.Node(r.getString("node_key"),type,config.path("text").asString(""),config.path("next_node_key").asString(""),r.getInt("position_x"),r.getInt("position_y"),config.hasNonNull("media")?json.treeToValue(config.get("media"),FlowGraph.Media.class):null,config.hasNonNull("link_button")?json.treeToValue(config.get("link_button"),FlowGraph.LinkButton.class):null,config.hasNonNull("question")?json.treeToValue(config.get("question"),FlowGraph.Question.class):null,config.hasNonNull("buttons")?json.treeToValue(config.get("buttons"),FlowGraph.Buttons.class):null,config.hasNonNull("http_request")?(masked?vault.masked(s.context().accountId(),id,r.getString("node_key"),json.treeToValue(config.get("http_request"),com.whatsappconnect.flows.http.HttpConfig.class)):vault.open(s.context().accountId(),id,r.getString("node_key"),json.treeToValue(config.get("http_request"),com.whatsappconnect.flows.http.HttpConfig.class))):null);
        },id);
        return new Draft(id,f.name(),f.description(),f.status(),f.triggerType(),f.keywords(),nodes.stream().filter(n->n.type().equals("send_message")).map(FlowGraph.Node::text).toList(),f.revision(),f.updatedAt(),channels(s,id),nodes,f.matchMode());
    }
    public void validateChannels(AccountScope s,List<UUID> ids,boolean activating) {
        if(ids==null||ids.isEmpty()||new HashSet<>(ids).size()!=ids.size())throw FlowGraph.invalid("Choose at least one connected WhatsApp number, without duplicates.");
        for(UUID id:ids){var rows=s.jdbc().query("SELECT c.enabled,c.connection_status FROM public.channels c JOIN public.bot_channel_targets w ON w.account_id=c.account_id AND w.channel_id=c.id WHERE c.account_id=? AND c.id=? AND c.channel_type='whatsapp'",(r,n)->r.getBoolean(1)&&r.getString(2).equals("valid"),s.context().accountId(),id);
            if(rows.size()!=1)throw FlowGraph.invalid("Choose WhatsApp numbers configured in this workspace.");
            if(activating&&!rows.getFirst())throw FlowGraph.invalid("Enable each selected number and test its connection before activation.");}
    }
    public UUID create(AccountScope s,String name,List<UUID> channels) {
        UUID id=UUID.randomUUID();s.jdbc().update("INSERT INTO public.flows(id,user_id,account_id,name,trigger_type,entry_node_id) VALUES(?,?,?,?,'keyword','start')",id,s.context().userId(),s.context().accountId(),name);
        replaceChannels(s,id,channels);replaceNodes(s,id,linear(List.of("")));return id;
    }
    public static List<FlowGraph.Node> linear(List<String> texts){var nodes=new ArrayList<FlowGraph.Node>();nodes.add(new FlowGraph.Node("start","start","",texts.isEmpty()?"end":"message_1",50,100));for(int i=0;i<texts.size();i++)nodes.add(new FlowGraph.Node("message_"+(i+1),"send_message",texts.get(i),i+1==texts.size()?"end":"message_"+(i+2),400+i*350,100));nodes.add(new FlowGraph.Node("end","end","","",400+texts.size()*350,100));return nodes;}
    public void save(AccountScope s,UUID id,FlowController.Update input,List<FlowGraph.Node> nodes,List<UUID> channels) {
        String entry=nodes.stream().filter(n->n.type().equals("start")).findFirst().orElseThrow().key();
        s.jdbc().update("UPDATE public.flows SET name=?,description=?,trigger_type=?,trigger_config=?::jsonb,entry_node_id=?,revision=revision+1,updated_at=clock_timestamp() WHERE account_id=? AND id=?",input.name().strip(),input.description(),input.triggerType(),json.writeValueAsString(Map.of("keywords",input.triggerType().equals("keyword")?input.keywords():List.of(),"match_mode",input.matchMode()==null?"has_word":input.matchMode())),entry,s.context().accountId(),id);
        s.jdbc().update("DELETE FROM public.flow_nodes WHERE flow_id=?",id);replaceNodes(s,id,nodes);s.jdbc().update("DELETE FROM public.flow_channels WHERE account_id=? AND flow_id=?",s.context().accountId(),id);replaceChannels(s,id,channels);
    }
    private void replaceChannels(AccountScope s,UUID id,List<UUID> channels){for(UUID channel:channels)s.jdbc().update("INSERT INTO public.flow_channels(account_id,flow_id,channel_id) VALUES(?,?,?)",s.context().accountId(),id,channel);}
    private void replaceNodes(AccountScope s,UUID id,List<FlowGraph.Node> nodes){for(var n:nodes)s.jdbc().update("INSERT INTO public.flow_nodes(flow_id,node_key,node_type,config,position_x,position_y) VALUES(?,?,?,?::jsonb,?,?)",id,n.key(),n.type(),json.writeValueAsString(nodeConfig(s,id,n)),n.x(),n.y());}
    private Map<String,Object> nodeConfig(AccountScope s,UUID flow,FlowGraph.Node n){var cfg=new HashMap<String,Object>();cfg.put("text",n.text());cfg.put("next_node_key",n.nextNodeKey());if(n.media()!=null)cfg.put("media",n.media());if(n.linkButton()!=null)cfg.put("link_button",n.linkButton());if(n.question()!=null)cfg.put("question",n.question());if(n.buttons()!=null)cfg.put("buttons",n.buttons());if(n.httpRequest()!=null){var h=n.httpRequest();if(h.headers().size()>20||h.mappings().size()>20||h.body()!=null&&h.body().length()>262144||h.url()==null||h.url().length()>65536)throw FlowGraph.invalid("HTTP configuration exceeds its supported limits.");cfg.put("http_request",vault.seal(s.context().accountId(),flow,n.key(),h));}return cfg;}
    public void status(AccountScope s,UUID id,boolean active){s.jdbc().update("UPDATE public.flows SET status=?,activated_at=CASE WHEN ? THEN clock_timestamp() ELSE NULL END,revision=revision+1,updated_at=clock_timestamp() WHERE account_id=? AND id=?",active?"active":"draft",active,s.context().accountId(),id);}
}
