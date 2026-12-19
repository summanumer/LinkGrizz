package com.whatsappconnect.integrations.meta;

public interface MetaClient {
    default void validateApp(){throw new com.whatsappconnect.channels.ChannelFailure(503,"App credential validation is unavailable.");}
    record Inspection(String displayAddress,String verifiedName,boolean subscribed) {}
    Inspection inspect(String token,String phoneNumberId,String wabaId);
    default String sendText(String token,String phone,String recipient,String text){throw new com.whatsappconnect.channels.ChannelFailure(503,"Sending is unavailable.");}
    default String uploadMedia(String token,String phone,java.nio.file.Path file,String mime){throw new com.whatsappconnect.channels.ChannelFailure(503,"Media upload is unavailable.");}
    default String sendMedia(String token,String phone,String recipient,String type,String source,boolean uploaded,String caption,String filename){throw new com.whatsappconnect.channels.ChannelFailure(503,"Media sending is unavailable.");}
    default String sendLinkButton(String token,String phone,String recipient,String text,String buttonText,String url,String footer){throw new com.whatsappconnect.channels.ChannelFailure(503,"Link buttons are unavailable.");}
    default String sendQuestion(String token,String phone,String recipient,String text,java.util.List<String> options){if(options==null||options.isEmpty())return sendText(token,phone,recipient,text);throw new com.whatsappconnect.channels.ChannelFailure(503,"Choice questions are unavailable.");}
    record ReplyButton(String id,String title){}
    default String sendButtons(String token,String phone,String recipient,String text,java.util.List<ReplyButton> buttons,String headerType,String source,boolean uploaded,String filename,String footer){throw new com.whatsappconnect.channels.ChannelFailure(503,"Reply buttons are unavailable.");}
    void subscribe(String token,String wabaId);
    void register(String token,String phoneNumberId,String pin);
}
