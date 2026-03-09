package com.zoho.waf.api.auth;

public class SystemPrincipal extends WAFPrincipal {
   protected String systemID;
   protected String remoteServiceName;

   public SystemPrincipal(Token token, String systemID, String remoteServiceName) {
      super(token);
      this.systemID = systemID;
      this.remoteServiceName = remoteServiceName;
   }

   public String getSystemID() {
      return this.systemID;
   }

   public String getRemoteServiceName() {
      return this.remoteServiceName;
   }

   @Override
   public String getName() {
      return PRINCIPAL_TYPE.SYSTEM.name();
   }
}
