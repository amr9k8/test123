package com.manageengine.ads.fw.authentication.twofactor;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSTwoFactorAuthenticatorImpl implements ADSTwoFactorAuditInterface, ADSTwoFactorInterface {
   private static final String MACRO_ATTRIBUTES = "[{\"SERVER_VALUE\":\"userName\",\"CLIENT_VALUE\":\"userName\"},{\"SERVER_VALUE\":\"confirmCode\",\"CLIENT_VALUE\":\"confirmCode\"},{\"SERVER_VALUE\":\"givenName\",\"CLIENT_VALUE\":\"givenName\"},{\"SERVER_VALUE\":\"sn\",\"CLIENT_VALUE\":\"sn\"},{\"SERVER_VALUE\":\"initials\",\"CLIENT_VALUE\":\"initials\"},{\"SERVER_VALUE\":\"displayName\",\"CLIENT_VALUE\":\"displayName\"},{\"SERVER_VALUE\":\"userPrincipalName\",\"CLIENT_VALUE\":\"userPrincipalName\"},{\"SERVER_VALUE\":\"sAMAccountName\",\"CLIENT_VALUE\":\"sAMAccountName\"},{\"SERVER_VALUE\":\"distinguishedName\",\"CLIENT_VALUE\":\"distinguishedName\"},{\"SERVER_VALUE\":\"mail\",\"CLIENT_VALUE\":\"mail\"}]";

   @Override
   public void updateAuditDetails(HttpServletRequest request, String loginName, String domainName, String modeName, Boolean isSuccess, String statusMessage) {
   }

   @Override
   public void updateConfigAuditDetails(HttpServletRequest request, String loginName, String domainName, JSONObject auditDetails) {
   }

   @Override
   public JSONArray getMacroAttributes() throws Exception {
      return new JSONArray(
         "[{\"SERVER_VALUE\":\"userName\",\"CLIENT_VALUE\":\"userName\"},{\"SERVER_VALUE\":\"confirmCode\",\"CLIENT_VALUE\":\"confirmCode\"},{\"SERVER_VALUE\":\"givenName\",\"CLIENT_VALUE\":\"givenName\"},{\"SERVER_VALUE\":\"sn\",\"CLIENT_VALUE\":\"sn\"},{\"SERVER_VALUE\":\"initials\",\"CLIENT_VALUE\":\"initials\"},{\"SERVER_VALUE\":\"displayName\",\"CLIENT_VALUE\":\"displayName\"},{\"SERVER_VALUE\":\"userPrincipalName\",\"CLIENT_VALUE\":\"userPrincipalName\"},{\"SERVER_VALUE\":\"sAMAccountName\",\"CLIENT_VALUE\":\"sAMAccountName\"},{\"SERVER_VALUE\":\"distinguishedName\",\"CLIENT_VALUE\":\"distinguishedName\"},{\"SERVER_VALUE\":\"mail\",\"CLIENT_VALUE\":\"mail\"}]"
      );
   }
}
