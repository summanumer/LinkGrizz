package com.whatsappconnect.integrations.meta;

@FunctionalInterface
public interface MetaClientFactory {
    MetaClient create(String appId,String appSecret);
}
