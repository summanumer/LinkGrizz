package com.whatsappconnect.flows.runtime;

import java.time.*;
import java.util.*;
import javax.sql.DataSource;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import com.whatsappconnect.channels.ChannelFailure;
import com.whatsappconnect.flows.FlowGraph;
import com.whatsappconnect.integrations.meta.*;

/** Durable inbox/outbox. All privileged queries are explicitly workspace/channel scoped. */
@Service @Profile("database")
public class BotWorker {
    private static final Logger log=LoggerFactory.getLogger(BotWorker.class);
    private final com.whatsappconnect.media.MediaService media;private final JdbcTemplate db;private final TransactionTemplate tx;private final CredentialCipher cipher;private final MetaClientFactory clients;
    private final JsonMapper json=JsonMapper.builder().build();
    private final BotConversations conversations;
    public BotWorker(@Qualifier("workerDataSource") DataSource source,CredentialCipher cipher,MetaClientFactory clients,com.whatsappconnect.media.MediaService media){this.media=media;db=new JdbcTemplate(source);tx=new TransactionTemplate(new JdbcTransactionManager(source));this.cipher=cipher;this.clients=clients;conversations=new BotConversations(db,json,cipher);}
    public void tick(){try{for(int i=0;i<20&&processOneReceipt();i++){}for(int i=0;i<20&&sendOne();i++){}}catch(Exception e){log.warn("Bot worker could not finish this poll; durable pending work remains queued.");}}
    public boolean processOneReceipt(){try{return Boolean.TRUE.equals(tx.execute(status->{
        conversations.cleanup();
        var rows=db.query("SELECT id,account_id,payload::text,received_at FROM public.meta_webhook_events WHERE processing_status='pending' ORDER BY received_at,id LIMIT 1 FOR UPDATE SKIP LOCKED",(r,n)->new Receipt(r.getObject(1,UUID.class),r.getObject(2,UUID.class),json.readTree(r.getString(3)),r.getTimestamp(4).toInstant()));
        if(rows.isEmpty())return false;var receipt=rows.getFirst();
        for(var entry:receipt.payload().path("entry"))for(var change:entry.path("changes")){
            if(!change.path("field").asString("").equals("messages"))continue;var value=change.path("value");String phone=value.path("metadata").path("phone_number_id").asString("");
            var channels=db.query("SELECT c.id FROM public.channels c JOIN public.whatsapp_config w ON w.account_id=c.account_id AND w.channel_id=c.id JOIN public.meta_app_configs a ON a.account_id=w.account_id AND a.app_id=w.meta_app_id WHERE c.account_id=? AND w.phone_number_id=? AND w.waba_id=? AND c.enabled AND c.channel_type='whatsapp'",(r,n)->r.getObject(1,UUID.class),receipt.account(),phone,entry.path("id").asString(""));
            if(channels.size()!=1)continue;UUID channel=channels.getFirst();
            for(var message:value.path("messages"))inbound(receipt,channel,message,value);
        }
        db.update("UPDATE public.meta_webhook_events SET processing_status='processed' WHERE account_id=? AND id=?",receipt.account(),receipt.id());return true;
    }));}catch(BotConversations.AwaitingAcceptance e){return false;}}
    private record Receipt(UUID id,UUID account,JsonNode payload,Instant received) {}
    private void inbound(Receipt receipt,UUID channel,JsonNode message,JsonNode value){
        String sender=message.path("from").asString(""),id=message.path("id").asString("");
        if(!sender.matches("[0-9]{5,20}")||id.isEmpty()||id.length()>500)return;
        Instant time;try{time=Instant.ofEpochSecond(Long.parseLong(message.path("timestamp").asString("")));}catch(Exception e){return;}
        if(time.isAfter(Instant.now().plusSeconds(300)))return;
        db.queryForObject("SELECT pg_advisory_xact_lock(hashtextextended(?,0))",Object.class,channel+":"+sender);
        boolean first=!Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM public.bot_inbound_messages WHERE account_id=? AND channel_id=? AND sender=?)",Boolean.class,receipt.account(),channel,sender));
        UUID inbound=UUID.randomUUID();int inserted=db.update("INSERT INTO public.bot_inbound_messages(id,account_id,channel_id,provider_message_id,sender,message_at) VALUES(?,?,?,?,?,?) ON CONFLICT(channel_id,provider_message_id) DO NOTHING",inbound,receipt.account(),channel,id,sender,java.sql.Timestamp.from(time));
        if(inserted==0)return;String display="";for(var contact:value.path("contacts"))if(sender.equals(contact.path("wa_id").asString("")))display=contact.path("profile").path("name").asString("");var contactValues=com.whatsappconnect.contacts.InboundContactValues.snapshot(db,receipt.account(),sender,display);
        if(time.isBefore(Instant.now().minus(Duration.ofHours(24))))return;
        if(conversations.resume(receipt.account(),channel,inbound,sender,time,receipt.received(),message,contactValues))return;
        if(!message.path("type").asString("").equals("text"))return;
        String text=message.path("text").path("body").asString("");if(text.isEmpty()||text.length()>4096)return;
        var candidates=db.query("""
            SELECT f.id,f.revision,f.trigger_type,f.trigger_config::text FROM public.flows f
            JOIN public.flow_channels fc ON fc.account_id=f.account_id AND fc.flow_id=f.id
            WHERE f.account_id=? AND fc.channel_id=? AND f.status='active' AND f.activated_at<=?
            ORDER BY CASE f.trigger_type WHEN 'keyword' THEN 0 ELSE 1 END,f.created_at,f.id FOR SHARE OF f
            """,(r,n)->new Candidate(r.getObject(1,UUID.class),r.getLong(2),r.getString(3),json.readTree(r.getString(4))),receipt.account(),channel,java.sql.Timestamp.from(receipt.received()));
        for(var bot:candidates){var keywords=new ArrayList<String>();bot.config().path("keywords").forEach(w->keywords.add(w.asString()));
            boolean matched=bot.trigger().equals("keyword")?FlowGraph.matches(text,keywords,bot.config().path("match_mode").asString("has_word")):bot.trigger().equals("first_inbound_message")&&first;
            if(!matched)continue;conversations.supersede(receipt.account(),channel,sender);
            var nodes=conversations.nodes(receipt.account(),bot.id());
            if(nodes.stream().anyMatch(n->n.type().equals("ask_question")||n.type().equals("ask_buttons")||n.type().equals("http_request"))){conversations.start(receipt.account(),channel,bot.id(),bot.revision(),inbound,sender,time,nodes,contactValues);break;}
            List<ReplyAction> messages;try{messages=FlowGraph.steps(nodes).stream().map(node->ReplyAction.resolve(node,contactValues)).toList();}catch(com.whatsappconnect.shared.WorkspaceFeatureFailure e){db.update("INSERT INTO public.bot_deliveries(account_id,channel_id,flow_id,flow_revision,inbound_id,recipient,message_at,messages,status,last_error) VALUES(?,?,?,?,?,?,?,'[{}]'::jsonb,'failed','A contact value or media URL is missing or invalid. Review this contact and bot.')",receipt.account(),channel,bot.id(),bot.revision(),inbound,sender,java.sql.Timestamp.from(time));break;}
            db.update("INSERT INTO public.bot_deliveries(account_id,channel_id,flow_id,flow_revision,inbound_id,recipient,message_at,messages) VALUES(?,?,?,?,?,?,?,?::jsonb)",receipt.account(),channel,bot.id(),bot.revision(),inbound,sender,java.sql.Timestamp.from(time),json.writeValueAsString(messages));break;
        }
    }
    private record Candidate(UUID id,long revision,String trigger,JsonNode config) {}
    private record Delivery(UUID id,UUID account,UUID channel,UUID flow,long revision,String recipient,Instant messageAt,JsonNode messages,int index,UUID run) {}
    private record Credentials(String token,String phone,String appId,String appSecret) {@Override public String toString(){return "Credentials[REDACTED]";}}
    public boolean sendOne(){
        var item=tx.execute(status->{
            conversations.cleanup();
            db.update("UPDATE public.bot_deliveries SET status='uncertain',last_error='A send was interrupted. Check WhatsApp before any manual resend.',updated_at=clock_timestamp() WHERE status='sending' AND updated_at<now()-interval '2 minutes'");
            db.update("UPDATE public.bot_runs r SET status='failed',updated_at=clock_timestamp() WHERE r.status IN ('running','asking','waiting') AND EXISTS(SELECT 1 FROM public.bot_deliveries d WHERE d.account_id=r.account_id AND d.run_id=r.id AND d.status IN ('failed','uncertain'))");
            var rows=db.query("""
                SELECT d.* FROM public.bot_deliveries d WHERE d.status='pending' AND NOT EXISTS(
                  SELECT 1 FROM public.bot_deliveries prior WHERE prior.channel_id=d.channel_id AND prior.recipient=d.recipient
                    AND (prior.created_at,prior.id)<(d.created_at,d.id) AND prior.status IN ('pending','sending'))
                ORDER BY d.created_at,d.id LIMIT 1 FOR UPDATE OF d SKIP LOCKED
                """,(r,n)->new Delivery(r.getObject("id",UUID.class),r.getObject("account_id",UUID.class),r.getObject("channel_id",UUID.class),r.getObject("flow_id",UUID.class),r.getLong("flow_revision"),r.getString("recipient"),r.getTimestamp("message_at").toInstant(),json.readTree(r.getString("messages")),r.getInt("next_index"),r.getObject("run_id",UUID.class)));
            if(rows.isEmpty())return null;var d=rows.getFirst();
            boolean active=Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM public.flows f JOIN public.flow_channels fc ON fc.account_id=f.account_id AND fc.flow_id=f.id JOIN public.channels c ON c.account_id=fc.account_id AND c.id=fc.channel_id WHERE f.account_id=? AND f.id=? AND f.status='active' AND f.revision=? AND c.id=? AND c.enabled)",Boolean.class,d.account(),d.flow(),d.revision(),d.channel()));
            if(d.run()!=null&&!Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM public.bot_runs WHERE account_id=? AND id=? AND status IN ('running','asking','waiting'))",Boolean.class,d.account(),d.run())))active=false;
            if(!active||d.messageAt().isBefore(Instant.now().minus(Duration.ofHours(24)))){finish(d,"skipped","Bot paused, channel disconnected, or reply window expired.");return Map.entry(d,Optional.<Credentials>empty());}
            var credentials=db.query("SELECT w.access_token,w.phone_number_id,w.meta_app_id,a.app_secret FROM public.whatsapp_config w JOIN public.meta_app_configs a ON a.account_id=w.account_id AND a.app_id=w.meta_app_id WHERE w.account_id=? AND w.channel_id=?",(r,n)->new Credentials(r.getString(1),r.getString(2),r.getString(3),r.getString(4)),d.account(),d.channel());
            if(credentials.size()!=1){finish(d,"failed","Meta app configuration is unavailable for this number.");return Map.entry(d,Optional.<Credentials>empty());}
            db.update("UPDATE public.bot_deliveries SET status='sending',updated_at=clock_timestamp() WHERE account_id=? AND id=?",d.account(),d.id());if(d.run()!=null&&d.messages().get(d.index()).path("type").asString("").equals("question"))db.update("UPDATE public.bot_runs SET waiting_since=clock_timestamp() WHERE account_id=? AND id=? AND status='asking'",d.account(),d.run());if(d.messages().get(d.index()).path("type").asString("").equals("buttons"))conversations.buttonClaimed(d.account(),d.run(),json.treeToValue(d.messages().get(d.index()),ReplyAction.class));return Map.entry(d,Optional.of(credentials.getFirst()));
        });
        if(item==null)return false;if(item.getValue().isEmpty())return true;var d=item.getKey();var c=item.getValue().get();
        String providerId;boolean sending=false;
        try{String token=cipher.decrypt(d.account(),d.channel(),c.token());String secret=cipher.decryptWorkspace(d.account(),"app-secret",c.appSecret());var client=clients.create(c.appId(),secret);var payload=d.messages().get(d.index());
            if(payload.isString()){sending=true;providerId=client.sendText(token,c.phone(),d.recipient(),payload.asString());}
            else{var action=json.treeToValue(payload,ReplyAction.class);if(action.type().equals("text")){sending=true;providerId=client.sendText(token,c.phone(),d.recipient(),action.text());}
                else if(action.type().equals("question")){sending=true;providerId=client.sendQuestion(token,c.phone(),d.recipient(),action.text(),action.options());}
                else if(action.type().equals("buttons")){String source=action.url();boolean uploaded=action.assetId()!=null;String type=action.buttons().headerType();if(uploaded){var stored=media.worker(db,d.account(),action.assetId());if(!stored.asset().mediaType().equals(type))throw new com.whatsappconnect.shared.WorkspaceFeatureFailure(400,"Header type changed.");source=client.uploadMedia(token,c.phone(),stored.path(),stored.asset().mimeType());}var buttons=action.buttons().choices().stream().map(b->new MetaClient.ReplyButton(action.buttons().promptId()+":"+b.id(),b.label())).toList();sending=true;providerId=client.sendButtons(token,c.phone(),d.recipient(),action.text(),buttons,type,source,uploaded,action.filename(),action.footer());}
                else if(action.type().equals("cta_url")){sending=true;providerId=client.sendLinkButton(token,c.phone(),d.recipient(),action.text(),action.buttonText(),action.url(),action.footer());}
                else{String source=action.url();boolean uploaded=action.assetId()!=null;if(uploaded){var stored=media.worker(db,d.account(),action.assetId());if(!stored.asset().mediaType().equals(action.type()))throw new com.whatsappconnect.shared.WorkspaceFeatureFailure(400,"Media type changed.");source=client.uploadMedia(token,c.phone(),stored.path(),stored.asset().mimeType());}sending=true;providerId=client.sendMedia(token,c.phone(),d.recipient(),action.type(),source,uploaded,action.caption(),action.filename());}}
        }
        catch(Exception e){boolean uncertain=sending&&(!(e instanceof ChannelFailure failure)||failure.status()>=500);finish(d,uncertain?"uncertain":"failed",uncertain?"Meta acceptance is unknown. Check WhatsApp before any manual resend.":"Unable to prepare or send the reply. Check media format, stored file, channel token and test recipient.");return true;}
        // If this DB write fails, the durable sending state becomes uncertain, never retried.
        final String acceptedId=providerId;tx.executeWithoutResult(status->{db.update("UPDATE public.bot_deliveries SET next_index=next_index+1,status=CASE WHEN next_index+1>=jsonb_array_length(messages) THEN 'sent' ELSE 'pending' END,provider_ids=provider_ids||?::jsonb,updated_at=clock_timestamp() WHERE account_id=? AND id=? AND status='sending'",json.writeValueAsString(List.of(providerId)),d.account(),d.id());var accepted=d.messages().get(d.index());if(accepted.path("type").asString("").equals("buttons"))conversations.buttonAccepted(d.account(),d.run(),json.treeToValue(accepted,ReplyAction.class),acceptedId,d.index()+1>=d.messages().size());else conversations.accepted(d.account(),d.run(),accepted.isString()?"text":accepted.path("type").asString(""),acceptedId,d.index()+1>=d.messages().size());});return true;
    }
    private void finish(Delivery d,String state,String error){db.update("UPDATE public.bot_deliveries SET status=?,last_error=?,updated_at=clock_timestamp() WHERE account_id=? AND id=?",state,error,d.account(),d.id());if(d.run()!=null)conversations.fail(d.account(),d.run());}
}
