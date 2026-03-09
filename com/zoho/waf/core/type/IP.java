package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.IPDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.IPUtil;
import java.net.InetAddress;
import java.util.logging.Logger;

public abstract class IP implements IPDefinition {
   private static final Logger LOGGER = Logger.getLogger(IP.class.getName());
   protected String ipValue;
   private InetAddress inetAddress;
   private Boolean isInternal;
   private Boolean isTrusted;
   private Boolean isIPv4;
   private long ipv4AsLong = -1L;

   public IP(String ipValue) {
      this.ipValue = ipValue;
   }

   public InetAddress getInetAddress() {
      if (this.inetAddress == null) {
         this.inetAddress = IPUtil.parseAddress(this.ipValue);
      }

      return this.inetAddress;
   }

   @Override
   public boolean isInternal() {
      if (this.isInternal == null) {
         this.isInternal = IPUtil.isPrivateIP(this.ipValue);
      }

      return this.isInternal;
   }

   @Override
   public abstract boolean isBot();

   @Override
   public abstract boolean isTor();

   @Override
   public abstract boolean isMalicious();

   @Override
   public abstract boolean isProxy();

   public boolean isAnonymous() {
      return this.isProxy() || this.isBot();
   }

   public boolean isIPv4() {
      if (this.isIPv4 == null) {
         this.isIPv4 = IPUtil.isValidIPv4(this.ipValue);
      }

      return this.isIPv4;
   }

   public long getIPv4AsLong() {
      if (this.ipv4AsLong == -1L && this.isIPv4()) {
         this.ipv4AsLong = IPUtil.ipToLong(this.ipValue);
      }

      return this.ipv4AsLong;
   }

   @Override
   public Object getValue() {
      return this.ipValue;
   }

   @Override
   public String toString() {
      Object value = this.getValue();
      return value != null ? value.toString() : null;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      return null;
   }
}
