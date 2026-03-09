package com.manageengine.ads.fw.authentication.twofactor.impl;

import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorAuthenticator;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorAuthenticatorUtil;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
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
import java.net.UnknownHostException;
import java.util.Properties;
import java.util.logging.Level;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ADSRadiusAuthenticator extends ADSTwoFactorAuthenticator {
   public static final int SEND_FAILED = -1;
   public static final int RECEIVE_FAILED = -2;
   public static final int UNKNOWN_RADIUS_HOST = -3;
   public static final int UNKNOWN_EXCEPTION = -4;

   public boolean authenticate() throws LoginException {
      logger.log(Level.FINE, "ADS Radius Authenticator authenticate invoked with loginName {0}, domainName {1}", new Object[]{this.loginName, this.domainName});

      try {
         HttpSession session = this.request.getSession();
         boolean isTFASuccess = session.getAttribute("TFA_SUCCESS") != null ? (Boolean)session.getAttribute("TFA_SUCCESS") : false;
         if (isTFASuccess) {
            session.removeAttribute("TFA_SUCCESS");
            return true;
         } else {
            throw new LoginException("ads.login.twofactor.invalid_secret_key");
         }
      } catch (Exception var3) {
         throw new LoginException(var3.getMessage());
      }
   }

   @Override
   public JSONObject getEnrollmentDetails(HttpServletRequest request) throws Exception {
      JSONObject details = new JSONObject();

      try {
         HttpSession session = request.getSession();
         boolean isSelfEnrollment = false;
         String loginName = null;
         String domainName = null;
         if (session.getAttribute("ADS_SESSION_LOGIN_ID") != null) {
            Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            loginName = prop.getProperty("NAME");
            domainName = prop.getProperty("DOMAINNAME");
            isSelfEnrollment = true;
         } else {
            loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
            domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
         }

         JSONObject tfaProp = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_RADIUS_AUTHENTICATOR");
         String radiusUserPattern = tfaProp.optString("RADIUS_USER_NAME", null);
         details.put("AUTH_SECRET_KEY", ADSTwoFactorHandler.getUserNameFromPattern(loginName, domainName, radiusUserPattern));
         details.put("IS_SELF_ENROLLMENT", isSelfEnrollment);
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
      }

      return details;
   }

   @Override
   public JSONObject validate(HttpServletRequest request, HttpServletResponse response, JSONObject modeDetails) throws Exception {
      JSONObject json = new JSONObject();
      Boolean isValidCode = Boolean.FALSE;
      Boolean isAdmin = Boolean.FALSE;
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         HttpSession session = request.getSession();
         String loginName = null;
         String domainName = null;
         String statusMessage = null;
         boolean isSelfEnrollment = false;
         if (session.getAttribute("ADS_SESSION_LOGIN_ID") != null) {
            Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            loginName = prop.getProperty("NAME");
            domainName = prop.getProperty("DOMAINNAME");
            isSelfEnrollment = true;
         } else {
            loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
            domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
         }

         JSONObject userdetails = ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName);
         boolean isEnrollmentNeeded = ADSTwoFactorAuthenticator.isEnrollmentNeeded(loginName, domainName, isSelfEnrollment);
         if (!isEnrollmentNeeded && !userdetails.optString("PAMMODULE_NAME").equalsIgnoreCase("TFA_RADIUS_AUTHENTICATOR")) {
            throw new Exception("Invalid Authenticator");
         }

         if (request.getSession().getAttribute("isAdmin") != null && (Boolean)request.getSession().getAttribute("isAdmin")) {
            isAdmin = Boolean.TRUE;
         }

         if (isSkipped(loginName, domainName, modeDetails, isAdmin)) {
            session.setAttribute("TFA_SUCCESS", true);
            json.put("IS_VALID", Boolean.TRUE);
            return json;
         }

         String confirmCode = modeDetails.optString("SECRET_KEY", null);
         Boolean trustedBrowser = modeDetails.getBoolean("TRUSTED_BROWSER");
         JSONObject tfaProp = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_RADIUS_AUTHENTICATOR");
         String radiusUserPattern = tfaProp.optString("RADIUS_USER_NAME", null);
         String radiusUserName = ADSTwoFactorHandler.getUserNameFromPattern(loginName, domainName, radiusUserPattern);
         isValidCode = this.radiusAuthenticate(loginName, domainName, radiusUserName, confirmCode);
         if (isValidCode) {
            statusMessage = "ads.login.twofactor.success";
            if (isSelfEnrollment) {
               ADSTwoFactorHandler.deleteAllTrustedBrowsers(loginName, domainName);
            }

            session.setAttribute("TFA_SUCCESS", true);
            if (isEnrollmentNeeded) {
               ADSTwoFactorHandler.enrollUserDetails(loginName, domainName, "TFA_RADIUS_AUTHENTICATOR", true, radiusUserName);
            }

            if (trustedBrowser) {
               ADSTwoFactorAuthenticatorUtil.addCookie(request, response, loginName, domainName, "TFA_RADIUS_AUTHENTICATOR");
            }
         } else {
            statusMessage = "ads.login.twofactor.invalid_secret_key";
            json.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.invalid_secret_key"));
         }

         updateTwoFactorAudit(request, loginName, domainName, "TFA_RADIUS_AUTHENTICATOR", isValidCode, statusMessage);
      } catch (NumberFormatException var20) {
         json.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.invalid_secret_key"));
      } catch (Exception var21) {
         logger.log(Level.INFO, "", (Throwable)var21);
         json.put("ERROR_MESSAGE", rb.getString(var21.getMessage()));
      }

      json.put("IS_VALID", isValidCode);
      return json;
   }

   public boolean radiusAuthenticate(String loginName, String domainName, String radiusUserName, String confirmCode) throws Exception {
      String errorMsg = null;
      String radiusServer = null;
      String radiusSecret = "";
      String radiusPort = "";
      String retries = "";
      String authType = "";
      boolean status = false;
      String timeOut = "";
      Properties serverProps = new Properties();

      try {
         JSONObject tfaProp = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_RADIUS_AUTHENTICATOR");
         radiusServer = tfaProp.optString("SERVER_NAME", null);
         radiusPort = tfaProp.optString("SERVER_PORT", "1812");
         radiusSecret = tfaProp.optString("SERVER_SECRET", "testing123");
         authType = tfaProp.optString("SERVER_PROTOCOL", "PAP");
         retries = tfaProp.optString("AUTH_RETRIES", "3");
         timeOut = tfaProp.optString("TIME_OUT", "5");
         serverProps.put("PORT", radiusPort);
         serverProps.put("SERVERSECRET", radiusSecret);
         serverProps.put("PROTOCOL", authType);
         serverProps.put("SERVERNAME", radiusServer);
         serverProps.put("RETRIES", retries);
         serverProps.put("TIMEOUT", timeOut);
         int result = radiusAuthenticate(radiusUserName, confirmCode, serverProps);
         switch (result) {
            case -4:
               logger.log(Level.SEVERE, "RADIUS Authentication Failed");
               errorMsg = "ads.login.twofactor.radius.error.authentication_failed";
               break;
            case -3:
               logger.log(Level.SEVERE, "Unknown RADIUS Host Server");
               errorMsg = "ads.login.twofactor.radius.error.unknown_host";
               break;
            case -2:
               logger.log(Level.SEVERE, "RADIUS Authentication Failed");
               errorMsg = "ads.login.twofactor.radius.error.authentication_failed_no_respone";
               break;
            case -1:
               logger.log(Level.SEVERE, "RADIUS Authentication Failed");
               errorMsg = "ads.login.twofactor.radius.error.authentication_submit_failed";
               break;
            case 0:
               logger.log(Level.SEVERE, "Received bad packet");
               errorMsg = "ads.login.twofactor.radius.error.bad_packet";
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
               status = true;
               break;
            case 3:
               logger.log(Level.SEVERE, "Invalid RADIUS Password");
               errorMsg = "ads.login.twofactor.radius.error.invalid_pwd";
               break;
            case 11:
               logger.log(Level.SEVERE, "Access was challenged. Can't handle this yet.");
               errorMsg = "ads.login.twofactor.radius.error.access_challenged";
         }
      } catch (Exception var19) {
         logger.log(Level.INFO, "Radius failed: ", (Throwable)var19);
         throw new LoginException(var19.getMessage());
      } finally {
         if (errorMsg != null) {
            throw new LoginException(errorMsg);
         }
      }

      return status;
   }

   public static int radiusAuthenticate(String name, String confirmCode, Properties serverProps) {
      boolean flg = false;
      RADIUSClient r = null;
      int result = 3;
      String radiusServer = serverProps.getProperty("SERVERNAME");
      String radiusSecret = serverProps.getProperty("SERVERSECRET");
      int port = Integer.parseInt(serverProps.getProperty("PORT"));
      int retries = Integer.parseInt(serverProps.getProperty("RETRIES", "1"));
      String authType = serverProps.getProperty("PROTOCOL");
      String timeout = serverProps.getProperty("TIMEOUT");

      for (int l = 0; l < retries && !flg; l++) {
         try {
            if (timeout == null) {
               r = new RADIUSClient(radiusServer, port, radiusSecret);
            } else {
               r = new RADIUSClient(radiusServer, port, radiusSecret, Integer.parseInt(timeout) * 1000);
            }

            r.addDictionary(new DefaultDictionary());
            r.setDebug(false);
            logger.log(Level.FINEST, "\n---------------------------- Authentication (" + authType + ")----------------------------");
            logger.log(Level.INFO, "Authenticating: " + name);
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
            } catch (Exception var29) {
               logger.log(Level.INFO, "Exception while adding NAS_IP_Address ", (Throwable)var29);
            }

            aList.addAttribute(80);
            logger.log(Level.INFO, "Mesage Authenticator enabled ");
            if (authType.equals("PAP")) {
               byte[] arrByte = name.getBytes();
               Attribute attribute = new Attribute(1, arrByte);
               aList.addAttribute(attribute);
               arrByte = confirmCode.getBytes();
               byte[] encryptedByte = RADIUSEncrypt.encrypt(arrByte, r.getSecret(), r.getRequestAuthenticator());
               attribute = new Attribute(2, encryptedByte);
               aList.addAttribute(attribute);
               logger.log(Level.FINEST, "User name is=" + name + " alist is=" + aList);
               result = r.authenticate(aList);
               AttributeList responseList = r.getAttributes();
               logger.log(Level.FINEST, "User name is=" + responseList);
            } else if (authType.equals("CHAP")) {
               aList.addAttribute(1, name.getBytes());
               result = r.authenticate(confirmCode.getBytes(), aList);
            } else if (authType.equals("MSCHAP")) {
               aList.addAttribute(1, Util.toUTF8(name));

               try {
                  r.createMSCHAP(Util.toUTF8(new String(confirmCode.getBytes(), "ISO-8859-1")), aList);
               } catch (RADIUSException var28) {
                  logger.log(Level.INFO, "Can't access the DES encoding algorithm -:", (Throwable)var28);
               }

               result = r.authenticate(aList);
            } else if (authType.equals("MSCHAP2")) {
               aList.addAttribute(1, Util.toUTF8(name));

               try {
                  r.createMSCHAP2(RADIUSClient.getBytes(name), Util.toUTF8(new String(confirmCode.getBytes(), "ISO-8859-1")), aList);
               } catch (RADIUSException var27) {
                  logger.log(Level.INFO, "Can't access the DES encoding algorithm -:", (Throwable)var27);
               }

               result = r.authenticate(aList);
            } else {
               logger.log(Level.INFO, "Unknown authentication type: " + authType);
            }

            if (result == 2 || result == 3) {
               flg = true;
            }
         } catch (UnknownHostException var30) {
            logger.log(Level.INFO, "Unknown RADIUS Host Server", (Throwable)var30);
            result = -3;
            flg = true;
         } catch (ClientReceiveException var31) {
            logger.log(Level.INFO, "Radius authentication failed (ClientReceiveException) : ", (Throwable)var31);
            result = -2;
         } catch (ClientSendException var32) {
            logger.log(Level.INFO, "Radius authentication failed (ClientSendException) : ", (Throwable)var32);
            result = -1;
         } catch (Exception var33) {
            logger.log(Level.INFO, "Radius authentication failed (Unknown Exception): ", (Throwable)var33);
            result = -4;
         } finally {
            if (r != null) {
               r.close();
            }
         }
      }

      return result;
   }
}
