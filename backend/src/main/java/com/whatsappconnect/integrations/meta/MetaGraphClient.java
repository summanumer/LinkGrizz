package com.whatsappconnect.integrations.meta;

import java.io.InputStream;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import com.whatsappconnect.channels.ChannelFailure;

/** Fixed-host production client; URI injection exists only for deterministic tests. */
public final class MetaGraphClient implements MetaClient, AutoCloseable {
    private final HttpClient http;
    private final URI base;
    private final String appId,appSecret;
    private final JsonMapper json=JsonMapper.builder().build();
    public MetaGraphClient(HttpClient http,URI base,String appId,String appSecret) {
        this.http=http;this.base=base;this.appId=appId;this.appSecret=appSecret;
    }
    private static String encoded(String value) {return URLEncoder.encode(value,StandardCharsets.UTF_8);}
    private static void asset(String value) {
        if(value==null||!value.matches("[0-9]{1,40}"))throw new ChannelFailure(400,"Meta asset IDs must contain only digits.");
    }
    private JsonNode call(String token,String path,Object body) {
        try {
            var request=HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(10))
                .header("Authorization","Bearer "+token).header("Accept","application/json");
            if(body==null)request.GET();else request.header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
            var response=http.send(request.build(),HttpResponse.BodyHandlers.ofInputStream());
            byte[] bytes;
            try(InputStream input=response.body()) {bytes=input.readNBytes(1_048_577);}
            if(bytes.length>1_048_576)throw new ChannelFailure(502,"Meta returned an unexpectedly large response.");
            if(response.statusCode()!=200) {
                if(response.statusCode()==429||response.statusCode()>=500)throw new ChannelFailure(503,"Meta is unavailable or limiting requests. Try again later.");
                throw new ChannelFailure(400,"Meta rejected this request. Check the token, permissions and asset access in Meta.");
            }
            var result=json.readTree(bytes);
            if(result==null||!result.isObject()||result.has("error"))throw new ChannelFailure(502,"Meta returned an invalid response.");
            return result;
        } catch (ChannelFailure e) {throw e;} catch (InterruptedException e) {
            Thread.currentThread().interrupt();throw new ChannelFailure(503,"The Meta request was interrupted. Try again.");
        } catch (Exception e) {throw new ChannelFailure(502,"Unable to contact Meta. Check the connection and try again.");}
    }
    private void validateToken(String token) {
        var data=call(appId+"|"+appSecret,"debug_token?input_token="+encoded(token),null).path("data");
        if(!data.path("is_valid").asBoolean(false)||!appId.equals(data.path("app_id").asString("")))
            throw new ChannelFailure(400,"The token is invalid or belongs to a different Meta app. Use a token issued for the configured app.");
    }
    private boolean contains(String token,String path,java.util.function.Predicate<JsonNode> match) {
        String cursor="";
        var seen=new HashSet<String>();
        for(int page=0;page<30;page++) {
            var response=call(token,path+"?limit=100"+(cursor.isEmpty()?"":"&after="+encoded(cursor)),null);
            var data=response.path("data");if(!data.isArray())throw new ChannelFailure(502,"Meta returned an invalid asset list.");
            for(var entry:data)if(match.test(entry))return true;
            var paging=response.path("paging");
            if(!paging.has("next"))return false;
            cursor=paging.path("cursors").path("after").asString("");
            if(cursor.isEmpty()||cursor.length()>2048||!seen.add(cursor))throw new ChannelFailure(502,"Meta returned invalid pagination.");
            // Rebuild the known Graph path. Never follow provider-supplied next URLs.
        }
        throw new ChannelFailure(502,"The Meta asset list is too large to verify in one check.");
    }
    @Override public void validateApp() {
        if(!appId.equals(call(appId+"|"+appSecret,appId+"?fields=id",null).path("id").asString("")))
            throw new ChannelFailure(400,"Meta did not validate this app identity.");
    }
    @Override public Inspection inspect(String token,String phone,String waba) {
        asset(phone);asset(waba);
        validateToken(token);
        var number=call(token,phone+"?fields=id,display_phone_number,verified_name",null);
        if(!phone.equals(number.path("id").asString("")))throw new ChannelFailure(400,"Meta did not return the requested phone number.");
        if(!contains(token,waba+"/phone_numbers",row->phone.equals(row.path("id").asString(""))))
            throw new ChannelFailure(400,"This phone number does not belong to the supplied WhatsApp business account.");
        boolean subscribed=contains(token,waba+"/subscribed_apps",row->appId.equals(row.path("whatsapp_business_api_data").path("id").asString("")));
        return new Inspection(number.path("display_phone_number").asString(""),number.path("verified_name").asString(""),subscribed);
    }
    @Override public String sendText(String token,String phone,String recipient,String text) {
        asset(phone);
        if(recipient==null||!recipient.matches("[0-9]{5,20}")||text==null||text.isBlank()||text.length()>4096)
            throw new ChannelFailure(400,"Enter a valid recipient and message text.");
        var response=call(token,phone+"/messages",Map.of("messaging_product","whatsapp","recipient_type","individual","to",recipient,"type","text","text",Map.of("body",text,"preview_url",false)));
        String id=response.path("messages").path(0).path("id").asString("");
        if(id.isEmpty()||id.length()>500)throw new ChannelFailure(502,"Meta did not confirm message acceptance.");
        return id;
    }
    @Override public String uploadMedia(String token,String phone,java.nio.file.Path file,String mime){
        asset(phone);String boundary="wc-"+UUID.randomUUID();
        String pre="--"+boundary+"\r\nContent-Disposition: form-data; name=\"messaging_product\"\r\n\r\nwhatsapp\r\n--"+boundary+"\r\nContent-Disposition: form-data; name=\"type\"\r\n\r\n"+mime+"\r\n--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\"upload\"\r\nContent-Type: "+mime+"\r\n\r\n";
        try{var body=HttpRequest.BodyPublishers.concat(HttpRequest.BodyPublishers.ofString(pre),HttpRequest.BodyPublishers.ofFile(file),HttpRequest.BodyPublishers.ofString("\r\n--"+boundary+"--\r\n"));
            var request=HttpRequest.newBuilder(base.resolve(phone+"/media")).timeout(Duration.ofSeconds(90)).header("Authorization","Bearer "+token).header("Content-Type","multipart/form-data; boundary="+boundary).POST(body).build();
            var response=http.send(request,HttpResponse.BodyHandlers.ofInputStream());byte[] bytes;try(var input=response.body()){bytes=input.readNBytes(1_048_577);}if(response.statusCode()!=200||bytes.length>1_048_576)throw new ChannelFailure(400,"Meta rejected the media upload. Check file format and size.");String id=json.readTree(bytes).path("id").asString("");if(!id.matches("[0-9]{1,100}"))throw new ChannelFailure(502,"Meta did not confirm the media upload.");return id;
        }catch(ChannelFailure e){throw e;}catch(InterruptedException e){Thread.currentThread().interrupt();throw new ChannelFailure(503,"Media upload was interrupted.");}catch(Exception e){throw new ChannelFailure(502,"Unable to upload media to Meta.");}
    }
    @Override public String sendMedia(String token,String phone,String recipient,String type,String source,boolean uploaded,String caption,String filename){
        asset(phone);if(!com.whatsappconnect.media.MediaRules.TYPES.contains(type)||recipient==null||!recipient.matches("[0-9]{5,20}"))throw new ChannelFailure(400,"Choose a valid media type and recipient.");
        if(!uploaded)com.whatsappconnect.media.MediaRules.url(source);else if(!source.matches("[0-9]{1,100}"))throw new ChannelFailure(400,"Invalid uploaded media ID.");
        var media=new HashMap<String,Object>();media.put(uploaded?"id":"link",source);if(!type.equals("audio")&&caption!=null&&!caption.isBlank()){if(caption.length()>1024)throw new ChannelFailure(400,"Caption exceeds 1024 characters.");media.put("caption",caption);}if(type.equals("document")&&filename!=null&&!filename.isBlank())media.put("filename",filename);
        String id=call(token,phone+"/messages",Map.of("messaging_product","whatsapp","recipient_type","individual","to",recipient,"type",type,type,media)).path("messages").path(0).path("id").asString("");if(id.isEmpty()||id.length()>500)throw new ChannelFailure(502,"Meta did not confirm message acceptance.");return id;
    }
    @Override public String sendLinkButton(String token,String phone,String recipient,String text,String buttonText,String url,String footer){
        asset(phone);if(recipient==null||!recipient.matches("[0-9]{5,20}"))throw new ChannelFailure(400,"Enter a valid recipient.");com.whatsappconnect.flows.LinkButtonRules.resolved(text,buttonText,url,footer);
        var interactive=new HashMap<String,Object>();interactive.put("type","cta_url");interactive.put("body",Map.of("text",text));interactive.put("action",Map.of("name","cta_url","parameters",Map.of("display_text",buttonText,"url",url)));if(footer!=null&&!footer.isBlank())interactive.put("footer",Map.of("text",footer));
        String id=call(token,phone+"/messages",Map.of("messaging_product","whatsapp","recipient_type","individual","to",recipient,"type","interactive","interactive",interactive)).path("messages").path(0).path("id").asString("");if(id.isEmpty()||id.length()>500)throw new ChannelFailure(502,"Meta did not confirm message acceptance.");return id;
    }
    @Override public String sendQuestion(String token,String phone,String recipient,String text,List<String> options){
        if(options==null||options.isEmpty())return sendText(token,phone,recipient,text);asset(phone);
        if(recipient==null||!recipient.matches("[0-9]{5,20}")||text==null||text.isBlank()||text.length()>1024||options.size()>10||options.stream().anyMatch(v->v==null||v.isBlank()||v.length()>24)||new HashSet<>(options).size()!=options.size())throw new ChannelFailure(400,"Invalid question or choices.");
        var rows=new ArrayList<Map<String,String>>();for(int i=0;i<options.size();i++)rows.add(Map.of("id","option_"+i,"title",options.get(i)));
        var interactive=Map.of("type","list","body",Map.of("text",text),"action",Map.of("button","Choose an answer","sections",List.of(Map.of("rows",rows))));
        String id=call(token,phone+"/messages",Map.of("messaging_product","whatsapp","recipient_type","individual","to",recipient,"type","interactive","interactive",interactive)).path("messages").path(0).path("id").asString("");if(id.isEmpty()||id.length()>500)throw new ChannelFailure(502,"Meta did not confirm message acceptance.");return id;
    }
    @Override public String sendButtons(String token,String phone,String recipient,String text,List<MetaClient.ReplyButton> buttons,String headerType,String source,boolean uploaded,String filename,String footer){
        asset(phone);if(recipient==null||!recipient.matches("[0-9]{5,20}")||text==null||text.isBlank()||text.length()>1024||footer!=null&&footer.length()>60||buttons==null)throw new ChannelFailure(400,"Invalid reply button message.");com.whatsappconnect.flows.ButtonRules.labels(buttons.stream().map(MetaClient.ReplyButton::title).toList());if(buttons.stream().anyMatch(b->b.id()==null||!b.id().matches("[a-zA-Z0-9_:-]{1,256}"))||buttons.stream().map(MetaClient.ReplyButton::id).distinct().count()!=buttons.size())throw new ChannelFailure(400,"Invalid reply button IDs.");
        var interactive=new HashMap<String,Object>();interactive.put("type","button");interactive.put("body",Map.of("text",text));interactive.put("action",Map.of("buttons",buttons.stream().map(b->Map.of("type","reply","reply",Map.of("id",b.id(),"title",b.title()))).toList()));if(footer!=null&&!footer.isBlank())interactive.put("footer",Map.of("text",footer));
        if(headerType!=null){if(!Set.of("image","video","document").contains(headerType))throw new ChannelFailure(400,"Invalid reply button header.");if(uploaded){if(source==null||!source.matches("[0-9]{1,100}"))throw new ChannelFailure(400,"Invalid header media ID.");}else com.whatsappconnect.media.MediaRules.url(source);var header=new HashMap<String,Object>();header.put(uploaded?"id":"link",source);if(headerType.equals("document")&&filename!=null&&!filename.isBlank()){if(filename.length()>255)throw new ChannelFailure(400,"Header filename is too long.");header.put("filename",filename);}interactive.put("header",Map.of("type",headerType,headerType,header));}
        String id=call(token,phone+"/messages",Map.of("messaging_product","whatsapp","recipient_type","individual","to",recipient,"type","interactive","interactive",interactive)).path("messages").path(0).path("id").asString("");if(id.isEmpty()||id.length()>500)throw new ChannelFailure(502,"Meta did not confirm message acceptance.");return id;
    }
    @Override public void subscribe(String token,String waba) {
        asset(waba);
        if(!call(token,waba+"/subscribed_apps",Map.of()).path("success").asBoolean(false))
            throw new ChannelFailure(502,"Meta did not confirm the app subscription.");
    }
    @Override public void register(String token,String phone,String pin) {
        asset(phone);
        if(pin==null||!pin.matches("[0-9]{6}"))throw new ChannelFailure(400,"Use the six-digit Meta two-step verification PIN.");
        if(!call(token,phone+"/register",Map.of("messaging_product","whatsapp","pin",pin)).path("success").asBoolean(false))
            throw new ChannelFailure(502,"Meta did not confirm phone registration.");
    }
    @Override public void close(){http.close();}
}
