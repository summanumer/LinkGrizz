package com.whatsappconnect.flows;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class QuestionRulesTest {
 @Test void validatesAndNormalizesTypedAnswers(){
  assertThat(QuestionRules.answer("email"," maya@example.com ",List.of())).isEqualTo("maya@example.com");
  assertThat(QuestionRules.answer("phone","+92 (300) 123-4567",List.of())).isEqualTo("923001234567");
  assertThat(QuestionRules.answer("number","-12.50",List.of())).isEqualTo("-12.50");
  assertThat(QuestionRules.answer("choice","Yes",List.of("Yes","No"))).isEqualTo("Yes");
  for(String kind:List.of("email","phone","number","choice"))assertThatThrownBy(()->QuestionRules.answer(kind,"invalid",List.of("Yes"))).isInstanceOf(IllegalArgumentException.class);
  assertThatThrownBy(()->QuestionRules.answer("number","1e9",List.of())).isInstanceOf(IllegalArgumentException.class);
  assertThatThrownBy(()->QuestionRules.answer("text"," ",List.of())).isInstanceOf(IllegalArgumentException.class);
 }
}
