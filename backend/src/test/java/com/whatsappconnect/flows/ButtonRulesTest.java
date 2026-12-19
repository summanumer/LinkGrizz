package com.whatsappconnect.flows;
import java.util.*;import org.junit.jupiter.api.Test;import static org.assertj.core.api.Assertions.*;
class ButtonRulesTest {
 @Test void limitsReplyLabels(){ButtonRules.labels(List.of("Sales","Support"));assertThatThrownBy(()->ButtonRules.labels(List.of())).isInstanceOf(RuntimeException.class);assertThatThrownBy(()->ButtonRules.labels(List.of("A","B","C","D"))).isInstanceOf(RuntimeException.class);assertThatThrownBy(()->ButtonRules.labels(List.of("A","A"))).isInstanceOf(RuntimeException.class);assertThatThrownBy(()->ButtonRules.labels(List.of("x".repeat(21)))).isInstanceOf(RuntimeException.class);}
}
