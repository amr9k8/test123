package com.manageengine.adssp.server.mfa.util;

import com.theorem.radius3.Attribute;
import com.theorem.radius3.AttributeList;
import com.theorem.radius3.ClientReceiveException;
import com.theorem.radius3.ClientSendException;
import com.theorem.radius3.RADIUSClient;
import com.theorem.radius3.RADIUSEncrypt;
import com.theorem.radius3.RADIUSException;
import com.theorem.radius3.dictionary.DefaultDictionary;
import com.theorem.radius3.radutil.Util;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import org.json.JSONObject;

public class RADIUSUtil {
   private static Logger logger = Logger.getLogger(RADIUSUtil.class.getName());
   public static final int SEND_FAILED = -1;
   public static final int RECEIVE_FAILED = -2;
   public static final int UNKNOWN_RADIUS_HOST = -3;
   public static final int UNKNOWN_EXCEPTION = -4;
   public static final int ACCESS_ACCEPT = 2;
   public static final int ACCESS_REJECT = 3;
   public static final int ACCESS_CHALLENGE = 11;
   public static final int ACCESS_BADPACKET = 0;
   public static final String SERVER_NAME = "SERVER_NAME";
   public static final String SERVER_PORT = "SERVER_PORT";
   public static final String SERVER_PROTOCOL = "SERVER_PROTOCOL";
   public static final String SERVER_SECRET = "SERVER_SECRET";
   public static final String RADIUS_USER_NAME = "RADIUS_USER_NAME";
   public static final String TIME_OUT = "TIME_OUT";
   public static final String AUTH_RETRIES = "AUTH_RETRIES";
   public static final String IS_DEFAULT = "IS_DEFAULT";

   private static RADIUSClient getRADIUSClient(JSONObject serverProps) throws UnknownHostException, SocketException {
      RADIUSClient radClient = null;
      String radiusServer = serverProps.optString("SERVER_NAME");
      String radiusSecret = serverProps.optString("SERVER_SECRET", "testing123");
      String timeout = serverProps.optString("TIME_OUT", "5");
      int port = serverProps.optInt("SERVER_PORT", 1812);
      if (timeout == null) {
         radClient = new RADIUSClient(radiusServer, port, radiusSecret);
      } else {
         radClient = new RADIUSClient(radiusServer, port, radiusSecret, Integer.parseInt(timeout) * 1000);
      }

      radClient.addDictionary(new DefaultDictionary());
      radClient.setDebug(false);
      return radClient;
   }

   private static AttributeList getAttributeList(String username, String password, String state, String authType, RADIUSClient radClient) throws Exception {
      AttributeList aList = new AttributeList();

      try {
         InetAddress ourIP = null;
         String clientId = "localhost";
         InetAddress clientAddress = null;
         clientAddress = InetAddress.getLocalHost();
         if (clientAddress != null) {
            clientId = clientAddress.getCanonicalHostName();
            aList.addAttribute(32, clientId);
            ourIP = InetAddress.getByName(clientId);
            aList.addAttribute(4, ourIP);
         }

         aList.addAttribute(5, 1);
         logger.log(Level.INFO, "NAS_IP_Address  enabled ");
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception while adding NAS_IP_Address ", (Throwable)var11);
      }

      if (state != null) {
         logger.log(Level.INFO, "Setting state : " + state);
         aList.addAttribute(24, state);
      }

      aList.addAttribute(80);
      logger.log(Level.INFO, "Mesage Authenticator enabled ");
      if (authType.equals("PAP")) {
         byte[] arrByte = username.getBytes();
         Attribute attribute = new Attribute(1, arrByte);
         aList.addAttribute(attribute);
         arrByte = password.getBytes();
         byte[] encryptedByte = RADIUSEncrypt.encrypt(arrByte, radClient.getSecret(), radClient.getRequestAuthenticator());
         attribute = new Attribute(2, encryptedByte);
         aList.addAttribute(attribute);
         logger.log(Level.FINEST, "User name is=" + username + " alist is=" + aList);
      } else if (authType.equals("CHAP")) {
         aList.addAttribute(1, username.getBytes());
      } else if (authType.equals("MSCHAP")) {
         aList.addAttribute(1, Util.toUTF8(username));

         try {
            radClient.createMSCHAP(Util.toUTF8(new String(password.getBytes(), "ISO-8859-1")), aList);
         } catch (RADIUSException var10) {
            logger.log(Level.INFO, "Can't access the DES encoding algorithm -:", (Throwable)var10);
         }
      } else {
         if (!authType.equals("MSCHAP2")) {
            logger.log(Level.INFO, "Unknown authentication type: " + authType);
            throw new Exception("Invalid Authentication Type");
         }

         aList.addAttribute(1, Util.toUTF8(username));

         try {
            radClient.createMSCHAP2(RADIUSClient.getBytes(username), Util.toUTF8(new String(password.getBytes(), "ISO-8859-1")), aList);
         } catch (RADIUSException var9) {
            logger.log(Level.INFO, "Can't access the DES encoding algorithm -:", (Throwable)var9);
         }
      }

      return aList;
   }

   public static JSONObject sendRequest(String name, String password, String state, JSONObject serverProps, Boolean skipFailureException) throws LoginException {
      JSONObject response = new JSONObject();
      String status = "failure";
      String message = "adssp.common.text.failure";
      String errorMsg = null;
      boolean isSuccess = false;

      try {
         boolean flg = false;
         RADIUSClient r = null;
         int responseCode = 3;
         int retries = serverProps.optInt("AUTH_RETRIES", 1);
         String authType = serverProps.optString("SERVER_PROTOCOL", "PAP");

         for (int l = 0; l < retries && !flg; l++) {
            try {
               r = getRADIUSClient(serverProps);
               logger.log(Level.FINEST, "\n---------------------------- Authentication (" + authType + ")----------------------------");
               logger.log(Level.INFO, "Authenticating: " + name);
               AttributeList aList = getAttributeList(name, password, state, authType, r);
               if (authType.equals("CHAP")) {
                  responseCode = r.authenticate(password.getBytes(), aList);
               } else {
                  responseCode = r.authenticate(aList);
               }

               if (responseCode == 2 || responseCode == 3 || responseCode == 11) {
                  flg = true;
                  if (responseCode == 11 || responseCode == 3) {
                     AttributeList responseAttributes = r.getAttributes();
                     if (responseAttributes != null & responseAttributes.size() > 0) {
                        if (responseAttributes.exists(24)) {
                           response.put("RADIUS_STATE", responseAttributes.getStringAttribute(24));
                        } else {
                           logger.log(Level.WARNING, "RADIUS state attribute not present for challenge response");
                        }

                        if (responseAttributes.exists(18)) {
                           response.put("RADIUS_REPLY_MESSAGE", responseAttributes.getStringAttribute(18));
                        }
                     } else {
                        logger.log(Level.WARNING, "RADIUS response attributes null or empty for challenge response");
                     }
                  }
               }
            } catch (UnknownHostException var34) {
               logger.log(Level.INFO, "Unknown RADIUS Host Server", (Throwable)var34);
               responseCode = -3;
               flg = true;
            } catch (ClientReceiveException var35) {
               logger.log(Level.INFO, "Radius authentication failed (ClientReceiveException) : ", (Throwable)var35);
               responseCode = -2;
            } catch (ClientSendException var36) {
               logger.log(Level.INFO, "Radius authentication failed (ClientSendException) : ", (Throwable)var36);
               responseCode = -1;
            } catch (Exception var37) {
               logger.log(Level.INFO, "Radius authentication failed (Unknown Exception): ", (Throwable)var37);
               responseCode = -4;
            } finally {
               if (r != null) {
                  r.close();
               }
            }
         }

         response.put("RESPONSE_CODE", responseCode);
         switch (responseCode) {
            case -4:
               logger.log(Level.SEVERE, "RADIUS Authentication Failed");
               errorMsg = "adssp.login.radius.error.authentication_failed";
               break;
            case -3:
               logger.log(Level.SEVERE, "Unknown RADIUS Host Server");
               errorMsg = "adssp.login.radius.error.unknown_host";
               break;
            case -2:
               logger.log(Level.SEVERE, "RADIUS Authentication Failed");
               errorMsg = "adssp.login.radius.error.authentication_failed_no_respone";
               break;
            case -1:
               logger.log(Level.SEVERE, "RADIUS Authentication Failed");
               errorMsg = "adssp.login.radius.error.authentication_submit_failed";
               break;
            case 0:
               logger.log(Level.SEVERE, "Received bad packet");
               errorMsg = "adssp.login.radius.error.bad_packet";
            case 1:
            case 4:
            case 5:
            case 6:
            case 7:
            case 8:
            case 9:
            case 10:
            default:
               break;
            case 2:
               logger.log(Level.SEVERE, "Authenticated");
               isSuccess = true;
               break;
            case 3:
               logger.log(Level.SEVERE, "Access Rejected");
               errorMsg = "adssp.login.radius.error.access_reject";
               break;
            case 11:
               logger.log(Level.INFO, "Access is challenged.");
               status = "radius_challenge";
               message = null;
               response.put(
                  "RADIUS_REPLY_MESSAGE",
                  response.has("RADIUS_REPLY_MESSAGE")
                     ? response.getString("RADIUS_REPLY_MESSAGE")
                     : "adssp.login.radius.verification.access_challenge.heading"
               );
         }
      } catch (Exception var39) {
         logger.log(Level.INFO, "Radius failed: ", (Throwable)var39);
         throw new LoginException(var39.getMessage());
      } finally {
         if (errorMsg != null && !skipFailureException) {
            throw new LoginException(errorMsg);
         }
      }

      if (isSuccess) {
         status = "success";
         message = "adssp.common.text.success";
      }

      response.put("STATUS", status);
      response.put("MESSAGE", message);
      return response;
   }

   public static boolean isValidRadiusServer(JSONObject requestObject, HashMap<String, String> authBasedErrHandling) throws Exception {
      boolean result = false;
      int intResult = 0;
      String tempUserName = "tespADSSP";
      String tempPassword = System.currentTimeMillis() + "pass";

      try {
         JSONObject response = sendRequest(tempUserName, tempPassword, null, requestObject, true);
         intResult = response.getInt("RESPONSE_CODE");
         result = intResult >= 0;
      } catch (Exception var10) {
         result = false;
         var10.printStackTrace();
      } finally {
         if (intResult == -3) {
            throw new Exception(
               authBasedErrHandling.get("adssp.admin.configuration.mfa.radius.error.unknown_host") != null
                  ? authBasedErrHandling.get("adssp.admin.configuration.mfa.radius.error.unknown_host")
                  : "adssp.admin.configuration.mfa.radius.error.unknown_host"
            );
         }

         if (intResult == -1) {
            throw new Exception(
               authBasedErrHandling.get("adssp.admin.configuration.mfa.radius.error.authentication_submit_failed") != null
                  ? authBasedErrHandling.get("adssp.admin.configuration.mfa.radius.error.authentication_submit_failed")
                  : "adssp.admin.configuration.mfa.radius.error.authentication_submit_failed"
            );
         }

         if (intResult == -2) {
            throw new Exception(
               authBasedErrHandling.get("adssp.admin.configuration.mfa.radius.error.no_response") != null
                  ? authBasedErrHandling.get("adssp.admin.configuration.mfa.radius.error.no_response")
                  : "adssp.admin.configuration.mfa.radius.error.no_response"
            );
         }
      }

      return result;
   }
}
