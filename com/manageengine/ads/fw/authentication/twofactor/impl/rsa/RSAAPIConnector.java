package com.manageengine.ads.fw.authentication.twofactor.impl.rsa;

import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.security.CipherUtil;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import java.io.OutputStreamWriter;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.MalformedURLException;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class RSAAPIConnector implements RSAConnector {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static final int NEW_PIN_REQUIRED = 5;
   private static final String API_INITIALIZE_ENDPOINT = "/mfa/v1_1/authn/initialize";
   private static final String API_VERIFY_ENDPOINT = "/mfa/v1_1/authn/verify";
   HttpSession session;
   String rsaUserName;
   JSONObject rsaAuthStatus;
   JSONObject rsaPinData;
   JSONObject rsaConfigData;

   public RSAAPIConnector() {
   }

   public RSAAPIConnector(JSONObject rsaStatus, String rsaUserName) {
      this.rsaConfigData = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_RSA_AUTHENTICATOR");
      this.rsaAuthStatus = rsaStatus;
      this.rsaUserName = rsaUserName;
   }

   @Override
   public void test(JSONObject testApiParams) throws Exception {
      String host = testApiParams.optString("AUTH_MANAGER_HOST_NAME");
      String port = testApiParams.optString("API_PORT_NO");
      String clientId = testApiParams.optString("CLIENT_ID");
      Boolean isHmacEnabled = testApiParams.optBoolean("IS_API_HMAC_ENABLED");
      String accessKey = testApiParams.optString("API_ACCESS_KEY");
      String accessId = testApiParams.optString("API_ACCESS_ID");
      if (!host.equals("") && !port.equals("") && !clientId.equals("") && !accessKey.equals("") && (!isHmacEnabled || !accessId.equals(""))) {
         try {
            InetAddress address = InetAddress.getByName(host);
            Socket socket = new Socket(address, Integer.parseInt(port));
            socket.close();
         } catch (Exception var14) {
            throw new Exception("ads.admin.logon_settings.tfa_settings.rsa_authenticator.api.alert_host_or_port_mismatch");
         }

         String messageId = UUID.randomUUID().toString();
         JSONObject apiRequest = new JSONObject();
         apiRequest.put("subjectName", "test_rsa_securid_api");
         JSONObject context = new JSONObject();
         context.put("authnAttemptId", "");
         context.put("messageId", messageId);
         context.put("inResponseTo", "");
         apiRequest.put("context", context);

         try {
            JSONObject responseForRequest = this.sendAPIRequest("/mfa/v1_1/authn/initialize", apiRequest, testApiParams);
            JSONObject contextFromResponse = responseForRequest.getJSONObject("context");
            String inResponseTo = contextFromResponse.getString("inResponseTo");
            if (!messageId.equals(inResponseTo)) {
               throw new Exception("Possibility of Replay Attack has been detected!");
            }
         } catch (UnknownHostException var15) {
            throw new Exception("ads.admin.logon_settings.tfa_settings.rsa_authenticator.api.alert_unknownhost");
         } catch (MalformedURLException var16) {
            throw new Exception("ads.admin.logon_settings.tfa_settings.rsa_authenticator.api.alert_invalid_host_or_port");
         } catch (ConnectException var17) {
            throw new Exception("ads.admin.logon_settings.tfa_settings.rsa_authenticator.api.alert_host_or_port_mismatch");
         } catch (Exception var18) {
            if ("401".equals(var18.getMessage())) {
               throw new Exception("ads.admin.logon_settings.tfa_settings.rsa_authenticator.api.alert_unauthorized");
            } else {
               logger.log(Level.SEVERE, "RSAAPIConnector :: test :: Exception", (Throwable)var18);
               throw new Exception("ads.admin.logon_settings.tfa_settings.rsa_authenticator.api.alert_test_failed_unexpected");
            }
         }
      } else {
         throw new Exception("ads.admin.logon_settings.tfa_settings.rsa_authenticator.api.invalid_input");
      }
   }

   private String getAPIClientKey(String requestURI, JSONObject requestJSONPayload, String accessId, String accessKey) throws Exception {
      String clientKeyHmac = "";
      String requestBodyHash = CipherUtil.getSHA512Hash(String.valueOf(requestJSONPayload));
      String dateString = TimeUtil.getRFC2822FormattedDateTimeString();
      String msgToHmac = "POST\n" + requestBodyHash + "\n" + requestURI + "\n" + dateString + "\n" + accessId;

      try {
         return CipherUtil.getHmacSHA256Hash(msgToHmac, accessKey);
      } catch (Exception var10) {
         throw new Exception("ads.common.error.internal_error");
      }
   }

   private JSONObject sendAPIRequest(String apiEndPoint, JSONObject requestJSONPayload, JSONObject rsaConfigData) throws Exception {
      String host = rsaConfigData.optString("AUTH_MANAGER_HOST_NAME");
      String port = rsaConfigData.optString("API_PORT_NO");
      Boolean isHmacEnabled = rsaConfigData.optBoolean("IS_API_HMAC_ENABLED");
      String accessKey = rsaConfigData.optString("API_ACCESS_KEY");
      String accessId = rsaConfigData.optString("API_ACCESS_ID");
      String uri = "https://" + host + ":" + port;
      String url = uri + apiEndPoint;
      String dateString = TimeUtil.getRFC2822FormattedDateTimeString();
      String payload = requestJSONPayload.toString();
      HttpURLConnection connection = null;
      OutputStreamWriter oSW = null;

      JSONObject var17;
      try {
         String clientKey = isHmacEnabled ? this.getAPIClientKey(apiEndPoint, requestJSONPayload, accessId, accessKey) : accessKey;
         connection = ADSURLConnection.openADSURLConnection(url);
         connection.setRequestMethod("POST");
         connection.setRequestProperty("Content-Type", "application/json");
         connection.setRequestProperty("Accept", "application/json");
         connection.setRequestProperty("client-key", clientKey);
         connection.setRequestProperty("Date", dateString);

         try {
            oSW = new OutputStreamWriter(connection.getOutputStream());
            oSW.write(payload);
            oSW.flush();
            int responseCode = connection.getResponseCode();
            if (responseCode == 401) {
               throw new Exception("401");
            }

            var17 = new JSONObject(RestAPIUtil.getString(connection.getInputStream()));
         } catch (Exception var27) {
            throw var27;
         }
      } catch (Exception var28) {
         throw var28;
      } finally {
         try {
            if (oSW != null) {
               oSW.close();
            }
         } catch (Exception var26) {
            throw var26;
         }
      }

      return var17;
   }

   private JSONObject getRequestPayload(String methodId, String clientId, String messageId, String code) {
      JSONObject tfaProviderProps = new JSONObject(this.rsaAuthStatus.toString());
      String authnAttemptId = tfaProviderProps.has("RSA_AUTH_SESSION_OBJECTS")
         ? tfaProviderProps.getJSONObject("RSA_AUTH_SESSION_OBJECTS").getString("authnAttemptId")
         : "";
      String inResponseTo = tfaProviderProps.has("RSA_AUTH_SESSION_OBJECTS")
         ? tfaProviderProps.getJSONObject("RSA_AUTH_SESSION_OBJECTS").getString("messageId")
         : "";
      JSONObject apiRequest = new JSONObject();
      apiRequest.put("clientId", clientId);
      apiRequest.put("subjectName", this.rsaUserName);
      JSONArray subjectCredentials = new JSONArray();
      JSONObject subjectCredential = new JSONObject();
      subjectCredential.put("methodId", methodId);
      JSONArray collectedInputs = new JSONArray();
      JSONObject collectedInput = new JSONObject();
      collectedInput.put("name", methodId);
      collectedInput.put("value", code);
      collectedInputs.put(collectedInput);
      subjectCredential.put("collectedInputs", collectedInputs);
      subjectCredentials.put(subjectCredential);
      apiRequest.put("subjectCredentials", subjectCredentials);
      JSONObject context = new JSONObject();
      context.put("authnAttemptId", authnAttemptId);
      context.put("messageId", messageId);
      context.put("inResponseTo", inResponseTo);
      apiRequest.put("context", context);
      return apiRequest;
   }

   private JSONObject handleRequest(String method, String code) throws Exception {
      String clientId = this.rsaConfigData.optString("CLIENT_ID");
      String accessKey = CipherUtil.decrypt(this.rsaConfigData.optString("API_ACCESS_KEY"));
      String accessId = CipherUtil.decrypt(this.rsaConfigData.optString("API_ACCESS_ID"));
      JSONObject rsaConfiguration = new JSONObject(this.rsaConfigData.toString());
      rsaConfiguration.put("API_ACCESS_KEY", accessKey);
      rsaConfiguration.put("API_ACCESS_ID", accessId);
      JSONObject rsaPinData = new JSONObject();
      JSONObject tfaProviderProps = new JSONObject(this.rsaAuthStatus.toString());
      String apiEndPoint = tfaProviderProps.has("RSA_AUTH_SESSION_OBJECTS") ? "/mfa/v1_1/authn/verify" : "/mfa/v1_1/authn/initialize";
      String messageIdForRequest = UUID.randomUUID().toString();
      JSONObject requestJSONPayload = this.getRequestPayload(method, clientId, messageIdForRequest, code);
      String finalStatus = "ACCESS_DENIED";
      JSONObject responseForRequest = this.sendAPIRequest(apiEndPoint, requestJSONPayload, rsaConfiguration);
      JSONObject context = responseForRequest.getJSONObject("context");
      String inResponseTo = context.getString("inResponseTo");
      if (!messageIdForRequest.equals(inResponseTo)) {
         logger.log(Level.SEVERE, "RSAAPIConnector :: handleChange :: Exception", "Possibility of Replay Attack has been detected!");
         throw new Exception();
      } else {
         String status = (String)responseForRequest.get("attemptResponseCode");
         boolean isPinMethod = "SECURID_NEWPIN".equals(method) || "SECURID_SYSTEM_GENERATED_PIN".equals(method);
         if (isPinMethod) {
            JSONArray credentialValidationResults = responseForRequest.getJSONArray("credentialValidationResults");
            JSONObject credentialValidationResult = (JSONObject)credentialValidationResults.get(0);
            String methodResponseCode = credentialValidationResult.getString("methodResponseCode");
            finalStatus = methodResponseCode.equals("SUCCESS") ? "PIN_ACCEPTED" : "PIN_REJECTED";
         }

         if ("SUCCESS".equals(status)) {
            finalStatus = "ACCESS_OK";
         } else if ("CHALLENGE".equals(status)) {
            JSONArray requiredMethods = ((JSONObject)responseForRequest.getJSONObject("challengeMethods").getJSONArray("challenges").get(0))
               .getJSONArray("requiredMethods");
            JSONObject requiredMethod = (JSONObject)requiredMethods.get(0);
            String methodId = requiredMethod.getString("methodId");
            JSONObject contextFromResponse = responseForRequest.getJSONObject("context");
            String authnAttemptId = contextFromResponse.getString("authnAttemptId");
            String messageIdFromResponse = contextFromResponse.getString("messageId");
            JSONObject rsaAuthSessionObjs = new JSONObject();
            rsaAuthSessionObjs.put("authnAttemptId", authnAttemptId);
            rsaAuthSessionObjs.put("messageId", messageIdFromResponse);
            this.rsaAuthStatus.put("RSA_AUTH_SESSION_OBJECTS", rsaAuthSessionObjs);
            if ("SECURID_NEWPIN".equals(methodId)) {
               JSONObject version = (JSONObject)requiredMethod.getJSONArray("versions").get(0);
               JSONArray methodAttributes = version.getJSONArray("methodAttributes");
               boolean isSystemGeneratedPin = methodAttributes.getJSONObject(0).getString("value").equals("true");
               if (isSystemGeneratedPin) {
                  rsaPinData.put("isSystemGeneratedPin", isSystemGeneratedPin);
               } else {
                  JSONObject prompt = version.getJSONObject("prompt");
                  rsaPinData.put("MIN_LEN", prompt.getInt("minLength"));
                  rsaPinData.put("MAX_LEN", prompt.getInt("maxLength"));
                  rsaPinData.put("IS_ALPHA_NUMERIC", methodAttributes.getJSONObject(1).getString("value").equals("REQUIRE_ALPHANUM"));
                  rsaPinData.put("PIN_ALPHABETIC_CHAR_COUNT", methodAttributes.getJSONObject(2).getString("value"));
                  rsaPinData.put("PIN_NUMERIC_CHAR_COUNT", methodAttributes.getJSONObject(3).getString("value"));
               }

               finalStatus = "NEW_PIN_REQUIRED";
            } else if ("SECURID_NEXT_TOKENCODE".equals(methodId)) {
               finalStatus = "NEXT_CODE_REQUIRED";
            } else if ("SECURID_SYSTEM_GENERATED_PIN".equals(methodId)) {
               JSONArray methodAttributes = ((JSONObject)requiredMethod.getJSONArray("versions").get(0)).getJSONArray("methodAttributes");
               String systemGeneratedPin = methodAttributes.getJSONObject(1).getString("value");
               rsaPinData.put("systemGeneratedPin", systemGeneratedPin);
               finalStatus = "NEW_PIN_REQUIRED";
            }
         }

         JSONObject responseJson = new JSONObject();
         responseJson.put("status", finalStatus);
         responseJson.put("session", this.session);
         if (!rsaPinData.keySet().isEmpty()) {
            responseJson.put("rsaPinData", rsaPinData);
         }

         return responseJson;
      }
   }

   @Override
   public RSAConnector.RSAAuthnStatus setPin(String pin) throws Exception {
      JSONObject statusJSON = this.handleRequest("SECURID_NEWPIN", pin);
      return RSAConnector.RSAAuthnStatus.valueOf(statusJSON.getString("status"));
   }

   @Override
   public RSAConnector.RSAAuthnStatus verifyPasscode(String passCode) throws Exception {
      JSONObject statusJSON = this.handleRequest("SECURID", passCode);
      RSAConnector.RSAAuthnStatus status = RSAConnector.RSAAuthnStatus.valueOf(statusJSON.getString("status"));
      if (statusJSON.has("rsaPinData")) {
         JSONObject rsaPinData = statusJSON.getJSONObject("rsaPinData");
         this.rsaPinData = rsaPinData;
      }

      return status;
   }

   @Override
   public RSAConnector.RSAAuthnStatus verifyNextPasscode(String nextCode) throws Exception {
      JSONObject statusJSON = this.handleRequest("SECURID_NEXT_TOKENCODE", nextCode);
      return RSAConnector.RSAAuthnStatus.valueOf(statusJSON.getString("status"));
   }

   @Override
   public void clearAuthnSession() {
      this.rsaAuthStatus.remove("RSA_AUTH_SESSION_OBJECTS");
      this.rsaAuthStatus.remove("INTEG_TYPE");
   }

   @Override
   public void handlePinChange(HttpSession session, JSONObject rsaStatus) throws Exception {
      if (this.rsaPinData.has("systemGeneratedPin")) {
         String pinGenerated = this.rsaPinData.getString("systemGeneratedPin");
         JSONObject statusJSON = this.handleRequest("SECURID_SYSTEM_GENERATED_PIN", pinGenerated);
         RSAConnector.RSAAuthnStatus status = RSAConnector.RSAAuthnStatus.valueOf(statusJSON.getString("status"));
         this.clearAuthnSession();
         rsaStatus.put("STATUS", status);
         if (status.equals(RSAConnector.RSAAuthnStatus.PIN_ACCEPTED)) {
            this.rsaPinData = new JSONObject();
            this.rsaPinData.put("SYSTEM_PIN", pinGenerated);
            rsaStatus.put("PASS_CODE_POLICY", this.rsaPinData);
            rsaStatus.put("ERROR_STATUS", true);
            throw new LoginException("ads.login.twofactor.rsa_system_pin_accepted");
         } else {
            rsaStatus.put("ERROR_STATUS", false);
            throw new LoginException("ads.login.twofactor.rsa_system_pin_not_accepted");
         }
      } else if (this.rsaPinData != null) {
         rsaStatus.put("PASS_CODE_POLICY", this.rsaPinData);
         rsaStatus.put("STATUS", RSAConnector.RSAAuthnStatus.NEW_PIN_REQUIRED);
         rsaStatus.put("ERROR_STATUS", true);
         session.setAttribute("TFA_RSA_AUTHENTICATOR", rsaStatus);
         throw new LoginException("ads_login_twofactor_rsa_new_pin_required");
      }
   }
}
