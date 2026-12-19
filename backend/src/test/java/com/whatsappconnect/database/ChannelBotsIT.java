package com.whatsappconnect.database;

import java.util.*;
import org.junit.jupiter.api.*;
import tools.jackson.databind.JsonNode;
import static com.whatsappconnect.database.ChannelApiIT.*;
import static org.assertj.core.api.Assertions.*;

class ChannelBotsIT {
    static final String F="/api/workspace/flows";
    @BeforeAll static void boot() throws Exception {ChannelApiIT.start();}
    @AfterAll static void close() throws Exception {ChannelApiIT.stop();}
    static JsonNode bot(Browser b,JsonNode channel) throws Exception {
        var response=req(b,"POST",F,Map.of("name","Greeting bot","channelIds",List.of(channel.path("id").asString())));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);return json.readTree(response.body());
    }
    static List<Map<String,Object>> nodes(String text) {
        return List.of(Map.of("key","start","type","start","text","","nextNodeKey","reply","x",50,"y",80),Map.of("key","reply","type","send_message","text",text,"nextNodeKey","end","x",440,"y",110),Map.of("key","end","type","end","text","","nextNodeKey","","x",830,"y",130));
    }
    static Map<String,Object> graph(JsonNode c,long revision,String text){return Map.of("name","Greeting bot","description","Example","triggerType","keyword","keywords",List.of("hello"),"matchMode","has_word","channelIds",List.of(c.path("id").asString()),"nodes",nodes(text),"expectedRevision",revision);}
    @Test void bindsWorkspaceChannelsPersistsCanvasAndValidatesActivation() throws Exception {
        var a=browser();var b=browser();var c=create(a);var foreign=create(b);
        assertThat(req(a,"POST",F,Map.of("name","Missing channel")).statusCode()).isEqualTo(400);
        assertThat(req(a,"POST",F,Map.of("name","Wrong tenant","channelIds",List.of(foreign.path("id").asString()))).statusCode()).isEqualTo(400);
        var bot=bot(a,c);String path=F+"/"+bot.path("id").asString();
        assertThat(req(a,"POST",path+"/activate",Map.of("expectedRevision",0)).statusCode()).isEqualTo(400);
        var saved=req(a,"PUT",path,graph(c,0,"Hello, how can I help?"));assertThat(saved.statusCode()).as(saved.body()).isEqualTo(200);
        var data=json.readTree(saved.body());assertThat(data.path("nodes").get(1).path("x").asInt()).isEqualTo(440);assertThat(data.path("channelIds").get(0).asString()).isEqualTo(c.path("id").asString());
        assertThat(req(a,"POST",path+"/activate",Map.of("expectedRevision",1)).statusCode()).isEqualTo(200);
        assertThat(req(a,"PUT",path,graph(c,2,"Cannot edit live")).statusCode()).isEqualTo(409);
        assertThat(req(b,"POST",path+"/pause",Map.of("expectedRevision",2)).statusCode()).isEqualTo(404);
        assertThat(req(a,"POST",path+"/pause",Map.of("expectedRevision",1)).statusCode()).isEqualTo(409);
        assertThat(req(a,"POST",path+"/pause",Map.of("expectedRevision",2)).statusCode()).isEqualTo(200);
        var invalid=new HashMap<>(graph(c,3,"Hi"));var broken=new ArrayList<>(nodes("Hi"));broken.set(1,Map.of("key","reply","type","send_message","text","Hi","nextNodeKey","reply","x",0,"y",0));invalid.put("nodes",broken);
        assertThat(req(a,"PUT",path,invalid).statusCode()).isEqualTo(200);
        assertThat(req(a,"POST",path+"/activate",Map.of("expectedRevision",4)).statusCode()).isEqualTo(400);
        assertThat(req(a,"GET",path,null).headers().firstValue("Cache-Control").orElse("")).contains("no-store");
    }
    @Test void agentCanAuthorAgainstSafeChannelMetadataButViewerCannotActivate() throws Exception {
        var a=browser();var c=create(a);owner.update("UPDATE public.profiles SET account_role='agent' WHERE user_id=?",a.user());
        var bot=bot(a,c);String path=F+"/"+bot.path("id").asString();
        assertThat(req(a,"PUT",path,graph(c,0,"Hello")).statusCode()).isEqualTo(200);
        owner.update("UPDATE public.profiles SET account_role='viewer' WHERE user_id=?",a.user());
        assertThat(req(a,"GET",path,null).statusCode()).isEqualTo(200);
        assertThat(req(a,"POST",path+"/activate",Map.of("expectedRevision",1)).statusCode()).isEqualTo(403);
    }
}
