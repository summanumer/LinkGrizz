package com.whatsappconnect.shared;
public final class WorkspaceFeatureFailure extends RuntimeException {
 private final int status;
 public WorkspaceFeatureFailure(int status,String message){super(message);this.status=status;}
 public int status(){return status;}
}
