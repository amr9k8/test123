package com.manageengine.ads.fw.captcha;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.authentication.ADSAuthenticatorUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.awt.Color;
import java.awt.Font;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONException;
import org.json.JSONObject;

public class CaptchaUtil {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static void verifyCaptchaOnLogin(String loginName, String domainName, HttpServletRequest request) throws LoginException {
      JSONObject logonCaptchaSettings = getLogonCaptchaSettings();
      String logincaptchaStatus = getCaptchaParam("SHOW_LOGIN_CAPTCHA");
      HttpSession session = request.getSession();
      String showCaptcha = (String)session.getAttribute("showCaptcha");
      showCaptcha = showCaptcha != null && showCaptcha.equals("true") ? "true" : "false";
      logincaptchaStatus = logincaptchaStatus != null && logincaptchaStatus.equals("true") ? "true" : "false";
      String excludeCaptcha = (String)session.getAttribute("EXCLUDE_CAPTCHA");
      boolean chkCaptcha = excludeCaptcha != null && "true".equalsIgnoreCase(excludeCaptcha);
      if (!chkCaptcha) {
         try {
            if (logincaptchaStatus.equals("true") && !logonCaptchaSettings.getBoolean("IS_ENABLED") || showCaptcha.equals("true")) {
               if (!validateCaptcha(request)) {
                  throw new LoginException("ads.account.login.captcha.enter_img_text");
               }

               return;
            }

            if (domainName == null) {
               return;
            }

            if (logincaptchaStatus.equals("true") && logonCaptchaSettings.getBoolean("IS_ENABLED")) {
               JSONObject userBadLoginStatus = ADSAuthenticatorUtil.getUserBadLoginStatus(loginName, domainName);
               if (userBadLoginStatus.length() != 0) {
                  long curTime = System.currentTimeMillis();
                  boolean badLoginAttempts = userBadLoginStatus.getInt("BAD_LOGIN_COUNT") >= logonCaptchaSettings.getInt("MAX_INVALID_LOGIN");
                  boolean resetTimeCheck = curTime
                     < ((Timestamp)userBadLoginStatus.get("LAST_BAD_LOGIN_TIME")).getTime() + logonCaptchaSettings.getInt("TIME_TO_RESET") * 60 * 1000;
                  if (badLoginAttempts && resetTimeCheck) {
                     session.setAttribute("showCaptcha", "true");
                     throw new LoginException("ads.account.login.captcha.enter_img_text");
                  }
               }
            }
         } catch (JSONException var14) {
            out.log(Level.INFO, "Exception while validating login captcha", (Throwable)var14);
         }
      }
   }

   public static boolean validateCaptcha(HttpServletRequest request) {
      String hipId = request.getParameter("DIGEST");
      String hip = (String)request.getSession().getAttribute("SIMPLE_CAPTCHA_SESSION_KEY");
      request.getSession().removeAttribute("SIMPLE_CAPTCHA_SESSION_KEY");
      return hipId != null && hip != null && hip.equalsIgnoreCase(hipId);
   }

   public static JSONObject getLogonCaptchaSettings() {
      JSONObject captchaSettings = new JSONObject();
      String tableName = "ADSLogonCaptchaSettings";

      try {
         DataObject dO = CommonUtil.getPersistence().get(tableName, (Criteria)null);
         captchaSettings = JSONUtil.getTableFirstRowAsJSON(dO, tableName);
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception while getting login captcha settings:", (Throwable)var3);
      }

      return captchaSettings;
   }

   public static void setLogonCaptchaSettings(boolean isEnabled, int maxAttempts, int timeToReset) {
      String tableName = "ADSLogonCaptchaSettings";

      try {
         DataObject settingsDO = CommonUtil.getPersistence().get(tableName, (Criteria)null);
         Row r = settingsDO.getRow(tableName);
         r.set("IS_ENABLED", isEnabled);
         r.set("MAX_INVALID_LOGIN", maxAttempts);
         r.set("TIME_TO_RESET", timeToReset);
         settingsDO.updateRow(r);
         CommonUtil.getPersistence().update(settingsDO);
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception while setting logon captcha settings:", (Throwable)var6);
      }
   }

   public static boolean isCaptchaEnabled(HttpSession session) {
      String tableName = "ADSLogonCaptchaSettings";
      String showCap = getCaptchaParam("SHOW_LOGIN_CAPTCHA");
      String showCaptcha = (String)session.getAttribute("showCaptcha");
      boolean customCaptcha = false;

      try {
         DataObject object = CommonUtil.getPersistence().get(tableName, (Criteria)null);
         Row r = object.getRow(tableName);
         customCaptcha = (Boolean)r.get("IS_ENABLED");
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return showCap != null && showCap.equals("true") && (!customCaptcha || showCaptcha != null && showCaptcha.equals("true"));
   }

   public static JSONObject getCaptchaSettings() {
      JSONObject settings = new JSONObject();

      try {
         DataObject dO = CommonUtil.getPersistence().get("ADSCaptchaConfig", (Criteria)null);
         settings = JSONUtil.getTableFirstRowAsJSON(dO, "ADSCaptchaConfig");
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception while fetching captcha settings: ", (Throwable)var2);
      }

      return settings;
   }

   public static JSONObject getCaptchaColors() {
      JSONObject colors = new JSONObject();

      try {
         DataObject dO = CommonUtil.getPersistence().get("ADSCaptchaColors", (Criteria)null);
         colors = JSONUtil.getTableDataAsJSON(dO, "ADSCaptchaColors", "UNIQUE_ID");
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception while fetching captcha colors: ", (Throwable)var2);
      }

      return colors;
   }

   public static List<Color> setCaptchaColors(JSONObject colors) {
      List<Color> colorList = new ArrayList<>();

      try {
         Iterator<?> keys = colors.keys();

         while (keys.hasNext()) {
            String key = (String)keys.next();
            String colorCode = colors.getJSONObject(key).optString("FONT_COLOR", null);
            Color c = Color.decode(colorCode);
            colorList.add(c);
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception while setting captcha colors:", (Throwable)var6);
      }

      return colorList;
   }

   public static JSONObject getCaptchaFonts() {
      JSONObject fonts = new JSONObject();

      try {
         DataObject dO = CommonUtil.getPersistence().get("ADSCaptchaFonts", (Criteria)null);
         fonts = JSONUtil.getTableDataAsJSON(dO, "ADSCaptchaFonts", "UNIQUE_ID");
      } catch (Exception var2) {
         out.log(Level.INFO, "Error while getting captcha fonts: ", (Throwable)var2);
      }

      return fonts;
   }

   public static List<Font> setCaptchaFont(JSONObject fonts) {
      List<Font> fontList = new ArrayList<>();

      try {
         Iterator<?> keys = fonts.keys();

         while (keys.hasNext()) {
            String key = (String)keys.next();
            JSONObject fontDetails = fonts.getJSONObject(key);
            int fontSize = fontDetails.getInt("FONT_SIZE");
            String fontFace = fontDetails.optString("FONT_FACE", null);
            fontList.add(new Font(fontFace, 0, fontSize));
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception while setting captcha fonts:", (Throwable)var7);
      }

      return fontList;
   }

   public static String getCaptchaParam(String paramName) {
      String paramValue = null;

      try {
         Criteria cr = new Criteria(Column.getColumn("ADSCaptchaParams", "PARAM_NAME"), paramName, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSCaptchaParams", cr);
         if (!dO.isEmpty()) {
            Row r = dO.getRow("ADSCaptchaParams");
            paramValue = (String)r.get("PARAM_VALUE");
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception while getting captcha params: ", (Throwable)var5);
      }

      return paramValue;
   }

   public static void setCaptchaParam(String paramName, String paramValue) {
      try {
         Criteria cr = new Criteria(Column.getColumn("ADSCaptchaParams", "PARAM_NAME"), paramName, 0);
         DataObject paramDO = CommonUtil.getPersistence().get("ADSCaptchaParams", cr);
         if (!paramDO.isEmpty()) {
            Row r = paramDO.getFirstRow("ADSCaptchaParams");
            r.set("PARAM_VALUE", paramValue);
            paramDO.updateRow(r);
            CommonUtil.getPersistence().update(paramDO);
         } else {
            Row r = new Row("ADSCaptchaParams");
            r.set("PARAM_NAME", paramName);
            r.set("PARAM_VALUE", paramValue);
            paramDO.addRow(r);
            CommonUtil.getPersistence().add(paramDO);
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception while setting captcha params: ", (Throwable)var5);
      }
   }
}
