package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import java.sql.Timestamp;
import java.util.Date;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONException;
import org.json.JSONObject;

public class CaptchaUtil {
   public static void verifyCaptchaOnLogin(String loginName, String domainName, HttpServletRequest request) throws LoginException {
      JSONObject LogonCaptchaSettings = getLogonCaptchaSettings();
      String showCap = ADSMPersUtil.getSyMParameter("SHOW_CAPTCHA_LOGIN_PAGE");
      HttpSession session = request.getSession();
      String showCaptcha = (String)session.getAttribute("showCaptcha");
      showCaptcha = showCaptcha != null && showCaptcha.equals("true") ? "true" : "false";
      showCap = showCap != null && showCap.equals("true") ? "true" : "false";
      String pssOperation = (String)session.getAttribute("PSS_OPERATION");
      boolean isUMCP = pssOperation != null && pssOperation.equalsIgnoreCase("umcp");
      String excludeCaptcha = request.getParameter("EXCLUDE_CAPTCHA");
      boolean chkCaptcha = !isUMCP
         && (!MobileUtil.isNativeApp(request) || !request.getRequestURI().contains("/RestAPI/"))
         && !request.getRequestURI().contains("/mDeviceEnrollment");
      String queryStr = request.getQueryString();
      if (queryStr != null && queryStr.indexOf("EXCLUDE_CAPTCHA") != -1) {
         chkCaptcha = true;
      }

      boolean isPSSPurchased = LicenseUtil.isPSSModulePurchased();
      boolean isFreeTool = LicenseManager.getInstance().isFreeTool();
      if (chkCaptcha && (!isFreeTool || isPSSPurchased)) {
         try {
            if (showCap.equals("true") && !LogonCaptchaSettings.getBoolean("IS_ENABLED") || showCaptcha.equals("true")) {
               if (!validateCaptcha(request)) {
                  throw new LoginException("adssp.reset_unlock.accounts.captcha.enter_img_text");
               }

               return;
            }

            if (domainName == null) {
               return;
            }

            if (showCap.equals("true") && LogonCaptchaSettings.getBoolean("IS_ENABLED")) {
               JSONObject UserBadLoginStatus = getUserBadLoginStatus(loginName, domainName);
               if (UserBadLoginStatus.length() != 0) {
                  long curTime = System.currentTimeMillis();
                  boolean badLoginAtmptsCheck = UserBadLoginStatus.getInt("NUM_OF_BAD_LOGIN") >= LogonCaptchaSettings.getInt("MAX_INVALID_LOGIN");
                  boolean resetTimeCheck = curTime
                     < ((Timestamp)UserBadLoginStatus.get("LAST_BAD_LOGIN_TIME")).getTime() + LogonCaptchaSettings.getInt("TIME_TO_RESET") * 60 * 1000;
                  if (badLoginAtmptsCheck && resetTimeCheck) {
                     session.setAttribute("showCaptcha", "true");
                     throw new LoginException("adssp.account.login.captcha.enter_img_text");
                  }
               }
            }
         } catch (JSONException var19) {
            var19.printStackTrace();
         }
      }
   }

   public static boolean validateCaptcha(HttpServletRequest request) {
      String hipId = request.getParameter("DIGEST");
      String hip = (String)request.getSession().getAttribute("SIMPLE_CAPCHA_SESSION_KEY");
      request.getSession().removeAttribute("SIMPLE_CAPCHA_SESSION_KEY");
      return hipId != null && hip != null && hip.equalsIgnoreCase(hipId);
   }

   private static JSONObject getUserBadLoginStatus(String loginName, String domainName) {
      JSONObject info = new JSONObject();
      String tableName = "SSPUsersBadLoginStatus";

      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "LOGIN_NAME"), loginName, 0);
         criteria = criteria.and(new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0));
         DataObject object = CommonUtil.getPersistence().get(tableName, criteria);
         if (!object.isEmpty()) {
            Row r = object.getRow(tableName);
            info.put("NUM_OF_BAD_LOGIN", r.get("NUM_OF_BAD_LOGIN"));
            info.put("LAST_BAD_LOGIN_TIME", r.get("LAST_BAD_LOGIN_TIME"));
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return info;
   }

   private static void updateUserBadLoginStatus(String loginName, String domainName, int attempts, Timestamp time) {
      String tableName = "SSPUsersBadLoginStatus";

      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "LOGIN_NAME"), loginName, 0);
         criteria = criteria.and(new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0));
         DataObject object = CommonUtil.getPersistence().get(tableName, criteria);
         if (object.isEmpty()) {
            Row r = new Row(tableName);
            r.set("LOGIN_NAME", loginName);
            r.set("DOMAIN_NAME", domainName);
            r.set("NUM_OF_BAD_LOGIN", attempts);
            r.set("LAST_BAD_LOGIN_TIME", time);
            DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
            dataObject.addRow(r);
            CommonUtil.getPersistence().add(dataObject);
         } else {
            Row r = object.getFirstRow(tableName);
            r.set("NUM_OF_BAD_LOGIN", attempts);
            r.set("LAST_BAD_LOGIN_TIME", time);
            object.updateRow(r);
            CommonUtil.getPersistence().update(object);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static JSONObject getLogonCaptchaSettings() {
      JSONObject captchaSettings = new JSONObject();
      String tableName = "SSPLogonCaptchaSettings";

      try {
         Criteria criteria = null;
         DataObject object = CommonUtil.getPersistence().get(tableName, criteria);
         Row r = object.getRow(tableName);
         captchaSettings.put("IS_ENABLED", r.get("IS_ENABLED"));
         captchaSettings.put("MAX_INVALID_LOGIN", r.get("MAX_INVALID_LOGIN"));
         captchaSettings.put("TIME_TO_RESET", r.get("TIME_TO_RESET"));
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return captchaSettings;
   }

   public static void updateLogonCaptchaSettings(boolean isEnabled, int maxAttempts, int timeToReset) {
      String tableName = "SSPLogonCaptchaSettings";

      try {
         Criteria criteria = null;
         DataObject object = CommonUtil.getPersistence().get(tableName, criteria);
         Row r = object.getRow(tableName);
         r.set("IS_ENABLED", isEnabled);
         r.set("MAX_INVALID_LOGIN", maxAttempts);
         r.set("TIME_TO_RESET", timeToReset);
         object.updateRow(r);
         CommonUtil.getPersistence().update(object);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static boolean isCaptchaEnabled(HttpSession session) {
      String tableName = "SSPLogonCaptchaSettings";
      String showCap = ADSMPersUtil.getSyMParameter("SHOW_CAPTCHA_LOGIN_PAGE");
      String showCaptcha = (String)session.getAttribute("showCaptcha");
      boolean customCaptcha = false;

      try {
         Criteria criteria = null;
         DataObject object = CommonUtil.getPersistence().get(tableName, criteria);
         Row r = object.getRow(tableName);
         customCaptcha = (Boolean)r.get("IS_ENABLED");
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return showCap != null && showCap.equals("true") && (!customCaptcha || showCaptcha != null && showCaptcha.equals("true"));
   }

   public static void updateLoginStatus(String loginName, String domainName, HttpServletRequest request, String loginStatus) {
      HttpSession session = request.getSession();
      JSONObject LogonCaptchaSettings = getLogonCaptchaSettings();
      String showCap = ADSMPersUtil.getSyMParameter("SHOW_CAPTCHA_LOGIN_PAGE");

      try {
         String queryStr = request.getQueryString();
         String pssOperation = (String)session.getAttribute("PSS_OPERATION");
         boolean isUMCP = pssOperation != null && pssOperation.equalsIgnoreCase("umcp");
         String excludeCaptcha = request.getParameter("EXCLUDE_CAPTCHA");
         boolean chkCaptcha = !isUMCP && (!MobileUtil.isNativeApp(request) || !request.getRequestURI().contains("/RestAPI/"));
         if (!chkCaptcha && (queryStr == null || queryStr.indexOf("EXCLUDE_CAPTCHA") == -1)) {
            return;
         }

         if (showCap == null || showCap.equals("false") || !LogonCaptchaSettings.getBoolean("IS_ENABLED")) {
            if (session.getAttribute("showCaptcha") != null) {
               session.removeAttribute("showCaptcha");
            }

            return;
         }

         JSONObject UserBadLoginStatus = getUserBadLoginStatus(loginName, domainName);
         if (loginStatus.equals("success")) {
            if (UserBadLoginStatus.length() != 0) {
               updateUserBadLoginStatus(loginName, domainName, 0, (Timestamp)UserBadLoginStatus.get("LAST_BAD_LOGIN_TIME"));
            }

            session.setAttribute("showCaptcha", "false");
         } else {
            int attempts = 1;
            String showCaptcha = (String)session.getAttribute("showCaptcha");
            Date date = new Date();
            Timestamp timeStamp = new Timestamp(date.getTime());
            if (UserBadLoginStatus.length() != 0
               && timeStamp.getTime()
                  < ((Timestamp)UserBadLoginStatus.get("LAST_BAD_LOGIN_TIME")).getTime() + LogonCaptchaSettings.getInt("TIME_TO_RESET") * 60 * 1000) {
               attempts = UserBadLoginStatus.getInt("NUM_OF_BAD_LOGIN") + 1;
            }

            updateUserBadLoginStatus(loginName, domainName, attempts, timeStamp);
            if (attempts < LogonCaptchaSettings.getInt("MAX_INVALID_LOGIN") && (showCaptcha == null || !showCaptcha.equals("true"))) {
               session.setAttribute("showCaptcha", "false");
            } else {
               session.setAttribute("showCaptcha", "true");
            }
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }
   }
}
