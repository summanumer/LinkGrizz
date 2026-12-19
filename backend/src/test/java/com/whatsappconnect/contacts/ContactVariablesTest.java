package com.whatsappconnect.contacts;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class ContactVariablesTest {
 @Test void replacesLiterallyOnceAndBoundsExpandedContent(){
  var values=Map.of("contact.first_name","Sam $1 \\ {{custom.order}}","custom.order","123");
  ContactVariables.validate("Hello {{ contact.first_name }} #{{custom.order}}",Set.of("order"));
  assertThat(ContactVariables.render("Hello {{ contact.first_name }} #{{custom.order}}",values,100)).isEqualTo("Hello Sam $1 \\ {{custom.order}} #123");
  assertThat(ContactVariables.render("{{contact.email}}",values,100)).isEmpty();
  assertThatThrownBy(()->ContactVariables.render("{{contact.first_name}}",values,2)).hasMessageContaining("too long");
  assertThatThrownBy(()->ContactVariables.validate("{{custom.secret}}",Set.of())).hasMessageContaining("existing");
  assertThatThrownBy(()->ContactVariables.validate("{{contact.first_name",Set.of())).hasMessageContaining("placeholder");
 }
}
