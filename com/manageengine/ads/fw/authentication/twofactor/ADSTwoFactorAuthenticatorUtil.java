package com.manageengine.ads.fw.authentication.twofactor;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.authentication.ADSAuthDO;
import com.manageengine.ads.fw.authentication.ADSRoleHandler;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.security.CipherUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.ByteArrayInputStream;
import java.security.spec.AlgorithmParameterSpec;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

public class ADSTwoFactorAuthenticatorUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void addCookie(HttpServletRequest request, HttpServletResponse response, String loginName, String domainName, String modeName) {
      Cookie cookie = createADSTFACookie(request, loginName, domainName, modeName);
      if (cookie != null) {
         response.addCookie(cookie);
      }
   }

   public static Cookie createADSTFACookie(HttpServletRequest request, String loginName, String domainName, String modeName) {
      try {
         if (getCookieValidity() == 0) {
            return null;
         } else {
            String tfaTrustToken = ADSTwoFactorHandler.updateTrustedBrowser(request, loginName, domainName, modeName);
            JSONObject cookieParams = new JSONObject();
            cookieParams.put("loginName", loginName);
            cookieParams.put("domainName", domainName);
            cookieParams.put("tfa_token", tfaTrustToken);
            cookieParams.put("ip", ADSTwoFactorHandler.getClientIpAddr(request));
            Cookie cookie = new Cookie(getTwoFactorCookieName(loginName, domainName), CipherUtil.encrypt(cookieParams.toString()));
            cookie.setPath("/");
            cookie.setSecure(request.isSecure() && CommonUtil.isSecureCookieEnabled());
            cookie.setHttpOnly(true);
            cookie.setMaxAge(86400 * getCookieValidity());
            return cookie;
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
         return null;
      }
   }

   public static int getCookieValidity() {
      int days = 180;

      try {
         days = getMaxAllowedCookieValidity();
         String daysString = CommonUtil.getProductParamValue("TFA_COOKIE_VALIDITY");
         if (daysString != null) {
            days = Integer.parseInt(daysString);
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return days;
   }

   public static int getMaxAllowedCookieValidity() {
      int days = 180;

      try {
         String daysString = CommonUtil.getProductParamValue("TFA_MAX_COOKIE_VALIDITY");
         if (daysString != null) {
            days = Integer.parseInt(daysString);
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return days;
   }

   public static int getBVCCodeLength() {
      int codeLength = 12;

      try {
         String lenCodeConfig = CommonUtil.getProductParamValue("TFA_BVC_CODE_LENGTH");
         if (lenCodeConfig != null) {
            codeLength = Integer.parseInt(lenCodeConfig);
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return codeLength;
   }

   public static int getBVCNoOfCodes() {
      int noOfCodes = 5;

      try {
         String numCodeConfig = CommonUtil.getProductParamValue("TFA_BVC_NO_OF_CODES");
         if (numCodeConfig != null) {
            noOfCodes = Integer.parseInt(numCodeConfig);
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return noOfCodes;
   }

   public static boolean isCookieAuthenticated(HttpServletRequest request, String loginName, String domainName) {
      try {
         if (getCookieValidity() == 0) {
            return false;
         }

         JSONObject tfaUserJson = ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName);
         if (tfaUserJson.has("IS_ENROLLED") && tfaUserJson.getBoolean("IS_ENROLLED")) {
            Long pamModuleId = tfaUserJson.getLong("PAMMODULE_ID");
            boolean isPamEnabled = false;
            List<ADSAuthDO> authDOs = (List<ADSAuthDO>)request.getAttribute("CURRENT_AUTHDOS");

            for (int i = 0; i < authDOs.size(); i++) {
               if (pamModuleId.equals(authDOs.get(i).getId())) {
                  isPamEnabled = true;
                  break;
               }
            }

            if (isPamEnabled) {
               Long enrollmentId = getBrowserEnrollmentId(request, loginName, domainName);
               if (enrollmentId != null) {
                  return true;
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return false;
   }

   public static Long getBrowserEnrollmentId(HttpServletRequest request, String loginName, String domainName) {
      Long enrollmentId = null;

      try {
         String tfaCookie = CommonUtil.getCookie(request, getTwoFactorCookieName(loginName, domainName));
         if (tfaCookie != null && !tfaCookie.equals("")) {
            JSONObject cookieParams;
            try {
               cookieParams = new JSONObject(CipherUtil.decrypt(tfaCookie));
            } catch (Exception var7) {
               cookieParams = new JSONObject(decrypt(tfaCookie));
            }

            if (loginName.equalsIgnoreCase(cookieParams.optString("loginName", null))
               && domainName.equalsIgnoreCase(cookieParams.optString("domainName", null))) {
               if (cookieParams.has("enrollment_id") && ADSTwoFactorHandler.getClientIpAddr(request).equalsIgnoreCase(cookieParams.optString("ip", null))) {
                  enrollmentId = ADSTwoFactorHandler.getTrustedBrowserID("ID", cookieParams.get("enrollment_id").toString(), loginName, domainName);
               } else if (cookieParams.has("tfa_token")) {
                  enrollmentId = ADSTwoFactorHandler.getTrustedBrowserID("TFA_TRUST_TOKEN", cookieParams.get("tfa_token").toString(), loginName, domainName);
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return enrollmentId;
   }

   private static String decrypt(String tfaCookie) throws Exception {
      Cipher decryptionCipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
      String password = "ad360@9876543210";
      SecretKeySpec secretKey = new SecretKeySpec(password.getBytes(), "AES");
      AlgorithmParameterSpec paramSpec = new IvParameterSpec(password.getBytes());
      decryptionCipher.init(2, secretKey, paramSpec);
      byte[] decodedData = Base64.decodeBase64(tfaCookie.getBytes());
      byte[] decryptedData = decryptionCipher.doFinal(decodedData);
      return new String(decryptedData);
   }

   public static String getTwoFactorCookieName(String loginName, String domainName) {
      String cookieName = null;

      try {
         String userName = loginName + "@" + domainName;
         byte[] paramBytes = userName.getBytes();
         cookieName = "ADSTFA_" + CipherUtil.getSHA2Sum(new ByteArrayInputStream(paramBytes));
      } catch (Exception var5) {
         cookieName = "ADSTFA_" + loginName + "_" + domainName;
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return cookieName;
   }

   public static JSONObject getAdminMailDetails(String loginName, String domainName) {
      JSONObject tfaMailDetails = new JSONObject();

      try {
         Long userId = AuthUtil.getUserId(loginName, domainName);
         if (MailHandler.isMailConfigured() && ADSRoleHandler.isDefaultAdmin(userId)) {
            JSONObject tfaProperties = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_MAIL_AUTHENTICATOR");
            if (tfaProperties.optBoolean("FORCE_TFA_DEFAULT_ADMIN_MAIL_TEXT_FIELD")) {
               tfaMailDetails.put("FORCE_TFA_DEFAULT_ADMIN_MAIL_TEXT_FIELD", true);
               JSONObject mailSettings = MailHandler.getMailSettings();
               String mailIds = mailSettings.optString("ADMIN_MAIL_ID") != null ? mailSettings.optString("ADMIN_MAIL_ID") : "";
               tfaMailDetails.put("MAIL_IDS", mailIds);
            }
         }
      } catch (Exception var7) {
      }

      return tfaMailDetails;
   }
}
