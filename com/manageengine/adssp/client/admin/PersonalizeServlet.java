package com.manageengine.adssp.client.admin;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.iam.security.IAMSecurityException;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.adssp.client.util.ClientUtil;
import com.manageengine.adssp.server.admin.ChangePasswordHandler;
import com.manageengine.adssp.server.admin.PersonalizeHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CollectionsUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.HtmlUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.adssp.server.util.file.ImageUtil;
import com.manageengine.adssp.server.util.file.FileUtil.WHITE_LISTED_FILE_PATHS;
import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PersonalizeServlet {
   private static volatile PersonalizeServlet instance = null;
   private static Logger logger = Logger.getLogger(PersonalizeServlet.class.getName());

   public static PersonalizeServlet getInstance() {
      if (instance == null) {
         synchronized (PersonalizeServlet.class) {
            if (instance == null) {
               instance = new PersonalizeServlet();
            }
         }
      }

      return instance;
   }

   private PersonalizeServlet() {
   }

   public void changePassword(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      StringBuffer buf = new StringBuffer();

      try {
         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);
         requestObject.put("OLD_PASSWORD", ClientEncryptionHandler.getPlainText(requestObject.optString("OLD_PASSWORD"), false));
         requestObject.put("NEW_PASSWORD", ClientEncryptionHandler.getPlainText(requestObject.optString("NEW_PASSWORD"), false));
         ChangePasswordHandler.doChangePassword(requestObject, status);
         if (!status.has("eSTATUS")) {
            status.put("sSTATUS", rb.getString("adssp.admin.personalize.change_pwd_success"));
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception occurred :: ", (Throwable)var8);
         String message = var8.getMessage();
         buf.append(rb.getString("adssp.custom.error.text_change_pwd_failed") + ". " + rb.getString(message));
         status.put("eSTATUS", buf);
         logger.log(Level.WARNING, rb.getString("adssp.admin.general.personalize.exception_change_pwd"), (Throwable)var8);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, status.toString());
   }

   public void getDisplaySettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         JSONObject personalizeSettings = PersonalizeHandler.getDisplaySettings(loginId);
         personalizeSettings.put("IS_DEFAULT_ADMIN", ADSSPRoleHandler.isDefaultAdmin(loginId));
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, personalizeSettings.toString());
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception occurred in getDisplaySettings :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public void setDisplaySettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String msg = rb.getString("adssp.config.admin_tools.helpdesk.update_failed");

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Properties statusProps = (Properties)request.getAttribute("statusProps");
         if (statusProps != null && statusProps.get("STATUS_MESSAGE") != null) {
            throw new IAMSecurityException((String)statusProps.get("STATUS_MESSAGE"));
         }

         if (!ClusterUtil.isFileUpdateAllowed()) {
            JSONObject resp = new JSONObject().put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
            com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, resp.toString());
            return;
         }

         JSONObject personalizeSettings = new JSONObject(request.getParameter("PERSONALIZE_SETTINGS"));
         String editPwdPolicy = personalizeSettings.optString("EDIT_PWD_POLICY", null);
         if (editPwdPolicy != null) {
            ADSSPPersUtil.updateSyMParameter("editPwdPolicy", editPwdPolicy);
         }

         personalizeSettings.remove("EDIT_PWD_POLICY");
         if (this.validate(personalizeSettings)) {
            PersonalizeHandler.setUserPersonal(loginId, personalizeSettings);
            Long localeId = personalizeSettings.getLong("LOCALE_ID");
            if (localeId.equals(0L)) {
               Locale locale = request.getLocale();
               ResourceBundleMgr.getInstance().updateLocaleDetails(localeId, locale.getLanguage(), locale.getCountry());
            }

            ResourceBundleMgr.getInstance().setUserLocale(loginId, localeId, request);
            rb = ResourceBundleMgr.getInstance().getBundle(request);
         }

         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);
         request.getSession().setAttribute("CUSTOM_DATE_FORMAT", TimeZoneUtil.getCustomDateFormat(loginId, requestObject));
         Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(loginId);
         if (localeId == -1L) {
            localeId = 0L;
         }

         status.put("SELECTED_LANGUAGE", localeId);
         status.put("sSTATUS", rb.getString("adssp.admin.general.adsearch.update_success"));
      } catch (Exception var12) {
         status.put("eSTATUS", msg);
         logger.log(Level.SEVERE, ":: Exception occurred in setDisplaySettings :: " + var12.getMessage(), (Throwable)var12);
      }

      CommonUtil.setResponsePlainText(request, response, status);
   }

   public void getRebrandingSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         JSONObject personalizeSettings = PersonalizeHandler.getUserRebrandingSettings(loginId, rb);
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, personalizeSettings.toString());
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception occurred in getRebrandingSettings :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public void setRebrandingSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String msg = rb.getString("adssp.config.admin_tools.helpdesk.update_failed");

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Properties statusProps = (Properties)request.getAttribute("statusProps");
         if (statusProps != null && statusProps.get("STATUS_MESSAGE") != null) {
            throw new IAMSecurityException((String)statusProps.get("STATUS_MESSAGE"));
         }

         JSONObject personalizeSettings = new JSONObject(request.getParameter("PERSONALIZE_SETTINGS"));
         JSONObject systemUtilityProps = new JSONObject();
         Integer imageWidth = -1;
         Integer imageHeight = -1;
         String titleMsg = personalizeSettings.optString("TITLE", null);
         systemUtilityProps.put("TITLE", titleMsg);
         HtmlUtil.setTitleOnIndexPage(titleMsg);
         personalizeSettings.remove("TITLE");
         String logonButtonProperties = personalizeSettings.optString("LOGON_BUTTON_PROPERTIES", null);
         JSONArray logonButtonProps = new JSONArray(logonButtonProperties);
         CollectionsUtil.checkForDuplicates(CollectionsUtil.getJSONObjectValuesAsList(logonButtonProps, "ACTION"));
         logonButtonProperties = PersonalizeHandler.alterTextKeyForLogonButtonProps(logonButtonProps, rb).toString();
         JSONObject homeViewProperties = new JSONObject();
         homeViewProperties.put("LOGON_BUTTON_PROPERTIES", logonButtonProperties);
         homeViewProperties.put("LOGON_HELP_CARD_PROPERTIES", "{\"IS_HELP_CARD_ENABLED\":\"false\",\"HELP_CARD_CONTENT\":\"adssp.login.help_card_content\"}");
         systemUtilityProps.put("HOME_VIEW_PROPERTIES", homeViewProperties);
         personalizeSettings.remove("LOGON_BUTTON_PROPERTIES");
         String directory = FileUtil.WEBAPP_HOME + File.separator + "images" + File.separator + "logos";
         File titleIconFile = ClientUtil.getFileFromRequest(request, "UPLOADED_TITLE_IMAGE");
         String titleIconFileName = null;
         if (titleIconFile != null) {
            titleIconFileName = ClientUtil.getUploadedFileName(request, "UPLOADED_TITLE_IMAGE");
         }

         if (!StringUtil.isEmpty(titleIconFileName)) {
            String titlePath = FileUtil.storeFile(titleIconFile, directory, "ADSSPDesktop.ico", WHITE_LISTED_FILE_PATHS.PERSONALIZE_PORTAL);
            PersonalizeHandler.setTitleIcon(titlePath);
            systemUtilityProps.put("FAVICON_PATH", "images/logos/ADSSPDesktop.ico");
         }

         File logoFile = ClientUtil.getFileFromRequest(request, "UPLOADED_FILE");
         String logoUploadFileName = null;
         String logoFileExt = null;
         if (logoFile != null) {
            logoUploadFileName = ClientUtil.getUploadedFileName(request, "UPLOADED_FILE");
            logoFileExt = FilenameUtils.getExtension(logoUploadFileName).toLowerCase();
            logoUploadFileName = "customLogo." + logoFileExt;
         }

         if (!StringUtil.isEmpty(logoUploadFileName)) {
            FileUtil.storeFile(logoFile, directory, logoUploadFileName, WHITE_LISTED_FILE_PATHS.PERSONALIZE_PORTAL);
            String logoPath = "images/logos/" + logoUploadFileName;
            String imageFilePath = FileUtil.WEBAPP_HOME + File.separator + "images" + File.separator + "logos" + File.separator + logoUploadFileName;
            Properties p = ImageUtil.getImageDimension(imageFilePath, 200, 50);
            imageWidth = (Integer)p.get("ImageWidth");
            imageHeight = (Integer)p.get("ImageHeight");
            if (imageWidth == null || imageHeight == null) {
               request.setAttribute("isError", "true");
               throw new Exception(rb.getString("adssp.admin.rebranding.image.error_message"));
            }

            p.put("LogoName", logoPath);
            HtmlUtil.setLogonOnDULPage(p);
            systemUtilityProps.put("LOGO_PATH", logoPath);
            systemUtilityProps.put("LOGO_WIDTH", imageWidth);
            systemUtilityProps.put("LOGO_HEIGHT", imageHeight);
         }

         File loginBgImageFile = ClientUtil.getFileFromRequest(request, "UPLOAD_LOGIN_BG_IMAGE");
         String loginBgImageFileName = null;
         String loginBgImageFileExt = null;
         if (loginBgImageFile != null) {
            loginBgImageFileName = ClientUtil.getUploadedFileName(request, "UPLOAD_LOGIN_BG_IMAGE");
            loginBgImageFileExt = FilenameUtils.getExtension(loginBgImageFileName);
            loginBgImageFileName = "customLoginBgImage." + loginBgImageFileExt;
         }

         if (!StringUtil.isEmpty(loginBgImageFileName)) {
            FileUtil.storeFile(loginBgImageFile, directory, loginBgImageFileName, WHITE_LISTED_FILE_PATHS.PERSONALIZE_PORTAL);
            String loginBgImagePath = "images/logos/" + loginBgImageFileName;
            systemUtilityProps.put("LOGIN_BG_IMAGE_PATH", loginBgImagePath);
         }

         PersonalizeHandler.setUserPersonal(loginId, personalizeSettings);
         ADSSPPersUtil.updateSystemUtilityProps(systemUtilityProps, false);
         if (!StringUtil.isEmpty(titleMsg)) {
            com.manageengine.ads.fw.personalize.PersonalizeHandler.updateADSSystemDefaults("BROWSER_TITLE", titleMsg);
         }

         status.put("sSTATUS", rb.getString("adssp.admin.general.adsearch.update_success"));
      } catch (IAMSecurityException var26) {
         if ("UNMATCHED_FILE_CONTENT_TYPE".equals(var26.getMessage())) {
            status.put("eSTATUS", msg + " " + rb.getString("adssp.admin.personalize.file_upload.file_contetn_type_inv"));
         }
      } catch (Exception var27) {
         status.put("eSTATUS", msg);
         logger.log(Level.SEVERE, ":: Exception occurred in setRebrandingSettings :: " + var27.getMessage(), (Throwable)var27);
      }

      CommonUtil.setResponsePlainText(request, response, status);
   }

   public void enableDisablePwdPolicy(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject statusJSON = new JSONObject();

      try {
         String editPwdPolicy = request.getParameter("EDIT_PWD_POLICY");
         ADSSPPersUtil.updateSyMParameter("editPwdPolicy", editPwdPolicy);
         statusJSON.put("sSTATUS", "adssp.admin.personalize.pwd_policy_status_changed");
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception occurred in enableDisablePwdPolicy :: " + var5.getMessage(), (Throwable)var5);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, statusJSON.toString());
   }

   private boolean validate(JSONObject props) throws Exception {
      boolean isValidLocale = true;
      boolean isValidDate = true;
      boolean isValidTime = true;
      boolean isValidTimeZone = true;
      if (props.has("LOCALE_ID")) {
         isValidLocale = false;
         JSONArray langList = PersonalizeHandler.getLocaleDetails();

         for (int i = 0; i < langList.length() && !isValidLocale; i++) {
            JSONObject json = (JSONObject)langList.get(i);
            Long locale = json.optLong("SERVER_VALUE");
            if (locale.equals(props.optLong("LOCALE_ID"))) {
               isValidLocale = true;
            }
         }
      }

      if (props.has("DATE_FORMAT")) {
         isValidDate = false;
         JSONArray dates = PersonalizeHandler.getAvailableFormats("SSPDateFormats");

         for (int ix = 0; ix < dates.length() && !isValidDate; ix++) {
            JSONObject json = (JSONObject)dates.get(ix);
            String formatStr = json.optString("SERVER_VALUE");
            if (formatStr.equals(props.optString("DATE_FORMAT"))) {
               isValidDate = true;
            }
         }
      }

      if (props.has("TIME_FORMAT")) {
         isValidTime = false;
         JSONArray times = PersonalizeHandler.getAvailableFormats("SSPTimeFormats");

         for (int ixx = 0; ixx < times.length() && !isValidTime; ixx++) {
            JSONObject json = (JSONObject)times.get(ixx);
            String formatStr = json.optString("SERVER_VALUE");
            if (formatStr.equals(props.optString("TIME_FORMAT"))) {
               isValidTime = true;
            }
         }
      }

      if (props.has("TIME_ZONE")) {
         isValidTimeZone = false;
         List timeZoneList = Arrays.asList(TimeZone.getAvailableIDs());
         if (timeZoneList.contains(props.optString("TIME_ZONE"))) {
            isValidTimeZone = true;
         }
      }

      if (isValidLocale && isValidDate && isValidTime && isValidTimeZone) {
         return true;
      } else {
         throw new Exception("adssp.common.text.update_failed");
      }
   }

   public void restoreDefaults(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         JSONObject defaultSettings = new JSONObject();
         Boolean isLangChanged = Boolean.parseBoolean(request.getParameter("IS_LANG_MODIFIED"));
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         JSONObject defaultAdminSettings = PersonalizeHandler.getUserPersonalizedSettings(1L);
         defaultSettings.put("THEME_COLOR", JSONObject.NULL);
         defaultSettings.put("NAMING_FORMAT_ID", JSONObject.NULL);
         defaultSettings.put("FLAT_UI_THEME", JSONObject.NULL);
         defaultSettings.put("TIME_ZONE", JSONObject.NULL);
         defaultSettings.put("FLAT_UI_CSS", JSONObject.NULL);
         defaultSettings.put("THEME_FONT_FAMILY", "verdana");
         defaultSettings.put("THEME_FONT_SIZE", "10px");
         defaultSettings.put("DATE_FORMAT", defaultAdminSettings.optString("DATE_FORMAT", null));
         defaultSettings.put("TIME_FORMAT", defaultAdminSettings.optString("TIME_FORMAT", null));
         PersonalizeHandler.setUserPersonal(loginId, defaultSettings);
         ResourceBundleMgr.getInstance().deleteUserLocale(loginId);
         Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(loginId);
         if (localeId == -1L && !loginId.equals(1L)) {
            localeId = ResourceBundleMgr.getInstance().getUserLocaleId(1L);
         }

         if (localeId == -1L) {
            localeId = 0L;
         }

         Locale locale = ResourceBundleMgr.getInstance().getLocale(localeId);
         request.getSession().setAttribute("USER_LOCALE", locale);
         JSONObject systemSettings = new JSONObject();
         systemSettings.put("USER_LOCALE", locale);
         request.getSession().setAttribute("AAA_SYSTEM_SETTINGS", systemSettings);
         String statusText = rb.getString("adssp.common.settings.restored_success");
         if (isLangChanged) {
            statusText = statusText + " " + rb.getString("adssp.personalize.restore_language_text") + " <img src=\"images/circle-dotted-loader.gif\"/>";
         }

         status.put("sSTATUS", statusText);
         status.put("PERSONALIZE_DATA", PersonalizeHandler.getPersonalizeSettings(loginId));
      } catch (Exception var13) {
         status.put("eSTATUS", "adssp.common.settings.failed_to_restore");
         logger.log(Level.SEVERE, ":: Exception occurred in restoreDefaults :: " + var13.getMessage(), (Throwable)var13);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, status.toString());
   }

   public void restoreDefaultDisplaySettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         JSONObject defaultSettings = new JSONObject();
         defaultSettings.put("TIME_ZONE", JSONObject.NULL);
         if (loginId == 1L) {
            defaultSettings.put("NAMING_FORMAT_ID", 1L);
            defaultSettings.put("DATE_FORMAT", "yyyy/MM/dd");
            defaultSettings.put("TIME_FORMAT", "hh:mm a");
         } else {
            JSONObject defaultAdminSettings = PersonalizeHandler.getUserPersonalizedSettings(1L);
            defaultSettings.put("NAMING_FORMAT_ID", JSONObject.NULL);
            defaultSettings.put("DATE_FORMAT", defaultAdminSettings.optString("DATE_FORMAT", null));
            defaultSettings.put("TIME_FORMAT", defaultAdminSettings.optString("TIME_FORMAT", null));
         }

         PersonalizeHandler.setUserPersonal(loginId, defaultSettings);
         if (!ADSSPRoleHandler.isDomainUser(loginId)) {
            ADSSPPersUtil.updateSyMParameter("editPwdPolicy", "false");
         }

         ResourceBundleMgr.getInstance().deleteUserLocale(loginId);
         Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(loginId);
         if (localeId == -1L && !loginId.equals(1L)) {
            localeId = ResourceBundleMgr.getInstance().getUserLocaleId(1L);
         }

         if (localeId == -1L) {
            localeId = 0L;
         }

         Locale locale = ResourceBundleMgr.getInstance().getLocale(localeId);
         request.getSession().setAttribute("USER_LOCALE", locale);
         JSONObject systemSettings = new JSONObject();
         systemSettings.put("USER_LOCALE", locale);
         request.getSession().setAttribute("AAA_SYSTEM_SETTINGS", systemSettings);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         String statusText = rb.getString("adssp.common.settings.restored_success");
         status.put("sSTATUS", statusText);
         status.put("PERSONALIZE_DATA", PersonalizeHandler.getDisplaySettings(loginId));
      } catch (Exception var11) {
         status.put("eSTATUS", "adssp.common.settings.failed_to_restore");
         logger.log(Level.SEVERE, ":: Exception occurred in restoreDefaultDisplaySettings :: " + var11.getMessage(), (Throwable)var11);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, status.toString());
   }

   public void restoreDefaultRebrandingSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         JSONObject defaultSettings = new JSONObject();
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         defaultSettings.put("FLAT_UI_CSS", JSONObject.NULL);
         if (loginId == 1L) {
            defaultSettings.put("THEME_COLOR", "424f56");
            defaultSettings.put("FLAT_UI_THEME", "darkgray");
         } else {
            defaultSettings.put("THEME_COLOR", JSONObject.NULL);
            defaultSettings.put("FLAT_UI_THEME", JSONObject.NULL);
         }

         PersonalizeHandler.setUserPersonal(loginId, defaultSettings);
         JSONObject systemUtilityProps = new JSONObject();
         systemUtilityProps.put("LOGO_PATH", "images/ssp-logo-b@2x.png");
         Properties p = new Properties();
         p.put("ImageWidth", 267);
         p.put("ImageHeight", 51);
         p.put("LogoName", "webclient/images/ssp-login-logo.png");
         HtmlUtil.setLogonOnDULPage(p);
         systemUtilityProps.put("LOGO_WIDTH", 200);
         systemUtilityProps.put("LOGO_HEIGHT", 50);
         systemUtilityProps.put("TITLE", "adssp.common.text.product_title");
         HtmlUtil.setTitleOnIndexPage(rb.getString("adssp.common.text.product_title"));
         systemUtilityProps.put("FAVICON_PATH", "images/adssp_favicon.ico");
         JSONObject homeViewProperties = new JSONObject();
         homeViewProperties.put(
            "LOGON_BUTTON_PROPERTIES",
            "[{\"ACTION\":\"USER_LOGIN\",\"IS_ENABLED\":true,\"TEXT_KEY\":\"adssp.common.text.sign_in\"},{\"ACTION\":\"RESET_PWD\",\"IS_ENABLED\":true,\"TEXT_KEY\":\"adssp.login.common.text.forgot_password\"},{\"ACTION\":\"UNLOCK_ACCOUNT\",\"IS_ENABLED\":true,\"TEXT_KEY\":\"adssp.login.admin_page.self_service_admin_login.unlock_account\"}]"
         );
         homeViewProperties.put("LOGON_HELP_CARD_PROPERTIES", "{\"IS_HELP_CARD_ENABLED\":\"false\",\"HELP_CARD_CONTENT\":\"adssp.login.help_card_content\"}");
         systemUtilityProps.put("HOME_VIEW_PROPERTIES", homeViewProperties);
         systemUtilityProps.put("LOGIN_BG_IMAGE_PATH", "images/ssp-login-page.png");
         Properties productDetails = LicenseUtil.getProductDetails();
         if (productDetails.containsKey("product.rebranding_enabled") && Boolean.parseBoolean((String)productDetails.get("product.rebranding_enabled"))) {
            Path srcPath = Paths.get(
               System.getProperty("user.dir")
                  + File.separator
                  + ".."
                  + File.separator
                  + "conf"
                  + File.separator
                  + "OEMRebrand"
                  + File.separator
                  + "Zmonit"
                  + File.separator
                  + "webclient"
                  + File.separator
                  + "images"
                  + File.separator
                  + "ssp-logo-w@2x.png"
            );
            Path destPath = Paths.get(
               System.getProperty("user.dir")
                  + File.separator
                  + ".."
                  + File.separator
                  + "webapps"
                  + File.separator
                  + "adssp"
                  + File.separator
                  + "images"
                  + File.separator
                  + "logos"
                  + File.separator
                  + "customLogo.png"
            );
            FileUtil.replaceFile(srcPath, destPath, false);
            systemUtilityProps.put("LOGO_PATH", "images/logos/customLogo.png");
         }

         ADSSPPersUtil.updateSystemUtilityProps(systemUtilityProps, true);
         com.manageengine.ads.fw.personalize.PersonalizeHandler.updateADSSystemDefaults("BROWSER_TITLE", "adssp.common.text.product_title");
         String statusText = rb.getString("adssp.common.settings.restored_success");
         status.put("sSTATUS", statusText);
         status.put("PERSONALIZE_DATA", PersonalizeHandler.getUserRebrandingSettings(loginId, rb));
      } catch (Exception var13) {
         status.put("eSTATUS", "adssp.common.settings.failed_to_restore");
         logger.log(Level.SEVERE, ":: Exception occurred in restoreDefaultRebrandingSettings :: " + var13.getMessage(), (Throwable)var13);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, status.toString());
   }

   public void setUserPersonalizeSettings(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject statusProps = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Boolean isLangChanged = Boolean.parseBoolean(request.getParameter("IS_LANG_CHANGED"));
         JSONObject personalizeSettings = new JSONObject();
         personalizeSettings.put("FLAT_UI_THEME", request.getParameter("FLAT_UI_THEME"));
         personalizeSettings.put("THEME_COLOR", request.getParameter("THEME_COLOR"));
         personalizeSettings.put("FLAT_UI_CSS", request.getParameter("FLAT_UI_CSS"));
         personalizeSettings.put("NAMING_FORMAT_ID", request.getParameter("NAMING_FORMAT_ID"));
         if (this.validate(personalizeSettings)) {
            PersonalizeHandler.setUserPersonal(loginId, personalizeSettings);
            Long localeId = Long.parseLong(request.getParameter("LOCALE_ID"));
            if (localeId.equals(0L)) {
               Locale locale = request.getLocale();
               ResourceBundleMgr.getInstance().updateLocaleDetails(localeId, locale.getLanguage(), locale.getCountry());
            }

            ResourceBundleMgr.getInstance().setUserLocale(loginId, localeId, request);
            rb = ResourceBundleMgr.getInstance().getBundle(request);
         }

         String statusText = rb.getString("adssp.admin.general.adsearch.update_success");
         if (isLangChanged) {
            statusText = statusText + " " + rb.getString("adssp.personalize.change_language_text") + " <img src=\"images/circle-dotted-loader.gif\"/>";
         }

         statusProps.put("sSTATUS", statusText);
         statusProps.put("PERSONALIZE_DATA", PersonalizeHandler.getUserPersonalizedSettings(loginId));
      } catch (Exception var10) {
         statusProps.put("eSTATUS", "adssp.common.settings.failed_to_restore");
         logger.log(Level.SEVERE, ":: Exception occurred in setUserPersonalizeSettings :: " + var10.getMessage(), (Throwable)var10);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, statusProps.toString());
   }
}
