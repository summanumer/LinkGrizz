package com.whatsappconnect.channels;

/** Safe, deliberately authored public message. Never wrap provider/SQL text. */
public final class ChannelFailure extends RuntimeException {
    private final int status;
    public ChannelFailure(int status, String message) { super(message); this.status=status; }
    public int status() { return status; }
}
