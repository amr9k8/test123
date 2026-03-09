package com.adventnet.iam.security;

import com.zoho.waf.util.StringUtil;

public class HttpCookie implements Cloneable {
   String name = null;
   private String value = null;
   private String domain = null;
   private int maxAge = -1;
   private String path = null;
   private String priority = null;
   private boolean secure = false;
   private boolean httpOnly = false;
   private String sameSite = null;
   boolean encloseValueWithQuotes = false;

   public HttpCookie(String name, String value) {
      this.name = name;
      this.value = value;
   }

   public void setPath(String path) {
      this.path = path;
   }

   public void setDomain(String domain) {
      this.domain = domain;
   }

   public void setMaxAge(int maxAge) {
      this.maxAge = maxAge;
   }

   public void setSecure(boolean secure) {
      this.secure = secure;
   }

   public void setHttpOnly(boolean httpOnly) {
      this.httpOnly = httpOnly;
   }

   public boolean isSecure() {
      return this.secure;
   }

   public boolean isHttpOnly() {
      return this.httpOnly;
   }

   public void setSameSite(String flagValue) {
      this.sameSite = flagValue;
   }

   public String getSameSiteValue() {
      return this.sameSite;
   }

   public void setPriority(HttpCookie.PRIORITY priority) {
      this.priority = StringUtil.toLowerCase(priority.name());
   }

   public String generateCookie() {
      StringBuilder header = new StringBuilder();
      header.append(this.name);
      header.append('=');
      if (this.value != null && this.value.length() > 0) {
         if (this.encloseValueWithQuotes) {
            header.append('"');
            header.append(this.value);
            header.append('"');
         } else {
            header.append(this.value);
         }
      }

      if (this.maxAge > -1) {
         header.append(";Max-Age=");
         header.append(this.maxAge);
      }

      if (this.domain != null && this.domain.length() > 0) {
         header.append(";domain=");
         header.append(this.domain);
      }

      if (this.path != null && this.path.length() > 0) {
         header.append(";path=");
         header.append(this.path);
      }

      if (this.getSameSiteValue() != null) {
         header.append(";SameSite=");
         header.append(this.getSameSiteValue());
      }

      if (this.isSecure()) {
         header.append(";Secure");
      }

      if (this.isHttpOnly()) {
         header.append(";HttpOnly");
      }

      if (this.priority != null && !"medium".equalsIgnoreCase(this.priority)) {
         header.append(";priority=");
         header.append(this.priority);
      }

      return header.toString();
   }

   @Override
   public Object clone() throws CloneNotSupportedException {
      return super.clone();
   }

   public static enum PRIORITY {
      HIGH,
      MEDIUM,
      LOW;
   }

   public static enum SAMESITE {
      STRICT("Strict"),
      LAX("Lax"),
      NONE("None");

      private String value;

      private SAMESITE(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }
   }
}
