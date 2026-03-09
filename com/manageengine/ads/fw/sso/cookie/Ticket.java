package com.manageengine.ads.fw.sso.cookie;

import org.json.JSONArray;
import org.json.JSONObject;

public class Ticket {
   public Long userId = new Long(-1L);
   public Long loginId = new Long(-1L);
   public String loginName = "";
   public String domainName = "";
   public JSONArray roles = new JSONArray();
   public Long localeId = new Long(-1L);
   public String localeLanguage = "";
   public String localeCountry = "";
   public String ticket = "";
   public String applicationName = "";
   public boolean isDomainAuthentication = true;
   public boolean isValidTicket = false;
   public boolean isTwoFactorAuthenticated = false;
   public String serviceName = "";
   public Long validUpTo = new Long(-1L);
   public String hostName = "";
   public String ipAddress = "";
   public JSONObject properties = new JSONObject();

   @Override
   public String toString() {
      return "\n\tUserId = "
         + this.userId
         + "\n\tLogin Id = "
         + this.loginId
         + "\n\tLogin Name = "
         + this.loginName
         + "\n\tDomain Name = "
         + this.domainName
         + "\n\tRoles = "
         + this.roles
         + "\n\tLocale Id = "
         + this.localeId
         + "\n\tLocale Lanugage = "
         + this.localeLanguage
         + "\n\tLocale Country = "
         + this.localeCountry
         + "\n\tHost Name = "
         + this.hostName
         + "\n\tIP Address = "
         + this.ipAddress
         + "\n\tService Name = "
         + this.serviceName
         + "\n\tApplication Name = "
         + this.applicationName
         + "\n\tTicket = "
         + this.ticket
         + "\n\tValid Up To = "
         + this.validUpTo
         + "\n\tOther Properties = "
         + this.properties;
   }
}
