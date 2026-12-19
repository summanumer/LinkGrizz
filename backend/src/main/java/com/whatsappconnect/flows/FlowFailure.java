package com.whatsappconnect.flows;

final class FlowFailure extends RuntimeException {
    final int status;
    FlowFailure(int status,String message){super(message);this.status=status;}
}
