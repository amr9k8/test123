package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.office365;

import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.oauth.OAuthGrant;
import com.manageengine.ads.fw.oauth.exception.OAuthException;
import com.manageengine.ads.fw.oauth.token.Token;
import com.manageengine.ads.fw.oauth.token.TokenRequest;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.iamapps.server.IDMConstants;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.HttpURLConnection;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPatch;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class Office365Handler extends IDMBasePasswordSyncAppImpl {
   Office365Authentication ofauth = new Office365Authentication();
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private JSONObject host;
   private JSONObject status;
   private ProcessBuilder pb;
   Process p;
   boolean closed = false;
   PrintWriter writer;
   PowerShellStreamHandler outStream;
   PowerShellStreamHandler errStream;
   String operation;
   static String PowershellExeCmd = "x86".equalsIgnoreCase(System.getProperty("os.arch"))
      ? "C:\\Windows\\Sysnative\\WindowsPowerShell\\v1.0\\powershell.exe"
      : "powershell.exe";
   private String appName = "office365";

   public Office365Handler() {
      this.host = null;
      this.status = new JSONObject();
   }

   public Office365Handler(String appName) {
      this.host = null;
      this.status = new JSONObject();
      this.appName = appName;
   }

   Office365Handler(String[] commandList) {
      this.pb = new ProcessBuilder(commandList);

      try {
         this.p = this.pb.start();
      } catch (IOException var4) {
         throw new RuntimeException("Cannot execute PowerShell.exe", var4);
      }

      this.writer = new PrintWriter(new OutputStreamWriter(new BufferedOutputStream(this.p.getOutputStream())), true);
      this.outStream = new PowerShellStreamHandler(this.p.getInputStream(), System.out);
      this.errStream = new PowerShellStreamHandler(this.p.getErrorStream(), System.out);
      Thread outThread = new Thread(this.outStream);
      Thread errThread = new Thread(this.errStream);
      outThread.start();
      errThread.start();
   }

   public void execute(String command) {
      if (!this.closed) {
         this.writer.println(command);
         this.writer.flush();
      } else {
         throw new IllegalStateException("Power console has been closed.");
      }
   }

   public void close() throws IOException {
      try {
         this.execute("exit");
         this.p.waitFor();
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
      }
   }

   private String getUserName(String userName, String domain) {
      if (!StrUtil.isValidEmailID(userName)) {
         userName = userName + "@" + domain;
      }

      return userName;
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      return this.ofauth.authenticate(details);
   }

   public JSONObject getCredentials(JSONObject appConfigParams) {
      JSONObject clientCredential = new JSONObject();
      clientCredential.put("TENANT_ID", appConfigParams.optString("TENANT_ID"));
      clientCredential.put("CLIENT_KEY", appConfigParams.optString("CLIENT_ID"));
      clientCredential.put("SECRET_KEY", appConfigParams.optString("CLIENT_SECRET"));
      JSONObject credentials = new JSONObject();
      credentials.put("CREDENTIAL_JSON", clientCredential);
      credentials.put("TYPE", "OAUTH2");
      credentials.put("TENANT_ID", appConfigParams.optString("TENANT_ID"));
      credentials.put("AZURE_AUTHENTICATION_TYPE", appConfigParams.optString("AZURE_AUTHENTICATION_TYPE"));
      return credentials;
   }

   public void passwordOps(JSONObject details) {
      this.host = details;

      try {
         String endUserName = details.optString("END_USER_NAME", null);
         String hostName = details.optString("DOMAIN_NAME", "");
         Boolean isAutoLinked = details.optBoolean("IS_AUTO_LINKING_ENABLED");
         String appAttribName = details.optString("MAPPED_APP_ATTRIBUTE", "");
         String endUserNewPassword = details.optString("NEW_PASSWORD", "");
         String authType = details.optString("AZURE_AUTHENTICATION_TYPE");
         if (!isAutoLinked) {
            endUserName = this.getUserName(endUserName, hostName);
         }

         logger.log(Level.INFO, "Mapped Attribute name for the provider is::{0} ", appAttribName);
         if (authType.equals("PASS_AUTH")) {
            endUserName = StrUtil.queryEscape(endUserName);
            String userName = details.optString("USER_NAME", null);
            String password = details.optString("PASSWORD", null);
            userName = this.getUserName(userName, hostName);
            this.passwordOps(endUserName, endUserNewPassword, userName, password, appAttribName);
         } else {
            String accessToken = details.optString("ACCESS_TOKEN", null);
            String accessTokenExpTime = details.optString("ACCESS_TOKEN_EXP", null);
            boolean generateNewToken = true;
            Token token = null;
            if (accessTokenExpTime != null && accessToken != null) {
               token = new Token(accessToken, null, Long.parseLong(accessTokenExpTime));
               if (token.isValid()) {
                  generateNewToken = false;
               }
            }

            if (generateNewToken) {
               JSONObject credentials = this.getCredentials(details);
               credentials.put("grant_type", "client_credentials");
               credentials.put("scope", IDMConstants.MICROSOFT_OAUTH_DEFAULT_SCOPE.get(details.optString("AZURE_ENVIRONMENT", "AzureCloud")));
               credentials.put("environment", details.optString("AZURE_ENVIRONMENT", "AzureCloud"));
               token = this.getAccessToken(credentials);
               accessToken = token.getAccessToken();
            }

            this.passwordOps(endUserName, endUserNewPassword, accessToken, appAttribName, details);
            if (generateNewToken && this.status.has("sSTATUS")) {
               Long moduleBit = IDMAppHandler.getModuleBitValue("PASSWORD_SYNC");
               IDMAppHandler.setAppConfigParam(details.getLong("APP_CONFIG_ID"), "ACCESS_TOKEN", accessToken, moduleBit);
               IDMAppHandler.setAppConfigParam(details.getLong("APP_CONFIG_ID"), "ACCESS_TOKEN_EXP", String.valueOf(token.getAccessTokenExpiry()), moduleBit);
            }
         }
      } catch (Exception var13) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + "." + this.operation + "_failure");
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var13);
      }
   }

   private void passwordOps(String endUserName, String endUserNewPassword, String adminUserName, String adminUserPassword, String appAttribName) throws Exception {
      Office365Handler pc = null;
      Boolean isScriptExecuted = false;

      try {
         pc = new Office365Handler(new String[]{PowershellExeCmd, "-NoExit", "-Command", "-"});
         String scriptText = "import-module MSOnline\r\n$Username = "
            + IDMCommonUtil.encodePSParam(adminUserName)
            + "\r\n$Password = ConvertTo-SecureString -AsPlainText "
            + IDMCommonUtil.encodePSParam(adminUserPassword)
            + " -Force\r\n$Livecred = New-Object System.Management.Automation.PSCredential $Username, $Password\r\nConnect-MsolService -Credential $Livecred\r\n$userAppAttribute = "
            + IDMCommonUtil.encodePSParam(appAttribName)
            + "\r\n$upn = (Get-Msoluser -SearchString "
            + IDMCommonUtil.encodePSParam(endUserName)
            + " | where-Object {$_.$userAppAttribute -eq "
            + IDMCommonUtil.encodePSParam(endUserName)
            + "}).UserPrincipalName\r\nSet-MsolUserPassword -userprincipalname $upn -NewPassword "
            + IDMCommonUtil.encodePSParam(endUserNewPassword)
            + " -ForceChangePassword $false";
         pc.execute(scriptText);
         isScriptExecuted = true;
      } catch (Exception var13) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + "." + this.operation + "_failure");
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var13);
      } finally {
         pc.close();
         if (isScriptExecuted) {
            if (pc.errStream.output == null) {
               this.status.put("sSTATUS", "idm.nonad.pwdsync." + this.appName + "." + this.operation + "_success");
            } else if (pc.errStream.output != null) {
               String error_msg = pc.errStream.output.replace(endUserNewPassword, "****");
               logger.log(Level.INFO, "PasswordOperation-Office 365 pc.errStream.output ::{0} ", error_msg);
               if (!pc.errStream.output.contains("no valid module file") && !pc.errStream.output.contains("Module is not configured properly")) {
                  if (!pc.errStream.output.contains("User Not Found")
                     && !pc.errStream.output.contains("UserNotFound")
                     && (!pc.errStream.output.contains("nullSet-MsolUserPassword") || !pc.errStream.output.contains("InvalidData"))) {
                     if (pc.errStream.output.contains("InvalidArgument")) {
                        this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".multiple_accounts_matched");
                     } else if (pc.errStream.output.contains("InvalidPasswordWeakException")
                        || pc.errStream.output.contains("You must choose a strong password ")) {
                        this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".password_complex_mismatch");
                     } else if (pc.errStream.output.contains("You cannot reset a password for a federated user")) {
                        this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + "." + this.operation + "_failed_federated_user");
                     } else {
                        this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + "." + this.operation + "_failure");
                     }
                  } else {
                     this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".user_not_found");
                  }
               } else {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".power_shell_error");
               }
            }
         }
      }
   }

   public void passwordOps(String endUserName, String endUserNewPassword, String accessToken, String appAttribName, JSONObject details) throws IOException {
      CloseableHttpResponse response = null;
      CloseableHttpClient httpClient = null;

      try {
         try {
            if (!appAttribName.equalsIgnoreCase("userPrincipalName")) {
               JSONArray userUPNValues = this.getUserUPNValue(endUserName, accessToken, appAttribName);
               if (userUPNValues.length() > 1) {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".multiple_accounts_matched");
                  return;
               }

               if (userUPNValues.length() == 0) {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".user_not_found");
                  return;
               }

               endUserName = ((JSONObject)userUPNValues.get(0)).optString("userPrincipalName");
            }

            String endpoint = IDMConstants.MICROSOFT_OAUTH_USER_ENDPOINT.get(details.optString("AZURE_ENVIRONMENT", "AzureCloud")) + "/" + endUserName;
            httpClient = HttpClients.createDefault();
            HttpPatch httpPatch = new HttpPatch(endpoint);
            httpPatch.setHeader("Authorization", "Bearer " + accessToken);
            httpPatch.setHeader("Content-Type", "application/json");
            String jsonPayload = String.format("{\"passwordProfile\": {\"password\": \"%s\", \"forceChangePasswordNextSignIn\": false}}", endUserNewPassword);
            httpPatch.setEntity(new StringEntity(jsonPayload));
            response = httpClient.execute(httpPatch);
         } catch (Exception var20) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + "." + this.operation + "_failure");
            logger.log(Level.SEVERE, "Exception :: ", (Throwable)var20);
         }
      } finally {
         if (response != null) {
            int statusCode = response.getStatusLine().getStatusCode();
            if (statusCode == 204) {
               this.status.put("sSTATUS", "idm.nonad.pwdsync." + this.appName + "." + this.operation + "_success");
            } else {
               JSONObject responseJson = response.getEntity() != null ? new JSONObject(EntityUtils.toString(response.getEntity())) : null;
               logger.log(Level.SEVERE, "Response " + responseJson);
               this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + "." + this.operation + "_failure");
               if (responseJson != null && responseJson.has("error")) {
                  responseJson = responseJson.optJSONObject("error");
                  String errorCode = responseJson.optString("code", null);
                  String errorMsg = responseJson.optString("message", null);
                  if (errorCode == null
                     || !errorCode.equalsIgnoreCase("Request_ResourceNotFound")
                        && !errorCode.equalsIgnoreCase("ResourceUnavailable")
                        && !errorCode.equalsIgnoreCase("ResourceNotFound")
                        && !errorCode.equalsIgnoreCase("InvalidResource")) {
                     if (errorMsg != null && errorMsg.contains("Please provide a different password")) {
                        this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".password_complex_mismatch");
                     }
                  } else {
                     this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".user_not_found");
                  }
               }
            }

            response.close();
            httpClient.close();
         }
      }
   }

   public String executeEndpoint(String accessToken, String endpoint) throws Exception {
      try {
         HttpURLConnection connection = ADSURLConnection.openADSURLConnection(endpoint);
         connection.setRequestMethod("GET");
         connection.setRequestProperty("Authorization", "Bearer " + accessToken);
         connection.setRequestProperty("Accept", "application/json");
         int responseCode = connection.getResponseCode();
         if (responseCode == 200) {
            return RestAPIUtil.getString(connection.getInputStream());
         } else {
            String errorResponse = RestAPIUtil.getString(connection.getErrorStream());
            logger.log(Level.INFO, "Error while fetching user details :: " + errorResponse);
            return null;
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error while fetching user details :: " + var6.getMessage());
         throw var6;
      }
   }

   private JSONArray getUserUPNValue(String endUserName, String accessToken, String appAttribName) throws Exception {
      try {
         String filterQuery = String.format("%s eq '%s'", appAttribName, endUserName);
         String endpoint = String.format(
            IDMConstants.MICROSOFT_OAUTH_USER_ENDPOINT + "?$filter=%s&$select=userPrincipalName",
            URLEncoder.encode(filterQuery, StandardCharsets.UTF_8.toString())
         );
         String responseString = this.executeEndpoint(accessToken, endpoint);
         if (responseString != null) {
            JSONObject jsonObject = new JSONObject(responseString);
            if (jsonObject.has("value")) {
               return jsonObject.getJSONArray("value");
            }
         }

         return null;
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getUserUPNValue :: ", (Throwable)var8);
         throw var8;
      }
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
      this.operation = "password_reset";
      this.passwordOps(details);
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
      this.operation = "password_change";
      this.passwordOps(details);
   }

   @Deprecated
   @Override
   public boolean connectAccount(JSONObject details) throws Exception {
      Office365Handler pc = null;
      boolean isScriptExecuted = false;

      try {
         this.setProxySettings();
         String domain = (String)details.get("DOMAIN_NAME");
         String email = (String)details.get("USER_NAME");
         String password = (String)details.get("PASSWORD");
         email = this.getUserName(email, domain);
         pc = new Office365Handler(new String[]{PowershellExeCmd, "-NoExit", "-Command", "-"});
         String scriptText = "import-module MSOnline\r\n$Username = "
            + IDMCommonUtil.encodePSParam(email)
            + "\r\n$Password = ConvertTo-SecureString -AsPlainText "
            + IDMCommonUtil.encodePSParam(password)
            + " -Force\r\n$Livecred = New-Object System.Management.Automation.PSCredential $Username, $Password\r\nConnect-MsolService -Credential $Livecred\r\n";
         pc.execute(scriptText);
         isScriptExecuted = true;
      } catch (Exception var11) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.office365.connect_internal_error");
         if (var11.getMessage().equalsIgnoreCase("INVALID_PROXY_SETTINGS")) {
            this.status.put("eSTATUS", "idm.iamapps.pwdsync.error.proxy_error_message");
         }

         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var11);
      } finally {
         pc.close();
         if (isScriptExecuted) {
            if (pc.errStream.output == null) {
               return true;
            }

            if (pc.errStream.output != null) {
               logger.log(Level.INFO, "ConnectAccount-Office 365 pc.errStream.output ::{0} ", pc.errStream.output);
               if (pc.errStream.output.contains("no valid module file") || pc.errStream.output.contains("Module is not configured properly")) {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".power_shell_error");
               } else if (pc.errStream.output.contains("Your password must be changed")) {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".invalid_credential");
               } else {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".invalid_credential");
               }
            } else {
               this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".invalid_credential");
            }
         }
      }

      throw new Office365Exception((String)this.status.get("eSTATUS"));
   }

   public JSONObject getStatus() {
      try {
         if (this.status.has("eSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("eSTATUS") + "_message");
         } else if (this.status.has("sSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("sSTATUS") + "_message");
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var2);
      }

      return this.status;
   }

   @Override
   public void unlockUser(JSONObject details) throws Exception {
      Office365Handler pc = new Office365Handler(new String[]{PowershellExeCmd, "-NoExit", "-Command", "-"});
      this.host = details;

      try {
         String userName = (String)details.get("USER_NAME");
         String adminPassword = (String)details.get("PASSWORD");
         String endUserName = (String)details.get("END_USER_NAME");
         String hostName = (String)details.get("DOMAIN_NAME");
         Boolean isAutoLinked = details.optBoolean("IS_AUTO_LINKING_ENABLED");
         String appAttribName = (String)details.get("MAPPED_APP_ATTRIBUTE");
         userName = this.getUserName(userName, hostName);
         if (!isAutoLinked) {
            endUserName = this.getUserName(endUserName, hostName);
         }

         logger.log(Level.INFO, "Mapped Attribute name for the provider is::{0}", appAttribName);
         String scriptText = "import-module MSOnline\r\n$Username = "
            + IDMCommonUtil.encodePSParam(userName)
            + "\r\n$Password = ConvertTo-SecureString -AsPlainText "
            + IDMCommonUtil.encodePSParam(adminPassword)
            + " -Force\r\n$Livecred = New-Object System.Management.Automation.PSCredential $Username, $Password\r\nConnect-MsolService -Credential $Livecred\r\n$userAppAttribute = "
            + IDMCommonUtil.encodePSParam(appAttribName)
            + "\r\n Get-MsolUser -EnabledFilter DisabledOnly | where-object {$_.$userAppAttribute -eq "
            + IDMCommonUtil.encodePSParam(endUserName)
            + "}";
         pc.execute(scriptText);
         if (pc.errStream.output == null) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".user_ac_not_locked");
         } else if (pc.errStream.output != null) {
            logger.log(Level.INFO, "unlockUser-Office 365 pc.errStream.output ::{0} ", pc.errStream.output);
            if (pc.errStream.output.contains("User Not Found") || pc.errStream.output.contains("UserNotFound") || pc.errStream.output.contains("InvalidData")) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".user_not_found");
            } else if (pc.errStream.output.contains("InvalidArgument")) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".multiple_accounts_matched");
            } else {
               this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".unlock_failure");
            }
         } else if (this.outStream.output != null) {
            this.outStream.output = null;
            this.errStream.output = null;
            pc = new Office365Handler(new String[]{PowershellExeCmd, "-NoExit", "-Command", "-"});
            scriptText = "import-module MSOnline\r\n$Username = "
               + IDMCommonUtil.encodePSParam(userName)
               + "\r\n$Password = ConvertTo-SecureString -AsPlainText "
               + IDMCommonUtil.encodePSParam(adminPassword)
               + " -Force\r\n$Livecred = New-Object System.Management.Automation.PSCredential $Username, $Password\r\nConnect-MsolService -Credential $Livecred\r\n$userAppAttribute = "
               + IDMCommonUtil.encodePSParam(appAttribName)
               + "\r\n$upn = (Get-MsolUser | Where-Object {$_.$userAppAttribute -eq "
               + IDMCommonUtil.encodePSParam(endUserName)
               + "}).UserPrincipalName\r\n set-MsolUser -Userprincipalname $upn -BlockCredential $false";
            pc.execute(scriptText);
            if (pc.errStream.output == null) {
               this.status.put("sSTATUS", "idm.nonad.pwdsync." + this.appName + ".user_unlocked");
            } else {
               this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".unlock_failure");
            }
         } else {
            this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".unlock_failure");
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var13);
         this.status.put("eSTATUS", "idm.nonad.pwdsync." + this.appName + ".unlock_failure");
      } finally {
         pc.close();
      }
   }

   public Token getAccessToken(JSONObject credentialJson) throws Office365Exception {
      try {
         String[] params = new String[]{credentialJson.optString("TENANT_ID")};
         OAuthGrant oAuthGrant = new OAuthGrant(credentialJson.optString("grant_type"));
         BaseCredential oauth2Cred = CredentialHandler.getCustomCredential(credentialJson);
         TokenRequest tokenRequest = new TokenRequest(credentialJson.optString("environment"), oauth2Cred, oAuthGrant, params);
         if (credentialJson.has("additionalURLParams")) {
            tokenRequest.setAdditionalURLParams(credentialJson.optJSONObject("additionalURLParams"));
         }

         if (credentialJson.has("redirectUri")) {
            tokenRequest.setRedirectUri(credentialJson.getString("redirectUri"));
         }

         if (credentialJson.has("scope")) {
            tokenRequest.setScope(credentialJson.getString("scope"));
         }

         return tokenRequest.getToken();
      } catch (OAuthException var6) {
         String errorMessage = var6.getMessage();
         if (errorMessage.contains("invalid_client") || errorMessage.contains("unauthorized_client") || errorMessage.contains("invalid_request")) {
            errorMessage = "idm.nonad.pwdsync." + this.appName + ".error.invalid_client_request";
         } else if (errorMessage.contains("login.microsoftonline.com")) {
            errorMessage = "idm.nonad.pwdsync." + this.appName + ".error.network_error";
         } else {
            errorMessage = "idm.nonad.pwdsync." + this.appName + ".connect_internal_error";
         }

         throw new Office365Exception(errorMessage);
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }
}
