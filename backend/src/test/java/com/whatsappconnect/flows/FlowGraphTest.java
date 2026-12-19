package com.whatsappconnect.flows;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class FlowGraphTest {
    @Test void unicodeKeywordMatchingDoesNotMatchInsideOtherWords(){
        assertThat(FlowGraph.matches("HI please",List.of("hi"),"has_word")).isTrue();
        assertThat(FlowGraph.matches("this",List.of("hi"),"has_word")).isFalse();
        assertThat(FlowGraph.matches("مرحبا بك",List.of("مرحبا"),"has_word")).isTrue();
        assertThat(FlowGraph.matches("check my order status",List.of("order status"),"contains")).isTrue();
        assertThat(FlowGraph.matches(" hello ",List.of("HELLO"),"exact")).isTrue();
    }
    @Test void executionFollowsConnectionsNotNodeArrayOrderAndRejectsDisconnectedNodes(){
        var start=new FlowGraph.Node("start","start","","b",0,0);var a=new FlowGraph.Node("a","send_message","second","end",0,0);var b=new FlowGraph.Node("b","send_message","first","a",0,0);var end=new FlowGraph.Node("end","end","","",0,0);
        assertThat(FlowGraph.executable(List.of(end,a,start,b))).containsExactly("first","second");
        assertThatThrownBy(()->FlowGraph.executable(List.of(start,a,end))).isInstanceOf(FlowFailure.class);
    }
}
