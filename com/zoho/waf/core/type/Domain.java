package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.DomainDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.DomainUtil;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.Map;

public class Domain implements DomainDefinition {
   protected Map<Component, ParsedObject> parsedComponents;
   protected final String domain;
   private String tld;
   private String sld;
   private String lld;
   private Boolean isInternal;
   private Boolean isTrusted;

   public Domain(String domain) {
      this.domain = domain;
   }

   public Domain(String domain, String tld, String sld, String lld) {
      this.domain = domain;
      this.tld = tld;
      this.sld = sld;
      this.lld = lld;
   }

   @Override
   public Object getValue() {
      return this.domain;
   }

   @Override
   public String getTLD() {
      return this.tld;
   }

   @Override
   public String getSLD() {
      return this.sld;
   }

   @Override
   public String getLLD() {
      return this.lld;
   }

   @Override
   public boolean isInternal() {
      if (this.isInternal == null) {
         try {
            this.isInternal = DomainUtil.isInternal(this.domain);
         } catch (UnknownHostException var2) {
            return false;
         }
      }

      return this.isInternal;
   }

   @Override
   public boolean isTrusted() {
      return this.isTrusted;
   }

   @Override
   public boolean isMalicious() {
      return false;
   }

   @Override
   public String toString() {
      Object value = this.getValue();
      return value != null ? value.toString() : null;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      if (this.parsedComponents == null) {
         this.parsedComponents = new HashMap<>();
      }

      this.parsedComponents.put(component, componentValue);
   }

   public String getDomain() {
      return this.domain;
   }
}
