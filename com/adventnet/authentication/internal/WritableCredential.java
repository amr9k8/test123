package com.adventnet.authentication.internal;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class WritableCredential implements Serializable {
   String domainName = null;
   private Long userId = new Long(-1L);
   private Long loginId = new Long(-1L);
   private Long accountId = new Long(-1L);
   private Object sessionId = new Long(-1L);
   private String loginName = null;
   private String serviceName = null;
   private String hostName = null;
   private List roles = new ArrayList();
   private String timeZone = null;
   private String countryCode = null;
   private String langCode = null;
   private Long localeId = null;
   private transient Hashtable hashTable = new Hashtable();
   private String authRuleName = null;

   public void setDomainName(String domainName) {
      this.domainName = domainName;
   }

   public String getDomainName() {
      return this.domainName;
   }

   public void setUserId(Long userId) {
      this.userId = userId;
   }

   public Long getUserId() {
      return this.userId;
   }

   public void setLoginId(Long loginId) {
      this.loginId = loginId;
   }

   public Long getLoginId() {
      return this.loginId;
   }

   public void setAccountId(Long accountId) {
      this.accountId = accountId;
   }

   public Long getAccountId() {
      return this.accountId;
   }

   public void setSessionId(Object sessionid) {
      this.sessionId = sessionid;
   }

   public Object getSessionId() {
      return this.sessionId;
   }

   public void setLoginName(String loginName) {
      this.loginName = loginName;
   }

   public String getLoginName() {
      return this.loginName == null ? "unknown" : this.loginName;
   }

   public void setServiceName(String serviceName) {
      this.serviceName = serviceName;
   }

   public String getServiceName() {
      return this.serviceName;
   }

   public void setHostName(String hostName) {
      this.hostName = hostName;
   }

   public String getHostName() {
      return this.hostName == null ? "unknown" : this.hostName;
   }

   public void addRole(String roleName) {
      if (!this.roles.contains(roleName)) {
         this.roles.add(roleName);
      }
   }

   public void addRoles(List roleList) {
      if (roleList != null) {
         this.roles.addAll(roleList);
      }
   }

   public void removeRole(String roleName) {
      this.roles.remove(roleName);
   }

   public void removeRoles(List roleList) {
      if (roleList != null) {
         this.roles.removeAll(roleList);
      }
   }

   public List getRoles() {
      return this.roles;
   }

   public void setTimeZone(String timezone) {
      this.timeZone = timezone;
   }

   public TimeZone getTimeZone() {
      return this.timeZone != null ? TimeZone.getTimeZone(this.timeZone) : TimeZone.getDefault();
   }

   public void setCountryCode(String code) {
      this.countryCode = code;
   }

   public void setLangCode(String code) {
      this.langCode = code;
   }

   public Locale getLocale() {
      return this.countryCode != null && this.langCode != null ? new Locale(this.langCode, this.countryCode) : Locale.getDefault();
   }

   public void setLocaleId(Long localeID) {
      this.localeId = localeID;
   }

   public Long getLocaleId() {
      return this.localeId == null ? -1L : this.localeId;
   }

   public void addToHashTable(Object key, Object value) {
      this.hashTable.put(key, value);
   }

   public Object getFromHashTable(Object key) {
      return this.hashTable.get(key);
   }

   public String getAuthRuleName() {
      return this.authRuleName;
   }

   public void setAuthRuleName(String authRuleName) {
      this.authRuleName = authRuleName;
   }

   @Override
   public String toString() {
      StringBuffer strBuffer = new StringBuffer();
      strBuffer.append("WritableCredential : [");
      strBuffer.append("\n\tUserId      : " + this.userId);
      strBuffer.append("\n\tLoginId     : " + this.loginId);
      strBuffer.append("\n\tAccountId   : " + this.accountId);
      strBuffer.append("\n\tSessionId   : " + this.sessionId);
      strBuffer.append("\n\tLocaleId    : " + this.localeId);
      strBuffer.append("\n\tServiceName : " + this.serviceName);
      strBuffer.append("\n\tTimeZone    : " + this.timeZone);
      strBuffer.append("\n\tLocale      : " + this.langCode + "/" + this.countryCode);
      strBuffer.append("\n\tHostName    : " + this.hostName);
      strBuffer.append("\n\tUserRoles   : " + this.getRoles());
      strBuffer.append("\n\tHashtable  : " + this.hashTable + " ]");
      return strBuffer.toString();
   }
}
