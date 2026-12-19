package com.whatsappconnect.channels;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Repository;
import org.springframework.context.annotation.Profile;
import com.whatsappconnect.database.*;
import com.whatsappconnect.database.AccountTransactions.AccountScope;
import com.whatsappconnect.integrations.meta.MetaClient;

@Repository @Profile("database")
public class ChannelRepository {
    public record Channel(UUID id,String channelType,String name,boolean enabled,String displayAddress,
        String connectionStatus,Instant lastCheckedAt,String lastError,long revision,
        String phoneNumberId,String wabaId,Instant registeredAt,Instant subscribedAt,String providerDisplayName) {}
    record Credential(String encryptedToken,String phone,String waba,String appId) {
        @Override public String toString(){return "Credential[REDACTED]";}
    }
    private static Instant instant(ResultSet row,String name) throws SQLException {
        var value=row.getTimestamp(name);return value==null?null:value.toInstant();
    }
    List<Channel> list(AccountScope scope) {
        boolean manage=scope.context().role().ordinal()>=AccountRole.ADMIN.ordinal();
        String provider=manage?"w.phone_number_id,w.waba_id,w.registered_at,w.subscribed_apps_at":
            "NULL::text AS phone_number_id,NULL::text AS waba_id,NULL::timestamptz AS registered_at,NULL::timestamptz AS subscribed_apps_at";
        return scope.jdbc().query("SELECT c.*,"+provider+" FROM public.channels c "+
            (manage?"LEFT JOIN public.whatsapp_config w ON w.account_id=c.account_id AND w.channel_id=c.id ":"")+
            "WHERE c.account_id=? ORDER BY c.created_at,c.id",(r,n)->new Channel(
                r.getObject("id",UUID.class),r.getString("channel_type"),r.getString("name"),r.getBoolean("enabled"),r.getString("display_address"),
                r.getString("connection_status"),instant(r,"last_checked_at"),r.getString("last_connection_error"),r.getLong("revision"),
                r.getString("phone_number_id"),r.getString("waba_id"),instant(r,"registered_at"),instant(r,"subscribed_apps_at"),r.getString("provider_display_name")),scope.context().accountId());
    }
    Channel find(AccountScope scope,UUID id) {
        return list(scope).stream().filter(row->row.id().equals(id)).findFirst().orElseThrow(()->new ChannelFailure(404,"Channel not found."));
    }
    Credential credential(AccountScope scope,UUID id) {
        var rows=scope.jdbc().query("SELECT access_token,phone_number_id,waba_id,meta_app_id FROM public.whatsapp_config WHERE account_id=? AND channel_id=?",
            (r,n)->new Credential(r.getString(1),r.getString(2),r.getString(3),r.getString(4)),scope.context().accountId(),id);
        if(rows.size()!=1)throw new ChannelFailure(409,"This channel has no WhatsApp configuration. Add a new WhatsApp connection.");
        return rows.getFirst();
    }
    void create(AccountScope scope,UUID id,String name,String encrypted,String phone,String waba,String app,MetaClient.Inspection result) {
        scope.jdbc().update("INSERT INTO public.channels(id,account_id,channel_type,name,display_address,provider_display_name,connection_status,last_checked_at) VALUES(?,?,'whatsapp',?,?,?,'valid',now())",
            id,scope.context().accountId(),name,result.displayAddress(),result.verifiedName());
        scope.jdbc().update("INSERT INTO public.whatsapp_config(user_id,account_id,channel_id,phone_number_id,waba_id,access_token,meta_app_id,status,connected_at,subscribed_apps_at) VALUES(?,?,?,?,?,?,?,'connected',now(),CASE WHEN ? THEN now() ELSE NULL END)",
            scope.context().userId(),scope.context().accountId(),id,phone,waba,encrypted,app,result.subscribed());
    }
    void checkRevision(Channel row,long revision) {
        if(row.revision()!=revision)throw conflict();
        if(!row.channelType().equals("whatsapp"))throw new ChannelFailure(400,"This channel type is not supported yet.");
    }
    static ChannelFailure conflict(){return new ChannelFailure(409,"This channel changed during the request. Reload before trying again.");}
    void rename(AccountScope scope,UUID id,long revision,String name) {
        changed(scope.jdbc().update("UPDATE public.channels SET name=?,revision=revision+1 WHERE account_id=? AND id=? AND revision=?",name,scope.context().accountId(),id,revision));
    }
    void disable(AccountScope scope,UUID id,long revision) {
        changed(scope.jdbc().update("UPDATE public.channels SET enabled=false,revision=revision+1 WHERE account_id=? AND id=? AND revision=?",scope.context().accountId(),id,revision));
    }
    void health(AccountScope scope,UUID id,long revision,MetaClient.Inspection inspection,String failure,boolean invalid,boolean enable) {
        changed(scope.jdbc().update("UPDATE public.channels SET connection_status=?,display_address=coalesce(?,display_address),provider_display_name=coalesce(?,provider_display_name),last_checked_at=now(),last_connection_error=?,enabled=CASE WHEN ? THEN true ELSE enabled END,revision=revision+1 WHERE account_id=? AND id=? AND revision=?",
            failure==null?"valid":invalid?"invalid":"unknown",inspection==null?null:inspection.displayAddress(),inspection==null?null:inspection.verifiedName(),failure,enable,scope.context().accountId(),id,revision));
        if(inspection!=null)scope.jdbc().update("UPDATE public.whatsapp_config SET status='connected',subscribed_apps_at=CASE WHEN ? THEN now() ELSE NULL END WHERE account_id=? AND channel_id=?",
            inspection.subscribed(),scope.context().accountId(),id);
        else scope.jdbc().update("UPDATE public.whatsapp_config SET status='disconnected' WHERE account_id=? AND channel_id=?",scope.context().accountId(),id);
    }
    void replace(AccountScope scope,UUID id,String encrypted,String app) {
        scope.jdbc().update("UPDATE public.whatsapp_config SET access_token=?,meta_app_id=?,connected_at=now() WHERE account_id=? AND channel_id=?",encrypted,app,scope.context().accountId(),id);
    }
    void registered(AccountScope scope,UUID id) {
        scope.jdbc().update("UPDATE public.whatsapp_config SET registered_at=now(),last_registration_error=NULL WHERE account_id=? AND channel_id=?",scope.context().accountId(),id);
    }
    private static void changed(int count){if(count!=1)throw conflict();}
}
