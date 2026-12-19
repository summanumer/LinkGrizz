package com.whatsappconnect.flows.http;
import com.sun.net.httpserver.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.assertj.core.api.Assertions.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.net.ssl.*;
import org.apache.hc.client5.http.*;
import org.apache.hc.client5.http.impl.io.*;
import org.apache.hc.client5.http.io.HttpClientConnectionOperator;
import org.apache.hc.client5.http.ssl.*;
import org.apache.hc.core5.http.config.RegistryBuilder;
import org.apache.hc.core5.http.protocol.HttpContext;
import org.apache.hc.core5.util.Timeout;
import org.apache.hc.client5.http.config.ConnectionConfig;
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HttpTransportTest {
 @TempDir static Path temp; SSLContext ssl;HttpsServer server;ExecutorService executor;
 final AtomicInteger resolutions=new AtomicInteger(),hits=new AtomicInteger(),followed=new AtomicInteger();
 final AtomicReference<String> received=new AtomicReference<>();
 @BeforeAll void certificates() throws Exception {
  Path keys=temp.resolve("tls.p12");String tool=Path.of(System.getProperty("java.home"),"bin",System.getProperty("os.name").startsWith("Windows")?"keytool.exe":"keytool").toString();
  var p=new ProcessBuilder(tool,"-genkeypair","-alias","controlled","-keyalg","RSA","-keysize","2048","-validity","2","-dname","CN=test.example.com","-ext","SAN=dns:test.example.com","-storetype","PKCS12","-keystore",keys.toString(),"-storepass","changeit","-keypass","changeit","-noprompt").redirectErrorStream(true).redirectOutput(temp.resolve("keytool.log").toFile()).start();
  assertThat(p.waitFor(30,TimeUnit.SECONDS)).isTrue();assertThat(p.exitValue()).isZero();
  var ks=KeyStore.getInstance("PKCS12");try(var in=Files.newInputStream(keys)){ks.load(in,"changeit".toCharArray());}
  var km=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());km.init(ks,"changeit".toCharArray());
  var tm=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());tm.init(ks);
  ssl=SSLContext.getInstance("TLS");ssl.init(km.getKeyManagers(),tm.getTrustManagers(),null);
 }
 @BeforeEach void start() throws Exception {
  resolutions.set(0);hits.set(0);followed.set(0);received.set(null);
  server=HttpsServer.create(new InetSocketAddress("127.0.0.1",0),0);server.setHttpsConfigurator(new HttpsConfigurator(ssl));executor=Executors.newVirtualThreadPerTaskExecutor();server.setExecutor(executor);
  server.createContext("/echo",e->{hits.incrementAndGet();received.set(e.getRequestMethod()+"|"+e.getRequestHeaders().getFirst("X-Test")+"|"+e.getRequestHeaders().getFirst("Idempotency-Key")+"|"+new String(e.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));byte[] b="plain response".getBytes(StandardCharsets.UTF_8);e.getResponseHeaders().set("Content-Type","text/plain");e.sendResponseHeaders(200,b.length);e.getResponseBody().write(b);e.close();});
  server.createContext("/empty",e->{e.sendResponseHeaders(204,-1);e.close();});
  server.createContext("/bad",e->{e.sendResponseHeaders(503,-1);e.close();});
  server.createContext("/redirect",e->{e.getResponseHeaders().set("Location","https://test.example.com/followed");e.sendResponseHeaders(302,-1);e.close();});
  server.createContext("/followed",e->{followed.incrementAndGet();e.sendResponseHeaders(200,-1);e.close();});
  server.createContext("/large",e->{e.sendResponseHeaders(200,0);try{e.getResponseBody().write(new byte[HttpRules.MAX_BYTES+1]);}finally{e.close();}});
  server.createContext("/slow",e->{e.sendResponseHeaders(200,0);try{for(int i=0;i<20;i++){e.getResponseBody().write('x');e.getResponseBody().flush();Thread.sleep(700);}}catch(Exception ignored){}finally{e.close();}});
  server.start();
 }
 @AfterEach void stop(){server.stop(0);executor.shutdownNow();}
 private DnsResolver source(boolean mixed){return new DnsResolver(){public InetAddress[] resolve(String host)throws UnknownHostException{resolutions.incrementAndGet();return mixed?new InetAddress[]{InetAddress.getByName("8.8.8.8"),InetAddress.getByName("127.0.0.1")}:new InetAddress[]{InetAddress.getByName("8.8.8.8")};}public String resolveCanonicalHostname(String h){return h;}};}
 private HttpTransport transport(boolean mixed){return new HttpTransport(source(mixed),pinned->new PoolingHttpClientConnectionManagerBuilder(){
  @Override protected HttpClientConnectionOperator createConnectionOperator(SchemePortResolver ports,DnsResolver dns,TlsSocketStrategy tls){
   return new DefaultHttpClientConnectionOperator(proxy->new Socket(){
    @Override public void connect(SocketAddress endpoint,int timeout)throws IOException {
     // Assert the real connection operator received only the pinned public answer;
     // the socket adapter routes that one address to this controlled local TLS server.
     var remote=(InetSocketAddress)endpoint;if(!remote.getAddress().getHostAddress().equals("8.8.8.8"))throw new IOException("Unexpected destination");
     super.connect(new InetSocketAddress("127.0.0.1",server.getAddress().getPort()),timeout);
    }
   },ports,dns,RegistryBuilder.<TlsSocketStrategy>create().register("https",new DefaultClientTlsStrategy(ssl)).build());
  }
 }.setDnsResolver(pinned).setDefaultConnectionConfig(ConnectionConfig.custom().setConnectTimeout(Timeout.ofSeconds(3)).setSocketTimeout(Timeout.ofSeconds(10)).build()).build());}
 private HttpTransport.Request request(String method,String host,String path){return new HttpTransport.Request(method,"https://"+host+path,Map.of("X-Test","literal"),"{\"a\":1}".getBytes(StandardCharsets.UTF_8));}
 private Map<String,String> signing(){return HttpSigning.headers("whsec_test",null,UUID.fromString("00000000-0000-0000-0000-000000000001"),Instant.ofEpochSecond(123),"{\"a\":1}".getBytes(StandardCharsets.UTF_8));}
 @Test void pinsActualSocketAndPreservesExactMethodHeadersAndBody(){
  var response=transport(false).execute(request("PATCH","test.example.com","/echo"),signing());
  assertThat(response.status()).isEqualTo(200);assertThat(new String(response.body(),StandardCharsets.UTF_8)).isEqualTo("plain response");
  assertThat(received.get()).isEqualTo("PATCH|literal|00000000-0000-0000-0000-000000000001|{\"a\":1}");assertThat(resolutions).hasValue(1);
 }
 @Test void twentyConfiguredHeadersPermitAutomaticJsonContentType(){
  var headers=new ArrayList<HttpConfig.Header>();for(int i=0;i<20;i++)headers.add(new HttpConfig.Header("X-Header-"+i,"value"));
  var c=new HttpConfig("POST","https://test.example.com/echo",headers,"custom","{}",false,List.of(),"ok","bad");
  assertThat(transport(false).execute(HttpRules.prepare(c,Map.of(),Map.of()),signing()).status()).isEqualTo(200);
 }
 @Test void retainsTlsHostnameVerificationAndSanitizesFailures(){
  assertThatThrownBy(()->transport(false).execute(request("GET","wrong.example.com","/echo?secret=private"),signing())).isInstanceOf(HttpTransport.TransportException.class).hasMessageNotContaining("private").hasMessageNotContaining("wrong.example");assertThat(hits).hasValue(0);
 }
 @Test void rejectsMixedPublicPrivateDnsBeforeOpeningSocket(){
  assertThatThrownBy(()->transport(true).execute(request("GET","test.example.com","/echo"),signing())).hasMessageContaining("blocked");assertThat(hits).hasValue(0);
 }
 @Test void returnsEmptyNonJsonAndNonSuccessStatusesWithoutRedirectOrRetry(){
  var t=transport(false);assertThat(t.execute(request("GET","test.example.com","/empty"),signing()).body()).isEmpty();
  assertThat(t.execute(request("GET","test.example.com","/bad"),signing()).status()).isEqualTo(503);
  assertThat(t.execute(request("GET","test.example.com","/redirect"),signing()).status()).isEqualTo(302);assertThat(followed).hasValue(0);
 }
 @Test void policyFailuresAreNotRetryable(){
  try{transport(true).execute(request("GET","test.example.com","/echo"),signing());fail("Expected blocked destination");}catch(HttpTransport.TransportException e){assertThat(e.retryable()).isFalse();}
 }
 @Test void boundsChunkedResponseBody(){assertThatThrownBy(()->transport(false).execute(request("GET","test.example.com","/large"),signing())).hasMessageContaining("256 KiB");}
 @Test void enforcesTotalBudgetEvenWhenResponseKeepsTrickling(){long start=System.nanoTime();assertThatThrownBy(()->transport(false).execute(request("GET","test.example.com","/slow"),signing())).hasMessageContaining("timed out");assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)).isBetween(9000L,12000L);}
}
