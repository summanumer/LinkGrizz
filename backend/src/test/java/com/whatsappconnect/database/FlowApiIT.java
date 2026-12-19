package com.whatsappconnect.database;

import java.net.http.HttpClient;
import java.util.*;
import org.junit.jupiter.api.*;
import tools.jackson.databind.JsonNode;
import static com.whatsappconnect.database.ChannelApiIT.*;
import static org.assertj.core.api.Assertions.*;

/** Real sessions, HTTP, tenant RLS and PostgreSQL; no Meta requests. */
class FlowApiIT {
    static final String FLOWS="/api/workspace/flows";
    @BeforeAll static void boot() throws Exception {ChannelApiIT.start();}
    @AfterAll static void close() throws Exception {ChannelApiIT.stop();}
    static JsonNode createFlow(Browser b) throws Exception {
        var response=req(b,"POST",FLOWS,Map.of("name","Order status","channelIds",List.of(create(b).path("id").asString())));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return json.readTree(response.body());
    }
    static Map<String,Object> update(long revision) {
        return Map.of("name","Order support","description","A draft test","triggerType","keyword",
            "keywords",List.of("order status"),"expectedRevision",revision,"messages",List.of("What is your order number?","Thank you."));
    }
    @Test void createsDraftSavesCanonicalGraphAndRejectsStaleUpdate() throws Exception {
        var b=browser();var flow=createFlow(b);String id=flow.path("id").asString();
        assertThat(flow.path("status").asString()).isEqualTo("draft");
        assertThat(flow.path("messages").size()).isEqualTo(1);
        var response=req(b,"PUT",FLOWS+"/"+id,update(0));assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(json.readTree(response.body()).path("revision").asLong()).isEqualTo(1);
        assertThat(req(b,"PUT",FLOWS+"/"+id,update(0)).statusCode()).isEqualTo(409);
        var loaded=json.readTree(req(b,"GET",FLOWS+"/"+id,null).body());
        assertThat(loaded.path("messages").get(1).asString()).isEqualTo("Thank you.");
        assertThat(loaded.path("keywords").get(0).asString()).isEqualTo("order status");
        UUID uuid=UUID.fromString(id);
        assertThat(owner.queryForObject("SELECT count(*) FROM public.flow_nodes WHERE flow_id=?",Integer.class,uuid)).isEqualTo(4);
        assertThat(owner.queryForObject("SELECT config->>'next_node_key' FROM public.flow_nodes WHERE flow_id=? AND node_key='start'",String.class,uuid)).isEqualTo("message_1");
        assertThat(owner.queryForObject("SELECT config->>'next_node_key' FROM public.flow_nodes WHERE flow_id=? AND node_key='message_2'",String.class,uuid)).isEqualTo("end");
        assertThat(json.readTree(req(b,"GET",FLOWS,null).body()).path("flows").size()).isEqualTo(1);
    }
    @Test void isolatesWorkspacesAndRejectsViewerWrites() throws Exception {
        var a=browser();var b=browser();var flow=createFlow(a);String path=FLOWS+"/"+flow.path("id").asString();
        assertThat(req(b,"GET",path,null).statusCode()).isEqualTo(404);
        assertThat(req(b,"PUT",path,update(0)).statusCode()).isEqualTo(404);
        assertThat(json.readTree(req(b,"GET",FLOWS,null).body()).path("flows").size()).isZero();
        owner.update("UPDATE public.profiles SET account_role='viewer' WHERE user_id=?",a.user());
        assertThat(req(a,"GET",path,null).statusCode()).isEqualTo(200);
        assertThat(json.readTree(req(a,"GET",FLOWS,null).body()).path("canManage").asBoolean()).isFalse();
        assertThat(req(a,"POST",FLOWS,Map.of("name","No","channelIds",List.of(flow.path("channelIds").get(0).asString()))).statusCode()).isEqualTo(403);
        assertThat(req(a,"PUT",path,update(0)).statusCode()).isEqualTo(403);
    }
    @Test void rejectsInvalidInputUnsafeRequestsAndNonDraftUpdates() throws Exception {
        var b=browser();String path=FLOWS+"/"+createFlow(b).path("id").asString();
        assertThat(request(b.client(),"POST",FLOWS,Map.of("name","No CSRF"),false,"http://127.0.0.1:3001").statusCode()).isEqualTo(403);
        assertThat(request(b.client(),"PUT",path,update(0),true,"https://evil.invalid").statusCode()).isEqualTo(403);
        assertThat(request(HttpClient.newHttpClient(),"GET",FLOWS,null,false,null).statusCode()).isEqualTo(401);
        assertThat(req(b,"POST",FLOWS,Map.of("name","  ")).statusCode()).isEqualTo(400);
        var invalid=new HashMap<>(update(0));invalid.put("messages",Collections.nCopies(51,"too many"));
        assertThat(req(b,"PUT",path,invalid).statusCode()).isEqualTo(400);
        invalid.put("messages",List.of("fine"));invalid.put("triggerType","http_fetch");
        assertThat(req(b,"PUT",path,invalid).statusCode()).isEqualTo(400);
        owner.update("UPDATE public.flows SET status='active' WHERE id=?",UUID.fromString(path.substring(path.lastIndexOf('/')+1)));
        assertThat(req(b,"PUT",path,update(0)).statusCode()).isEqualTo(409);
    }
}
