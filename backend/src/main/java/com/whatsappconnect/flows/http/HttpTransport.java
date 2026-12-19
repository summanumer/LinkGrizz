package com.whatsappconnect.flows.http;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;
import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.core5.http.io.entity.ByteArrayEntity;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.util.Timeout;
/** Every attempt resolves once, pins the actual socket, and retains normal TLS host validation. */
@Component
@Profile("database")
public class HttpTransport {
 private static final ExecutorService ATTEMPTS=Executors.newVirtualThreadPerTaskExecutor();
 private final DnsResolver source;
 private final java.util.function.Function<DnsResolver,org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager> managers;
 public HttpTransport(){this(org.apache.hc.client5.http.SystemDefaultDnsResolver.INSTANCE,HttpTransport::manager);}
 HttpTransport(DnsResolver source,java.util.function.Function<DnsResolver,org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager> managers){this.source=source;this.managers=managers;}
 private static org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager manager(DnsResolver resolver){
  return PoolingHttpClientConnectionManagerBuilder.create().setDnsResolver(resolver)
   .setDefaultConnectionConfig(ConnectionConfig.custom().setConnectTimeout(Timeout.ofSeconds(3)).setSocketTimeout(Timeout.ofSeconds(10)).build()).build();
 }
 public record Request(String method,String url,Map<String,String> headers,byte[] body) {
  public Request {headers=Map.copyOf(headers);body=body.clone();}
  @Override public byte[] body(){return body.clone();}
  @Override public String toString(){return "HTTP payload [redacted]";}
 }
 public record Response(int status,byte[] body,long durationMs,String contentType) {
  public Response {body=body.clone();}
  @Override public byte[] body(){return body.clone();}
  @Override public String toString(){return "HTTP payload [redacted]";}
 }
 public static final class TransportException extends RuntimeException {
  private final boolean retryable;
  public TransportException(String message){this(message,true);}
  public TransportException(String message,boolean retryable){super(message);this.retryable=retryable;}
  public boolean retryable(){return retryable;}
 }
 public Response execute(Request request,Map<String,String> signingHeaders) {
  long started=System.nanoTime();var active=new AtomicReference<HttpUriRequestBase>();
  var future=ATTEMPTS.submit(()->send(request,signingHeaders,active,started));
  try {return future.get(10,TimeUnit.SECONDS);}
  catch(TimeoutException e){cancel(active,future);throw new TransportException("The HTTP request timed out.");}
  catch(InterruptedException e){cancel(active,future);Thread.currentThread().interrupt();throw new TransportException("The HTTP request was interrupted.",false);}
  catch(ExecutionException e){if(e.getCause() instanceof TransportException safe)throw safe;throw new TransportException("The HTTP request could not be completed.");}
 }
 private static void cancel(AtomicReference<HttpUriRequestBase> active,Future<?> future){var r=active.get();if(r!=null)r.cancel();future.cancel(true);}
 private Response send(Request request,Map<String,String> signingHeaders,AtomicReference<HttpUriRequestBase> active,long started) {
  try {
   URI uri=HttpRules.url(request.url());String hostname=uri.getHost();
   if(!Set.of("GET","POST","PUT","PATCH","DELETE","HEAD","OPTIONS").contains(request.method())||request.body().length>HttpRules.MAX_BYTES)throw new TransportException("The HTTP request is invalid.",false);
   InetAddress[] pinned=source.resolve(hostname);
   requirePublic(pinned);
   if(Thread.currentThread().isInterrupted())throw new TransportException("The HTTP request timed out.");
   DnsResolver resolver=new DnsResolver(){
    public InetAddress[] resolve(String host)throws UnknownHostException {if(!hostname.equalsIgnoreCase(host))throw new UnknownHostException();return pinned.clone();}
    public String resolveCanonicalHostname(String host)throws UnknownHostException {if(!hostname.equalsIgnoreCase(host))throw new UnknownHostException();return hostname;}
   };
   try(var manager=managers.apply(resolver);
       var client=HttpClients.custom().setConnectionManager(manager).disableRedirectHandling().disableAutomaticRetries().disableCookieManagement().disableContentCompression()
        .setDefaultRequestConfig(RequestConfig.custom().setResponseTimeout(Timeout.ofSeconds(10)).setConnectionRequestTimeout(Timeout.ofSeconds(3)).build()).build()) {
    var outgoing=new HttpUriRequestBase(request.method(),uri);active.set(outgoing);
    if(Thread.currentThread().isInterrupted()){outgoing.cancel();throw new TransportException("The HTTP request timed out.");}
    // Revalidate even encrypted snapshots: callers cannot smuggle reserved wire headers.
    var headers=request.headers().entrySet().stream().map(e->new HttpConfig.Header(e.getKey(),e.getValue())).toList();
    int maximum=headers.stream().anyMatch(h->h.name().equalsIgnoreCase("Content-Type"))?21:20;
    HttpRules.validateHeaders(headers,maximum,false);
    request.headers().forEach(outgoing::setHeader);
    if(!signingHeaders.keySet().equals(Set.of("Idempotency-Key","X-WhatsApp-Connect-Id","X-WhatsApp-Connect-Timestamp","X-WhatsApp-Connect-Signature")))throw new TransportException("Request signing is required.",false);
    for(var e:signingHeaders.entrySet()){HttpRules.headerValue(e.getValue());outgoing.setHeader(e.getKey(),e.getValue());}
    if(!Set.of("GET","HEAD").contains(request.method()))outgoing.setEntity(new ByteArrayEntity(request.body(),ContentType.APPLICATION_JSON));
    return client.execute(outgoing,response->{
     var entity=response.getEntity();byte[] bytes=new byte[0];
     if(entity!=null){if(entity.getContentLength()>HttpRules.MAX_BYTES)throw new TransportException("The HTTP response exceeds 256 KiB.",false);try(var stream=entity.getContent()){bytes=stream.readNBytes(HttpRules.MAX_BYTES+1);}if(bytes.length>HttpRules.MAX_BYTES)throw new TransportException("The HTTP response exceeds 256 KiB.",false);}
     var ct=response.getFirstHeader("Content-Type");String contentType=ct==null?"":ct.getValue();
     // Content type is metadata only; avoid storing arbitrary unbounded remote header content.
     if(contentType.length()>255||contentType.chars().anyMatch(c->c<32||c==127))contentType="";
     return new Response(response.getCode(),bytes,TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-started),contentType);
    });
   }
  }catch(TransportException e){throw e;}catch(IllegalArgumentException e){throw new TransportException("The HTTP request is invalid.",false);}catch(Exception e){throw new TransportException("The HTTP request could not be completed.");}
 }
 static InetAddress[] resolvePublic(String host)throws UnknownHostException {
  InetAddress[] addresses=InetAddress.getAllByName(host);
  requirePublic(addresses);return addresses;
 }
 private static void requirePublic(InetAddress[] addresses){
  if(addresses==null||addresses.length==0||Arrays.stream(addresses).anyMatch(a->a==null||!isPublic(a)))throw new TransportException("This destination address is blocked.",false);
 }
 public static boolean isPublic(InetAddress address) {
  if(address.isAnyLocalAddress()||address.isLoopbackAddress()||address.isLinkLocalAddress()||address.isSiteLocalAddress()||address.isMulticastAddress())return false;
  byte[] b=address.getAddress();int a=b[0]&255,c=b[1]&255,d=b[2]&255;
  if(b.length==4)return !(a==0||a==10||a==127||a>=224||a==100&&c>=64&&c<=127||a==169&&c==254||a==172&&c>=16&&c<=31||a==192&&(c==168||c==0||c==88&&d==99)||a==198&&(c==18||c==19||c==51&&d==100)||a==203&&c==0&&d==113);
  // Restrict IPv6 to global unicast, excluding protocol assignments, documentation,
  // 6to4 and Teredo translation/tunnel ranges which can encapsulate private IPv4.
  if(b.length!=16||(a&0xe0)!=0x20)return false;
  if(a==0x20&&c==0x01&&(d<0x02||d==0x0d&&(b[3]&255)==0xb8))return false;
  if(a==0x20&&c==0x02||a==0x3f&&(c&0xf0)==0xf0)return false;
  return true;
 }
}
