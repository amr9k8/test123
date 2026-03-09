package com.manageengine.adssp.server.mfa.authenticators.rsa;

import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.adssp.server.mfa.authenticators.RSAAuthenticator;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.OutputStreamWriter;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.MalformedURLException;
import java.net.Socket;
import java.net.UnknownHostException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class RSAAPIConnector implements RSAConnector {
   private static Logger logger = Logger.getLogger(RSAAPIConnector.class.getName());
   private static final String API_INITIALIZE_ENDPOINT = "/mfa/v1_1/authn/initialize";
   private static final String API_VERIFY_ENDPOINT = "/mfa/v1_1/authn/verify";
   HttpSession session;
   String rsaUserName;
   private JSONObject rsaPinData;
   private JSONObject rsaConfigData;
   private JSONObject rsaAuthSessionObject;

   public RSAAPIConnector() {
   }

   public RSAAPIConnector(Long policyId, JSONObject sessionObject, String rsaUserName) {
      this.rsaAuthSessionObject = sessionObject;
      this.rsaConfigData = RSAAuthenticator.getServerProps(policyId);
      this.rsaUserName = rsaUserName;
   }

   @Override
   public void test(JSONObject testApiParams) throws Exception {
      String host = testApiParams.optString("RESTAPI_AUTH_MANAGER_HOST_NAME");
      String port = testApiParams.optString("RESTAPI_PORT_NO");
      String clientId = testApiParams.optString("RESTAPI_CLIENT_ID");
      Boolean isHmacEnabled = testApiParams.optBoolean("RESTAPI_IS_HMAC_ENABLED");
      testApiParams.put("RESTAPI_IS_HMAC_ENABLED", isHmacEnabled);
      String accessKey = testApiParams.optString("RESTAPI_ACCESS_KEY");
      String accessId = testApiParams.optString("RESTAPI_ACCESS_ID");
      if (StringUtil.isValidHostName(host)
         && !StringUtil.isEmpty(port)
         && StringUtil.isValidHostName(clientId)
         && !StringUtil.isEmpty(accessKey)
         && (!isHmacEnabled || !StringUtil.isEmpty(accessId))) {
         try {
            InetAddress address = InetAddress.getByName(host);
            Socket socket = new Socket(address, Integer.parseInt(port));
            socket.close();
         } catch (Exception var14) {
            throw new Exception("adssp.configuration.mfa.authenticators.rsa.restapi.alert_host_or_port_mismatch");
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
            throw new Exception("adssp.configuration.mfa.authenticators.rsa.restapi.alert_unknownhost");
         } catch (MalformedURLException var16) {
            throw new Exception("adssp.configuration.mfa.authenticators.rsa.restapi.alert_invalid_host_or_port");
         } catch (ConnectException var17) {
            throw new Exception("adssp.configuration.mfa.authenticators.rsa.restapi.alert_host_or_port_mismatch");
         } catch (Exception var18) {
            if ("unauthorized".equals(var18.getMessage())) {
               throw new Exception("adssp.configuration.mfa.authenticators.rsa.restapi.alert_unauthorized");
            } else {
               logger.log(Level.SEVERE, "RSAAPIConnector :: test :: Exception", (Throwable)var18);
               throw new Exception("adssp.configuration.mfa.authenticators.rsa.restapi.alert_test_failed_unexpected");
            }
         }
      } else {
         throw new Exception("adssp.configuration.mfa.authenticators.rsa.restapi.invalid_input");
      }
   }

   private String getAPIClientKey(String requestURI, String dateString, JSONObject requestJSONPayload, String accessId, String accessKey) throws Exception {
      String clientKeyHmac = "";
      String requestBodyHash = SecurityHandler.getSHA512Hash(String.valueOf(requestJSONPayload));
      String msgToHmac = "POST\n" + requestBodyHash + "\n" + requestURI + "\n" + dateString + "\n" + accessId;

      try {
         return SecurityHandler.getHmacSHA256Hash(msgToHmac, accessKey);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "RSAAPIConnector :: getAPIClientKey :: Exception", (Throwable)var10);
         throw new Exception("adssp.common.error.internal_error");
      }
   }

   public static String getRFC2822FormattedDateTimeString() throws Exception {
      Date date = new Date();
      SimpleDateFormat rfc2822DateFormat = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH);
      rfc2822DateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
      return rfc2822DateFormat.format(date);
   }

   private JSONObject sendAPIRequest(String apiEndPoint, JSONObject requestJSONPayload, JSONObject rsaConfigData) throws Exception {
      String host = rsaConfigData.optString("RESTAPI_AUTH_MANAGER_HOST_NAME");
      String port = rsaConfigData.optString("RESTAPI_PORT_NO");
      Boolean isHmacEnabled = rsaConfigData.optBoolean("RESTAPI_IS_HMAC_ENABLED");
      String accessKey = rsaConfigData.optString("RESTAPI_ACCESS_KEY");
      String accessId = rsaConfigData.optString("RESTAPI_ACCESS_ID");
      String uri = "https://" + host + ":" + port;
      String url = uri + apiEndPoint;
      String dateString = getRFC2822FormattedDateTimeString();
      String payload = requestJSONPayload.toString();
      HttpURLConnection connection = null;
      OutputStreamWriter oSW = null;

      JSONObject var17;
      try {
         String clientKey = isHmacEnabled ? this.getAPIClientKey(apiEndPoint, dateString, requestJSONPayload, accessId, accessKey) : accessKey;
         connection = ADSURLConnection.openADSURLConnection(url);
         connection.setRequestMethod("POST");
         connection.setRequestProperty("Content-Type", "application/json");
         connection.setRequestProperty("Accept", "application/json");
         connection.setRequestProperty("client-key", clientKey);
         connection.setRequestProperty("Date", dateString);
         oSW = new OutputStreamWriter(connection.getOutputStream());
         oSW.write(payload);
         oSW.flush();
         int responseCode = connection.getResponseCode();
         if (responseCode != 200) {
            if (responseCode == 401) {
               throw new Exception("unauthorized");
            }

            throw new Exception("Error Response Code");
         }

         var17 = new JSONObject(RestAPIUtil.getString(connection.getInputStream()));
      } catch (Exception var26) {
         throw var26;
      } finally {
         try {
            if (oSW != null) {
               oSW.close();
            }
         } catch (Exception var25) {
            throw var25;
         }
      }

      return var17;
   }

   private JSONObject getRequestPayload(String methodId, String clientId, String messageId, String code) {
      String authnAttemptId = this.rsaAuthSessionObject.has("RSA_AUTH_SESSION_OBJECTS")
         ? this.rsaAuthSessionObject.getJSONObject("RSA_AUTH_SESSION_OBJECTS").getString("authnAttemptId")
         : "";
      String inResponseTo = this.rsaAuthSessionObject.has("RSA_AUTH_SESSION_OBJECTS")
         ? this.rsaAuthSessionObject.getJSONObject("RSA_AUTH_SESSION_OBJECTS").getString("messageId")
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
      String clientId = this.rsaConfigData.optString("RESTAPI_CLIENT_ID");
      JSONObject rsaConfiguration = new JSONObject(this.rsaConfigData.toString());
      JSONObject rsaPinData = new JSONObject();
      String apiEndPoint = this.rsaAuthSessionObject.has("RSA_AUTH_SESSION_OBJECTS") ? "/mfa/v1_1/authn/verify" : "/mfa/v1_1/authn/initialize";
      String messageIdForRequest = UUID.randomUUID().toString();
      JSONObject requestJSONPayload = this.getRequestPayload(method, clientId, messageIdForRequest, code);
      String finalStatus = "ACCESS_DENIED";

      try {
         JSONObject responseForRequest = this.sendAPIRequest(apiEndPoint, requestJSONPayload, rsaConfiguration);
         JSONObject context = responseForRequest.getJSONObject("context");
         String inResponseTo = context.getString("inResponseTo");
         if (!messageIdForRequest.equals(inResponseTo)) {
            logger.log(Level.SEVERE, "RSAAPIConnector :: handleChange :: Exception", "Possibility of Replay Attack has been detected!");
            throw new Exception("Possibility of Replay Attack has been detected!");
         }

         String status = (String)responseForRequest.get("attemptResponseCode");
         boolean isPinMethod = "SECURID_NEWPIN".equals(method) || "SECURID_SYSTEM_GENERATED_PIN".equals(method);
         if (isPinMethod) {
            JSONArray credentialValidationResults = responseForRequest.getJSONArray("credentialValidationResults");
            JSONObject credentialValidationResult = (JSONObject)credentialValidationResults.get(0);
            String methodResponseCode = credentialValidationResult.getString("methodResponseCode");
            finalStatus = "SUCCESS".equals(methodResponseCode) ? "PIN_ACCEPTED" : "PIN_REJECTED";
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
            rsaAuthSessionObjs.put("INTEG_TYPE", 2);
            this.rsaAuthSessionObject.put("RSA_AUTH_SESSION_OBJECTS", rsaAuthSessionObjs);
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
      } catch (Exception var26) {
         logger.log(Level.SEVERE, "RSAAPIConnector :: handleRequest :: Exception", (Throwable)var26);
         throw new Exception("adssp.mfa.domain_user.rsa.error_unexpected");
      }

      JSONObject responseJson = new JSONObject();
      responseJson.put("status", finalStatus);
      responseJson.put("session", this.session);
      if (!rsaPinData.keySet().isEmpty()) {
         responseJson.put("rsaPinData", rsaPinData);
      }

      return responseJson;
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
      this.rsaAuthSessionObject.remove("RSA_AUTH_SESSION_OBJECTS");
   }

   @Override
   public void handlePinChange(JSONObject rsaStatus) throws Exception {
      JSONObject statusMessage = new JSONObject();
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
         } else {
            statusMessage.put("statusMessage", "adssp.login.tfa.rsa_system_pin_not_accepted");
            statusMessage.put("status", "error");
            rsaStatus.put("statusObject", statusMessage);
         }
      } else if (this.rsaPinData != null) {
         rsaStatus.put("PASS_CODE_POLICY", this.rsaPinData);
         rsaStatus.put("STATUS", RSAConnector.RSAAuthnStatus.NEW_PIN_REQUIRED);
         statusMessage.put("statusMessage", "adssp.login.tfa.rsa_new_pin_required");
         statusMessage.put("status", "success");
         rsaStatus.put("statusObject", statusMessage);
      }
   }
}
