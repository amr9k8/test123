package com.manageengine.idmf.fw.authentication.adapter;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public interface IDMAuthenticationAdapter {
   IDMAuthenticationAdapter getInstance(IDMAuthenticationAdapter... var1);

   boolean isUserExists(String var1);

   boolean verifyUser(String var1) throws Exception;

   boolean isValidAccount(String var1);

   boolean isIDMAConfigured(String var1);

   boolean isCurrentUserInSession();

   boolean verifyIDMA(String var1) throws Exception;

   String getServiceUrl() throws Exception;

   boolean handlePersistence(String var1);

   void syncUserToIDMA(Long[] var1, boolean var2) throws Exception;

   String handleIDMAuthentication(boolean var1, String var2, String var3, String var4, String var5) throws Exception;

   String handleIDMAuthentication(boolean var1, String var2, String var3, String var4, String var5, boolean var6) throws Exception;

   String getRelayState();

   String getBaseLoginRedirectUrl(String var1) throws Exception;

   String getBaseLoginRedirectUrl(String var1, boolean var2) throws Exception;

   boolean isAccountConfiguredForIDMAuthn(String var1, Long var2) throws Exception;

   boolean isAccountConfiguredForIDMAuthn(String var1) throws Exception;

   HttpServletRequest getHttpRequest() throws Exception;

   void generateResponse(JSONObject var1, JSONObject var2) throws Exception;

   int getSamlSessionTimeout() throws Exception;

   int getDefaultSamlCertValidity() throws Exception;
}
