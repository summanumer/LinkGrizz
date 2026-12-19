package com.whatsappconnect.media;

import java.io.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.whatsappconnect.database.*;
import com.whatsappconnect.shared.WorkspaceFeatureFailure;

@Service @Profile("database")
public class MediaService {
 private final AccountTransactions accounts;private final Path root;
 public MediaService(AccountTransactions accounts,Environment env){this.accounts=accounts;root=Path.of(env.getProperty("wc.media.directory",env.getProperty("WC_MEDIA_DIRECTORY","../local-data/media"))).toAbsolutePath().normalize();}
 public record Asset(UUID id,String filename,String mediaType,String mimeType,long byteSize,Instant createdAt){}
 public record Stored(Asset asset,Path path){}
 public record Page(List<Asset> assets,String nextCursor){}
 public Page list(UUID user,String type,String cursor){return accounts.withAccount(user,AccountRole.VIEWER,s->{
  String sql="SELECT * FROM public.automation_media WHERE account_id=? AND (?='' OR media_type=?)";var args=new ArrayList<Object>(List.of(s.context().accountId(),type,type));
  if(!cursor.isEmpty()){try{if(cursor.length()>100)throw new IllegalArgumentException();int split=cursor.indexOf('_');Instant date=Instant.parse(cursor.substring(0,split));UUID id=UUID.fromString(cursor.substring(split+1));sql+=" AND (created_at,id)<(?,?)";args.add(java.sql.Timestamp.from(date));args.add(id);}catch(Exception e){throw new WorkspaceFeatureFailure(400,"Invalid gallery cursor.");}}
  var rows=s.jdbc().query(sql+" ORDER BY created_at DESC,id DESC LIMIT 51",(r,n)->asset(r),args.toArray());var assets=rows.stream().limit(50).toList();String next=rows.size()>50?assets.getLast().createdAt()+"_"+assets.getLast().id():null;return new Page(assets,next);
 });}

 private static Asset asset(java.sql.ResultSet r)throws java.sql.SQLException{return new Asset(r.getObject("id",UUID.class),r.getString("filename"),r.getString("media_type"),r.getString("mime_type"),r.getLong("byte_size"),r.getTimestamp("created_at").toInstant());}
 private Path path(UUID account,UUID id){return root.resolve(account.toString()).resolve(id.toString());}
 public Stored worker(JdbcTemplate db,UUID account,UUID id){var rows=db.query("SELECT * FROM public.automation_media WHERE account_id=? AND id=?",(r,n)->asset(r),account,id);if(rows.isEmpty())throw new WorkspaceFeatureFailure(404,"Media not found in this workspace.");return new Stored(rows.getFirst(),path(account,id));}
 public Stored get(UUID user,UUID id){return accounts.withAccount(user,AccountRole.VIEWER,s->worker(s.jdbc(),s.context().accountId(),id));}
 public Asset upload(UUID user,String type,MultipartFile file){
  UUID account=accounts.withAccount(user,AccountRole.AGENT,s->s.context().accountId());UUID id=UUID.randomUUID();
  String name=Objects.toString(file.getOriginalFilename(),"file").replace('\\','/');name=name.substring(name.lastIndexOf('/')+1).replaceAll("[\\p{Cntrl}]","").strip();if(name.isEmpty()||name.length()>255)throw new WorkspaceFeatureFailure(400,"Use a filename up to 255 characters.");
  final String filename=name;Path target=path(account,id);boolean stored=false;
  try{
   byte[] header;try(var input=file.getInputStream()){header=input.readNBytes(4096);}String mime=MediaRules.mime(type,filename,file.getSize(),header);
   Files.createDirectories(target.getParent());try(var input=file.getInputStream();var output=Files.newOutputStream(target,StandardOpenOption.CREATE_NEW)){
    byte[] buffer=new byte[65536];long total=0;int count;while((count=input.read(buffer))!=-1){total+=count;if(total>MediaRules.limit(type))throw new WorkspaceFeatureFailure(413,"The file exceeds its media limit.");output.write(buffer,0,count);}if(total!=file.getSize())throw new WorkspaceFeatureFailure(400,"The upload was incomplete. Try again.");
   }
   var result=accounts.withAccount(user,AccountRole.AGENT,s->{if(!s.context().accountId().equals(account))throw new WorkspaceFeatureFailure(403,"Workspace changed during upload.");s.jdbc().update("INSERT INTO public.automation_media(id,account_id,user_id,filename,media_type,mime_type,byte_size) VALUES(?,?,?,?,?,?,?)",id,account,user,filename,type,mime,file.getSize());return worker(s.jdbc(),account,id).asset();});stored=true;return result;
  }catch(IOException e){throw new WorkspaceFeatureFailure(503,"Unable to store the uploaded file. Check local storage.");}finally{if(!stored)try{Files.deleteIfExists(target);}catch(IOException ignored){}}
 }
}
