package com.whatsappconnect.flows;
import java.util.*;
import org.junit.jupiter.api.Test;
import com.whatsappconnect.flows.runtime.ReplyAction;
import static org.assertj.core.api.Assertions.*;
class LinkButtonResolutionTest {
 @Test void permitsNavigationAnchorsAndHttpsPorts(){LinkButtonRules.url("https://example.com/#pricing");LinkButtonRules.url("https://example.com:8443/shop");for(String url:List.of("http://example.com","javascript:alert(1)","https://localhost./","https://127.0.0.1/","https://user:pass@example.com/")){assertThatThrownBy(()->LinkButtonRules.url(url)).hasMessageContaining("HTTPS");}}
 @Test void validatesExpandedValuesAndAllowsAnEmptyOptionalFooter(){
  var node=new FlowGraph.Node("link","send_link_button","Hi {{contact.first_name}}","end",0,0,null,new FlowGraph.LinkButton("Open link","{{custom.url}}","{{custom.note}}"));
  var reply=ReplyAction.resolve(node,Map.of("contact.first_name","Maya","custom.url","https://example.com/shop"));assertThat(reply.type()).isEqualTo("cta_url");assertThat(reply.text()).isEqualTo("Hi Maya");assertThat(reply.footer()).isEmpty();
  assertThatThrownBy(()->ReplyAction.resolve(node,Map.of())).hasMessageContaining("HTTPS");
  assertThatThrownBy(()->ReplyAction.resolve(node,Map.of("custom.url","https://example.com","custom.note","x".repeat(61)))).hasMessageContaining("too long");
  assertThatThrownBy(()->LinkButtonRules.resolved("x".repeat(1025),"Open","https://example.com","")).hasMessageContaining("1024");
 }
}
