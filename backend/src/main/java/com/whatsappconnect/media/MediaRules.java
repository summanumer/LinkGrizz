package com.whatsappconnect.media;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.whatsappconnect.shared.WorkspaceFeatureFailure;

public final class MediaRules {
 private MediaRules(){}
 public static final Set<String> TYPES=Set.of("image","video","audio","document");
 private static final Map<String,String> MIMES=Map.ofEntries(Map.entry("jpg","image/jpeg"),Map.entry("jpeg","image/jpeg"),Map.entry("png","image/png"),Map.entry("webp","image/webp"),Map.entry("mp4","video/mp4"),Map.entry("3gp","video/3gpp"),Map.entry("mp3","audio/mpeg"),Map.entry("m4a","audio/mp4"),Map.entry("aac","audio/aac"),Map.entry("amr","audio/amr"),Map.entry("ogg","audio/ogg"),Map.entry("pdf","application/pdf"),Map.entry("txt","text/plain"),Map.entry("doc","application/msword"),Map.entry("xls","application/vnd.ms-excel"),Map.entry("ppt","application/vnd.ms-powerpoint"),Map.entry("docx","application/vnd.openxmlformats-officedocument.wordprocessingml.document"),Map.entry("xlsx","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),Map.entry("pptx","application/vnd.openxmlformats-officedocument.presentationml.presentation"));
 public static long limit(String type){if(!TYPES.contains(type))throw invalid("Choose Image, Video, Audio or Document.");return (type.equals("image")?5:type.equals("document")?100:16)*1024L*1024;}
 public static String mime(String type,String name,long size,byte[] header){
  if(size<=0||size>limit(type))throw new WorkspaceFeatureFailure(413,"File size must be within the selected media type's limit.");
  int dot=name.lastIndexOf('.');String ext=dot<0?"":name.substring(dot+1).toLowerCase(Locale.ROOT),mime=MIMES.get(ext);
  if(mime==null||!(type.equals("document")?mime.startsWith("application/")||mime.equals("text/plain"):mime.startsWith(type+"/")))throw invalid("Choose a supported file matching the selected media type.");
  String signature=new String(header,StandardCharsets.ISO_8859_1);boolean okay=switch(ext){
   case "jpg","jpeg"->header.length>=3&&(header[0]&255)==255&&(header[1]&255)==216&&(header[2]&255)==255;
   case "png"->header.length>=8&&(header[0]&255)==137&&signature.substring(1,8).equals("PNG\r\n\u001a\n");
   case "webp"->signature.startsWith("RIFF")&&signature.length()>=12&&signature.substring(8,12).equals("WEBP")&&!signature.contains("ANIM");
   case "mp4","m4a","3gp"->signature.length()>=12&&signature.substring(4,8).equals("ftyp");
   case "ogg"->signature.startsWith("OggS")&&signature.contains("OpusHead");
   case "amr"->signature.startsWith("#!AMR");
   case "mp3"->signature.startsWith("ID3")||header.length>1&&(header[0]&255)==255&&((header[1]&255)&224)==224;
   case "aac"->header.length>1&&(header[0]&255)==255&&((header[1]&255)&240)==240;
   case "pdf"->signature.startsWith("%PDF-");
   case "docx","xlsx","pptx"->signature.startsWith("PK\u0003\u0004");
   case "doc","xls","ppt"->header.length>=4&&(header[0]&255)==208&&(header[1]&255)==207&&(header[2]&255)==17&&(header[3]&255)==224;
   case "txt"->!signature.contains("\u0000");default->false;
  };if(!okay)throw invalid("The file content does not match its supported extension.");return mime;
 }
 public static void url(String value){
  try{URI uri=URI.create(value);String host=uri.getHost();if(!"https".equalsIgnoreCase(uri.getScheme())||host==null||uri.getUserInfo()!=null||uri.getFragment()!=null||uri.getPort()!=-1&&uri.getPort()!=443||value.length()>2048)throw new IllegalArgumentException();
   host=host.toLowerCase(Locale.ROOT);if(!host.contains(".")||host.endsWith(".local")||host.endsWith(".localhost")||host.equals("localhost")||host.matches("[0-9.]+")||host.contains(":"))throw new IllegalArgumentException();
  }catch(Exception e){throw invalid("Use a public HTTPS media URL without credentials or a local IP address.");}
 }
 private static WorkspaceFeatureFailure invalid(String message){return new WorkspaceFeatureFailure(400,message);}
}
