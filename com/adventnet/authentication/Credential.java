package com.adventnet.authentication;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class Credential implements Serializable {
   private Long userId = new Long(-1L);
   private Long loginId = new Long(-1L);
   private Long accountId = new Long(-1L);
   private Object sessionId = null;
   private Long localeId = new Long(-1L);
   private String loginName = null;
   private String serviceName = null;
   private String hostName = null;
   private TimeZone timeZone = null;
   private String domainName = null;
   private Locale locale = null;
   private List roles = new ArrayList();
   private String authRuleName = "Authenticator";

   public Credential() {
   }

   /** @deprecated */
   public Credential(
      Long userid,
      Long loginid,
      Long accountid,
      Long sessionId,
      Long localeId,
      String loginname,
      String servicename,
      String hostname,
      TimeZone timezone,
      Locale locale,
      List roleList
   ) {
      this(userid, loginid, accountid, sessionId, localeId, loginname, servicename, hostname, timezone, locale, roleList, null);
   }

   /** @deprecated */
   public Credential(
      Long userid,
      Long loginid,
      Long accountid,
      Long sessionId,
      Long localeId,
      String loginname,
      String servicename,
      String hostname,
      TimeZone timezone,
      Locale locale,
      List roleList,
      String domainname
   ) {
      this.userId = userid;
      this.loginId = loginid;
      this.accountId = accountid;
      this.sessionId = sessionId;
      this.localeId = localeId;
      this.loginName = loginname;
      this.serviceName = servicename;
      this.hostName = hostname;
      this.timeZone = timezone;
      this.locale = locale;
      this.roles = roleList;
      this.domainName = domainname;
   }

   public Credential(
      Long userid,
      Long loginid,
      Long accountid,
      Object sessionId,
      Long localeId,
      String loginname,
      String servicename,
      String hostname,
      TimeZone timezone,
      Locale locale,
      List roleList,
      String domainname
   ) {
      this.userId = userid;
      this.loginId = loginid;
      this.accountId = accountid;
      this.sessionId = sessionId;
      this.localeId = localeId;
      this.loginName = loginname;
      this.serviceName = servicename;
      this.hostName = hostname;
      this.timeZone = timezone;
      this.locale = locale;
      this.roles = roleList;
      this.domainName = domainname;
   }

   public String getDomainName() {
      return this.domainName;
   }

   public Long getUserId() {
      return this.userId;
   }

   public Long getLoginId() {
      return this.loginId;
   }

   public Long getAccountId() {
      return this.accountId;
   }

   public Object getSessionId() {
      return this.sessionId;
   }

   public Long getLocaleId() {
      return this.localeId;
   }

   public String getLoginName() {
      return this.loginName == null ? "unknown" : this.loginName;
   }

   public String getServiceName() {
      return this.serviceName;
   }

   public String getHostName() {
      return this.hostName == null ? "unknown" : this.hostName;
   }

   public List getRoles() {
      List toReturn = new ArrayList();
      toReturn.addAll(this.roles);
      return toReturn;
   }

   public TimeZone getUserTimeZone() {
      return this.timeZone;
   }

   public Locale getUserLocale() {
      return this.locale;
   }

   public boolean isEmpty() {
      return this.userId == -1L && this.loginId == -1L && this.accountId == -1L;
   }

   @Override
   public String toString() {
      StringBuffer strBuffer = new StringBuffer();
      if (this.isEmpty()) {
         strBuffer.append("Credential : []");
      } else {
         strBuffer.append("Credential : [");
         strBuffer.append("\n\tUserId      : " + this.userId);
         strBuffer.append("\n\tLoginId     : " + this.loginId);
         strBuffer.append("\n\tAccountId   : " + this.accountId);
         strBuffer.append("\n\tSessionId   : " + this.sessionId);
         strBuffer.append("\n\tLocaleId    : " + this.localeId);
         strBuffer.append("\n\tServiceName : " + this.serviceName);
         strBuffer.append("\n\tHostName    : " + this.hostName);
         strBuffer.append("\n\tUserRoles   : " + this.roles);
         strBuffer.append("\n\tTimeZone    : " + this.timeZone);
         strBuffer.append("\n\tLocale      : " + this.locale);
         strBuffer.append("]");
      }

      return strBuffer.toString();
   }

   public void setAuthRuleName(String name) {
      this.authRuleName = name;
   }

   public String getAuthRuleName() {
      return this.authRuleName;
   }
}
