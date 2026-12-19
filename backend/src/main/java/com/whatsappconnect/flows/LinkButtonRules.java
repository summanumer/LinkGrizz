package com.whatsappconnect.flows;
import java.net.URI;
import java.util.Locale;
import com.whatsappconnect.shared.WorkspaceFeatureFailure;

/** Provider bounds are checked again after variable substitution, before network I/O. */
public final class LinkButtonRules {
 private LinkButtonRules(){}
 public static void url(String url){try{URI uri=URI.create(url);String host=uri.getHost();if(!"https".equalsIgnoreCase(uri.getScheme())||host==null||uri.getUserInfo()!=null||url.length()>2048||uri.getPort()==0||uri.getPort()>65535)throw new IllegalArgumentException();host=host.toLowerCase(Locale.ROOT);while(host.endsWith("."))host=host.substring(0,host.length()-1);if(!host.contains(".")||host.endsWith(".local")||host.endsWith(".localhost")||host.equals("localhost")||host.matches("[0-9.]+")||host.contains(":"))throw new IllegalArgumentException();}catch(RuntimeException e){throw new WorkspaceFeatureFailure(400,"Use a public HTTPS link without credentials or a local address.");}}
 public static void resolved(String message,String buttonText,String url,String footer){
  if(message==null||message.isBlank()||message.length()>1024)throw new WorkspaceFeatureFailure(400,"Link button message must contain 1–1024 characters.");
  if(buttonText==null||buttonText.isBlank()||buttonText.length()>20)throw new WorkspaceFeatureFailure(400,"Button text must contain 1–20 characters.");
  if(footer!=null&&footer.length()>60)throw new WorkspaceFeatureFailure(400,"Link button footer must fit 60 characters after inserting values.");url(url);
 }
}
