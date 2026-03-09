package com.manageengine.adssp.server.util;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.logging.LoggerUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class ADSSPPersUtil {
   private static Logger logger = Logger.getLogger(ADSSPPersUtil.class.getName());
   public static final String WEB_FILE = "conf\\web.xml";
   public static final String SYSTEM_UTILITY_TABLE = "SystemUtility";
   public static final String USER_DISCLAIMER_ENABLE_STATUS = "USER_DISCLAIMER_ENABLE_STATUS";
   public static final String CUSTOMIZED_HTML_LOGIN_ENABLED = "CUSTOMIZED_HTML_LOGIN_ENABLED";
   public static final String ACCESS_LOG_CONF = "ACCESS_LOG_CONF";
   public static final String ALLOWED_MOBILE_CHARS = "ALLOWED_MOBILE_CHARS";
   public static final String ALLOW_TECHNICIAN_CONCURRENT_LOGIN = "ALLOW_TECHNICIAN_CONCURRENT_LOGIN";
   public static final String AUDIOCAPTCHA = "audioCaptcha";
   public static final String DENY_CONCURRENT_LOGIN = "DENY_CONCURRENT_LOGIN";
   public static final String DEVELOPMENT_MODE = "DEVELOPMENT_MODE";
   public static final String USE_PS_CP = "USE_PS_CP";
   public static final String USE_THAI_CALENDAR = "USE_THAI_CALENDAR";
   public static final String DONT_FORCE_UNLOCK_ACC_MAIL = "DONT_FORCE_UNLOCK_ACC_MAIL";
   public static final String DONT_NOTIFY_IF_NO_REPORT = "DONT_NOTIFY_IF_NO_REPORT";
   public static final String DOWN_LEVEL_USERNAME = "DOWN_LEVEL_USERNAME";
   public static final String EA_ADDON_RESTRICT_EXEMPTED = "EA_ADDON_RESTRICT_EXEMPTED";
   public static final String EDITPOLICY = "editPwdPolicy";
   public static final String ENABLE_ALL_FEATURES = "ENABLE_ALL_FEATURES";
   public static final String ENABLE_HTTPONLY = "ENABLE_HTTPONLY";
   public static final String ENCRYPT_PASSWORD = "ENCRYPT_PASSWORD";
   public static final String PII_CLIENT_ENCRYPTION_ENABLED = "PII_CLIENT_ENCRYPTION_ENABLED";
   public static final String COMPARE_PASSWORD_LAST_SET_ON_SYNC = "COMPARE_PASSWORD_LAST_SET_ON_SYNC";
   public static final String REDIRECT_TO_DEFAULT_TAB = "REDIRECT_TO_DEFAULT_TAB";
   public static final List<String> SECURE_CIPHER_SUITES_LIST = Arrays.asList(
      "TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384", "TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384"
   );
   public static final String SUPRESS_VPN_MFA_BACKUP_FAILURE_AUDIT = "SUPRESS_VPN_MFA_BACKUP_FAILURE_AUDIT";
   public static final String EXCLUDE_POLICY_MISMATCH = "EXCLUDE_POLICY_MISMATCH";
   public static final String FIRST_LOG_IN = "FIRST_LOG_IN";
   public static final String FREE_TOOL_REG_MAIL = "FREE_TOOL_REG_MAIL";
   public static final String FORCE_ADMIN_POPUP = "FORCE_ADMIN_POPUP";
   public static final String HIDE_MACCESS_BUTTON = "HIDE_MACCESS_BUTTON";
   public static final String HIDEADMINDIV = "hideAdminDiv";
   public static final String HIDE_MOBILE_SITE = "HIDE_MOBILE_SITE";
   public static final String HIBP = "HIBP";
   public static final String HIDE_DU_HELP = "HIDE_DU_HELP";
   public static final String HIDE_UA_MOBILE = "HIDE_UA_MOBILE";
   public static final String ISAWSIMAGE = "isAWSImage";
   public static final String INSTALL_TIME = "INSTALL_TIME";
   public static final String INCLUDE_SAML_TFA_LOGIN = "INCLUDE_SAML_TFA_LOGIN";
   public static final String IS_PASSWORD_CHANGED = "IS_PASSWORD_CHANGED";
   public static final int PASSWORD_CHANGED = 1;
   public static final int PASSWORD_NOT_CHANGED = 2;
   public static final int PASSWORD_CHANGED_TO_DEFAULT = 4;
   public static final String IP_RESTRICT_CHECKED = "IP_RESTRICT_CHECKED";
   public static final String IP_RESTRICT_ADMIN_LOGIN = "IP_RESTRICT_ADMIN_LOGIN";
   public static final String IS_SAML_LOGIN_AUTO_REDIRECT = "IS_SAML_LOGIN_AUTO_REDIRECT";
   public static final String IS_SMTP_SERVER_CONFIGURED = "IS_SMTP_SERVER_CONFIGURED";
   public static final String IS_ENCRYPTION_ENABLED = "IS_ENCRYPTION_ENABLED";
   public static final String ISLANGSELECTIONENABLED = "langSelectionEnabled";
   public static final String LDAPSSL = "LdapSSL";
   public static final String LOGLEVEL = "LogLevel";
   public static final String MAX_VC_RETRY_COUNT = "MAX_VC_RETRY_COUNT";
   public static final String NOTIFY_SECONDARY = "NOTIFY_SECONDARY";
   public static final String NOTIFY_SECONDARY_MOBILE = "NOTIFY_SECONDARY_MOBILE";
   public static final String ENABLE_NOTIFY_SECONDARY_MOBILE = "ENABLE_NOTIFY_SECONDARY_MOBILE";
   public static final String ENABLE_NOTIFY_SECONDARY = "ENABLE_NOTIFY_SECONDARY";
   public static final String NOTIFY_UNUSED_LICENSE_LIMIT = "NOTIFY_UNUSED_LICENSE_LIMIT";
   public static final String ADMIN_MOBILE_NO = "ADMIN_MOBILE_NO";
   public static final String OTHERLOGINATTRIBUTES = "otherLoginAttributes";
   public static final String ORIGIN_BUILD_NUMBER = "ORIGIN_BUILD_NUMBER";
   public static final String RESTRICT_ZOHO_DOMAIN = "RESTRICT_ZOHO_DOMAIN";
   public static final String REQUEST_TIMEOUT = "REQUEST_TIMEOUT";
   public static final String RSA_AUTH_MAPPING_ATTR = "RSA_AUTH_MAPPING_ATTR";
   public static final String SINGLESIGNON = "SingleSignOn";
   public static final String SINGLE_LOGIN = "SINGLE_LOGIN";
   public static final String SELECTDOMAINOPTION = "selectDomainOption";
   public static final String SECURE_LINK_EXPIRY_TIME = "SECURE_LINK_EXPIRY_TIME";
   public static final String SESSION_EXPIRY_TIME = "SESSION_EXPIRY_TIME";
   public static final String SHOW_CAPTCHA_LOGIN_PAGE = "SHOW_CAPTCHA_LOGIN_PAGE";
   public static final String SHOW_CAPTCHA_RUL_PAGE = "SHOW_CAPTCHA_RUL_PAGE";
   public static final String SHOWDOMAINBOX = "showDomainBox";
   public static final String IS_LOCAL_USER_FEATURE_ENABLED = "IS_LOCAL_USER_FEATURE_ENABLED";
   public static final String LOGON_AGENT_REGISTRY_SYNC = "LOGON_AGENT_REGISTRY_SYNC";
   public static final String SSOAUTHTYPE = "SSOAuthType";
   public static final String SSL = "SSL";
   public static final String START_SERVER_ON_BOOTUP = "START_SERVER_ON_BOOTUP";
   public static final String USAGE_STATISTICS = "USAGE_STATISTICS";
   public static final String CLICKATELL_PREFIX = "CLICKATELL_PREFIX";
   public static final String SMTP_CUSTOM_SMS = "SMTPCustomSMS";
   public static final String HTTP_CUSTOM_SMS = "HTTPCustomSMS";
   public static final String SMPP_CUSTOM_SMS = "SMPPCustomSMS";
   public static final String HTTP_SMS_ENCODING_TYPE = "HTTP_SMS_ENCODING_TYPE";
   public static final String SMS_SMPP_ENCODING_TYPE = "SMS_SMPP_ENCODING_TYPE";
   public static final String SEND_PARAMS_IN_URL_FOR_POST = "SEND_PARAMS_IN_URL_FOR_POST";
   public static final String MAIL_ATTACHMENT_MAX_SIZE = "MAIL_ATTACHMENT_MAX_SIZE";
   public static final String LOGON_BUTTON_PROPERTIES = "[{\"ACTION\":\"USER_LOGIN\",\"IS_ENABLED\":true,\"TEXT_KEY\":\"adssp.common.text.sign_in\"},{\"ACTION\":\"RESET_PWD\",\"IS_ENABLED\":true,\"TEXT_KEY\":\"adssp.login.common.text.forgot_password\"},{\"ACTION\":\"UNLOCK_ACCOUNT\",\"IS_ENABLED\":true,\"TEXT_KEY\":\"adssp.login.admin_page.self_service_admin_login.unlock_account\"}]";
   public static final String LOGON_HELP_CARD_PROPERTIES = "{\"IS_HELP_CARD_ENABLED\":\"false\",\"HELP_CARD_CONTENT\":\"adssp.login.help_card_content\"}";
   public static final String LOGO_PATH_BLACK = "images/ssp-logo-b@2x.png";
   public static final String LOGO_PATH_WHITE = "images/ssp-logo-w@2x.png";
   public static final String DEFAULT_FAV_ICON_PATH = "images/adssp_favicon.ico";
   public static final String DEFAULT_LOGIN_BG_IMAGE_PATH = "images/ssp-login-page.png";
   public static final String DEFAULT_TITLE = "adssp.common.text.product_title";
   public static final String DENY_LOGIN_MACHINE_MFA_ENROLLMENT_CREDENTIALS_MISMATCH = "DENY_LOGIN_MACHINE_MFA_ENROLLMENT_CREDENTIALS_MISMATCH";
   public static final String PREVENT_USERNAME_ENUMERATION = "PREVENT_USERNAME_ENUMERATION";
   public static final String IS_SQA_CONFIGURED_FOR_ENUMERATION = "IS_SQA_CONFIGURED_FOR_ENUMERATION";
   public static final String IS_MAIL_CONFIGURED_FOR_ENUMERATION = "IS_MAIL_CONFIGURED_FOR_ENUMERATION";
   public static final String IS_ADVANCED_ENUMERATION_ENABLED = "IS_ADVANCED_ENUMERATION_ENABLED";
   public static final String ENUMERATION_SESSION_EXPIRY_TIME = "ENUMERATION_SESSION_EXPIRY_TIME";
   public static final String ATTACHMENT_FILES_LIMIT = "ATTACHMENT_FILES_LIMIT";
   public static final String RESTRICT_LOGON_AGENT_DEPRECATED_APIS = "RESTRICT_LOGON_AGENT_DEPRECATED_APIS";
   public static final String PURGE_PERIOD_FOR_UNUSED_AGENT_DETAILS = "PURGE_PERIOD_FOR_UNUSED_AGENT_DETAILS";
   public static final String ALLOW_YUBIKEY_MULTIUSER_ENROLLMENT = "ALLOW_YUBIKEY_MULTIUSER_ENROLLMENT";
   public static final String IS_PSA_BACKWARD_COMPATIBILITY = "IS_PSA_BACKWARD_COMPATIBILITY";
   public static final String IS_EMFA_USER_UNITS_ENABLED = "IS_EMFA_USER_UNITS_ENABLED";
   public static final String ALLOW_PUSH_MFA_SAME_DEVICE = "ALLOW_PUSH_MFA_SAME_DEVICE";
   public static final String SAME_SITE_VALUE = "SAME_SITE_VALUE";
   public static final String MAX_MAILATTACHMENT_THRESHOLD = "MAX_MAILATTACHMENT_THRESHOLD";
   public static final String ALLOW_APP_LOGIN_WITHOUT_MFA_IN_OLD_VERSION = "ALLOW_APP_LOGIN_WITHOUT_MFA_IN_OLD_VERSION";
   public static final String ENABLE_ZIP_CRYPTO = "ENABLE_ZIP_CRYPTO";
   public static final String IGNORE_ONE_AUTH_TOKEN_HASHING = "IGNORE_ONE_AUTH_TOKEN_HASHING";
   public static final String INCLUDE_CERT_DETAILS_IN_MDM = "INCLUDE_CERT_DETAILS_IN_MDM";
   public static final String RESTRICT_OWA_AGENT_DEPRECATED_VERSIONS = "RESTRICT_OWA_AGENT_DEPRECATED_VERSIONS";
   public static final String[] ALLOWED_PARAMS = new String[]{
      "ADSSP_DEFAULT_ADMIN_MFA_BYPASS_ENABLED",
      "ALLOW_PUSH_MFA_SAME_DEVICE",
      "ALLOW_TECHNICIAN_CONCURRENT_LOGIN",
      "ALLOW_YUBIKEY_MULTIUSER_ENROLLMENT",
      "ALLOWED_MOBILE_CHARS",
      "ATTACHMENT_FILES_LIMIT",
      "BACKUP_VERIFICATION_CODE_LENGTH",
      "CLICKATELL_PREFIX",
      "DONT_FORCE_UNLOCK_ACC_MAIL",
      "DONT_NOTIFY_IF_NO_REPORT",
      "DOWN_LEVEL_USERNAME",
      "ENABLE_HTTPONLY",
      "EXECUTE_SCRIPT_IF_RESET_UNLOCK_FAILS",
      "HIDE_APP_SUGGESTION",
      "HTTPCustomSMS",
      "HIDE_DESKTOPSITE",
      "HTTP_SMS_ENCODING_TYPE",
      "INCLUDE_SAML_TFA_LOGIN",
      "IS_EMFA_USER_UNITS_ENABLED",
      "IS_OU_OPTIMIZE_SYNC_PERFORMED",
      "IS_SAML_LOGIN_AUTO_REDIRECT",
      "MAIL_ATTACHMENT_MAX_SIZE",
      "MAX_VC_RETRY_COUNT",
      "PUSH_CONFIG_ALERT_DISABLE_PERIOD",
      "REDIRECT_TO_DEFAULT_TAB",
      "REQUEST_TIMEOUT",
      "RSA_AUTH_MAPPING_ATTR",
      "SECURE_LINK_EXPIRY_TIME",
      "SEND_PARAMS_IN_URL_FOR_POST",
      "SHOW_LIMITED_SS_RESULT",
      "SINGLE_LOGIN",
      "SMTPCustomSMS",
      "SMS_SMPP_ENCODING_TYPE",
      "SMPPCustomSMS",
      "SUPRESS_VPN_MFA_BACKUP_FAILURE_AUDIT",
      "TOTP_AUTH_VARIANCE",
      "USE_PS_CP",
      "USE_THAI_CALENDAR",
      "USER_PROVISIONING_RETRY_LIMIT",
      "USER_PROVISIONING_RETRY_LIMIT_TIME_FRAME",
      "RESTRICT_OWA_AGENT_DEPRECATED_VERSIONS",
      "SMS_MAIL_RESEND_LIMIT_TIME_FRAME",
      "RADIUS_AUTHN_AVOID_SESSION_DESTROY_ON_REJECT",
      "LOGON_AGENT_REGISTRY_SYNC",
      "ALLOW_OAUTH_RESP_TYPE_SETTINGS"
   };
   public static final String MAX_LIMIT_FOR_SAML_ASSERTION_MULTI_VALUED_ATTRIBUTE = "MAX_LIMIT_FOR_SAML_ASSERTION_MULTI_VALUED_ATTRIBUTE";
   public static final String FIDO_MACHINE_MFA_COSE_ALGORITHM_TYPE = "FIDO_MACHINE_MFA_COSE_ALGORITHM_TYPE";
   public static final String ALLOW_FIDO_QR_FOR_MACHINE_LOGIN = "ALLOW_FIDO_QR_FOR_MACHINE_LOGIN";
   public static final String IGNORE_AUTO_LOGIN_TOKEN_HASHING = "IGNORE_AUTO_LOGIN_TOKEN_HASHING";

   public static String getSyMParameter(String paramKey) {
      return getSyMParameter(paramKey, false);
   }

   public static String getSyMParameter(String paramKey, boolean isCachedPersistence) {
      logger.log(Level.FINE, "Entering getSyMParameter with key: {0} isCached: {0}", new String[]{paramKey, String.valueOf(isCachedPersistence)});
      String paramValue = null;

      try {
         Column col = new Column("SystemParams", "PARAM_NAME");
         Criteria criteria = new Criteria(col, paramKey, 0);
         DataObject symParamDO = null;
         if (isCachedPersistence) {
            symParamDO = DBUtil.getCachedPersistence().get("SystemParams", criteria);
         } else {
            symParamDO = DBUtil.getPersistenceLite().get("SystemParams", criteria);
         }

         if (!symParamDO.isEmpty()) {
            Row sfrow = symParamDO.getFirstRow("SystemParams");
            paramValue = (String)sfrow.get("PARAM_VALUE");
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Caught exception while retrieving Parameter:" + paramKey + " from DB.", (Throwable)var10);
      } finally {
         logger.log(Level.FINE, "Exiting getSyMParameter with value {0}", paramValue);
      }

      return paramValue;
   }

   public static Boolean getSymParamInBool(String paramKey) {
      String paramValue = getSyMParameter(paramKey);
      return StrUtil.isEmpty(paramValue) ? false : Boolean.parseBoolean(paramValue);
   }

   public static JSONArray getAllSystemParams() {
      JSONArray paramslist = new JSONArray();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SystemParams"));
      selectQuery.addSelectColumn(Column.getColumn("SystemParams", "*"));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("SystemParams", "PARAM_NAME"), true));
      Criteria criteria = new Criteria(Column.getColumn("SystemParams", "PARAM_NAME"), ALLOWED_PARAMS, 8);
      selectQuery.setCriteria(criteria);

      try {
         DataObject dataObj = CommonUtil.getPersistence().get(selectQuery);
         if (!dataObj.isEmpty()) {
            Iterator rows = dataObj.getRows("SystemParams");

            while (rows.hasNext()) {
               JSONObject params = new JSONObject();
               Row row = (Row)rows.next();
               params.put("PARAM_NAME", row.get("PARAM_NAME"));
               params.put("PARAM_VALUE", row.get("PARAM_VALUE"));
               paramslist.put(params);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in getSystemParams :" + var7.getMessage());
      }

      return paramslist;
   }

   public static void updateSyMParameter(String paramName, String paramValue) {
      try {
         Column col = new Column("SystemParams", "PARAM_NAME");
         Criteria criteria = new Criteria(col, paramName, 0);
         DataObject symParamDO = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("SystemParams", criteria);
         String Loginid = "";
         if (AuthUtil.getUserCredential() != null) {
            Loginid = "Login id : " + AuthUtil.getUserCredential().getLoginId();
         }

         if (symParamDO.isEmpty()) {
            Row symParamRow = new Row("SystemParams");
            symParamRow.set("PARAM_NAME", paramName);
            symParamRow.set("PARAM_VALUE", paramValue);
            symParamDO.addRow(symParamRow);
            com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).add(symParamDO);
            logger.log(Level.INFO, "Parameter added in DB:- param name: " + paramName + "  param value: " + paramValue + " " + Loginid);
         } else {
            Row symParamRow = symParamDO.getFirstRow("SystemParams");
            symParamRow.set("PARAM_VALUE", paramValue);
            symParamDO.updateRow(symParamRow);
            com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).update(symParamDO);
            logger.log(Level.INFO, "Parameter updated in DB:- param name: " + paramName + "  param value: " + paramValue + " " + Loginid);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Caught exception while updating Parameter:" + paramName + " in DB.", (Throwable)var7);
      }
   }

   public static void removeSyMParameter(String paramName) {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("SystemParams");
         deleteQuery.setCriteria(new Criteria(new Column("SystemParams", "PARAM_NAME"), paramName, 0));
         com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).delete(deleteQuery);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Caught exception while removig Parameter:" + paramName + " in DB.", (Throwable)var2);
      }
   }

   public static String getCurrentLogLevel() throws Exception {
      String level = null;

      try {
         level = getSyMParameter("LogLevel");
         if (level == null) {
            level = "NORMAL";
            updateSyMParameter("LogLevel", level);
         }

         return level;
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Caught exception while getting current log level. ", (Throwable)var2);
         throw var2;
      }
   }

   public static void changeAccessLogLevel(String level) {
      if (level.equalsIgnoreCase("true")) {
         level = "INFO";
         logger.log(Level.INFO, "Starts setting the accesslog pattern in server.xml-- loglevel: true");
         changeAccessLogPattern(
            System.getProperty("server.home") + "\\conf\\Server.xml",
            "%u %U %I %S %a %A %m %t [%{begin:HH:mm:ss.SSS}t] %D %s %X %b \"%{Referer}i\" \"%{User-Agent}i\""
         );
         logger.log(Level.INFO, "Finished setting the accesslog pattern in server.xml -- loglevel: true");
      } else if (level.equalsIgnoreCase("false")) {
         level = "ALL";
         logger.log(Level.INFO, "Starts setting the accesslog level pattern in server.xml -- loglevel: false");
         changeAccessLogPattern(
            System.getProperty("server.home") + "\\conf\\Server.xml",
            "%u %U %I %a %A %m %t [%{begin:HH:mm:ss.SSS}t] %D %s %X %b \"%{Referer}i\" \"%{User-Agent}i\""
         );
         logger.log(Level.INFO, "Finished setting the accesslog level pattern in server.xml -- loglevel: false");
      }
   }

   public static void changeAccessLogPattern(String filePath, String accessLogPattern) {
      try {
         logger.log(Level.INFO, "Filepath " + filePath + " \t pattern " + accessLogPattern);
         logger.log(Level.INFO, "Changing the access log pattern starts");
         Element rootElement = null;
         boolean result = false;
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         File logFile = new File(filePath);
         Document document = factory.newDocumentBuilder().parse(logFile);
         rootElement = document.getDocumentElement();
         logger.log(Level.INFO, " RootElementName:" + rootElement.getTagName());
         NodeList nlist = rootElement.getElementsByTagName("Service");

         for (int j = 0; j < nlist.getLength(); j++) {
            Node nl = nlist.item(j);
            NodeList clist = ((Element)nl).getElementsByTagName("Valve");
            logger.log(Level.INFO, "Valve length is " + clist.getLength());

            for (int k = 0; k < clist.getLength(); k++) {
               Node cl = clist.item(k);
               String nodeName = ((Element)cl).getAttribute("pattern");
               String prefix = ((Element)cl).getAttribute("prefix");
               logger.log(Level.INFO, " Replaced old pattern  " + nodeName + " with new pattern  " + accessLogPattern);
               if (nodeName != null && prefix != null && prefix.startsWith("access")) {
                  ((Element)cl).setAttribute("pattern", accessLogPattern);
               }

               result = true;
            }
         }

         if (result) {
            logger.log(Level.INFO, "Write to file starts");
            writeToFile2(rootElement, filePath);
         }
      } catch (Exception var15) {
         logger.log(Level.WARNING, "Caught exception while changing access log pattern in server.xm: " + var15);
         var15.printStackTrace();
      }
   }

   public static String checkLDAPSSL() throws Exception {
      String ssl = null;

      try {
         ssl = getSyMParameter("LdapSSL");
         if (ssl == null) {
            ssl = "false";
            updateSyMParameter("LdapSSL", ssl);
         }

         if (ssl.equalsIgnoreCase("true")) {
            ssl = "true";
         }

         return ssl;
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Caught exception while checking ldapssl. ", (Throwable)var2);
         throw var2;
      }
   }

   public static Boolean checkSSLEnabled() {
      String filePath = "..\\conf\\Server.xml";
      boolean check = false;

      try {
         logger.log(Level.INFO, "Getting SSLEnabled status starts...");
         Element rootElement = null;
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         File logFile = new File(filePath);
         Document document = factory.newDocumentBuilder().parse(logFile);
         rootElement = document.getDocumentElement();
         logger.log(Level.INFO, " RootElementName:" + rootElement.getTagName());
         NodeList childNodelist = rootElement.getChildNodes();
         int childNodelistLength = childNodelist.getLength();
         logger.log(Level.INFO, "ChildNodelist         :" + childNodelist);
         logger.log(Level.INFO, "ChildNodelist length  :" + childNodelistLength);

         for (int i = 0; i < childNodelistLength; i++) {
            Node childNode = childNodelist.item(i);
            String childNodeName = childNode.getNodeName();
            logger.log(Level.INFO, "ChildNodeName  :" + childNodeName);
            if (childNodeName.equalsIgnoreCase("Service")) {
               logger.log(Level.INFO, "Getting the Node...");
               NodeList subChildNodelist = ((Element)childNode).getElementsByTagName("Connector");
               int subChildNodelistlength = subChildNodelist.getLength();
               logger.log(Level.INFO, "SubChildNodelist     :" + subChildNodelist);
               logger.log(Level.INFO, "SubChildNodelist length  :" + subChildNodelistlength);

               for (int j = 0; j < subChildNodelistlength; j++) {
                  Node subChildNode = subChildNodelist.item(j);
                  String subChildNodeValue = ((Element)subChildNode).getAttribute("name");
                  if (subChildNodeValue.equalsIgnoreCase("SSL")) {
                     check = true;
                     if (!isSSLEnabled()) {
                        updateSyMParameter("SSL", "true");
                     }
                  }
               }

               logger.log(Level.INFO, "Getting SSLEnabled status Finished...");
            }
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "Exception while ADSSPPersUtil.checkSSLEnabled :: ", (Throwable)var16);
      }

      return check;
   }

   public static String getEncryptedKeyStorePassword() {
      String keystorePass = "adventnet";

      try {
         DataObject keyStoreDO = com.manageengine.ads.fw.util.CommonUtil.getCachedPersistence().get("SystemUtility", (Criteria)null);
         if (!keyStoreDO.isEmpty()) {
            Row row = keyStoreDO.getFirstRow("SystemUtility");
            String keystorePassFromDB = (String)row.get("KEYSTORE_PASSWORD");
            if (keystorePassFromDB != null && keystorePassFromDB.length() != 0) {
               keystorePass = keystorePassFromDB;
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Caught exception while retrieving the keystore password", (Throwable)var4);
      }

      return keystorePass;
   }

   public static void setEncryptedKeyStorePassword(String keystorePassword) {
      try {
         DataObject keyStoreDO = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("SystemUtility", (Criteria)null);
         if (!keyStoreDO.isEmpty()) {
            Row row = keyStoreDO.getFirstRow("SystemUtility");
            row.set("KEYSTORE_PASSWORD", keystorePassword);
            keyStoreDO.updateRow(row);
            com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).update(keyStoreDO);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Caught exception while retrieving the keystore password", (Throwable)var3);
      }
   }

   public static void setKeyStorePassword(String filePath, String keystorePassword) {
      try {
         logger.log(Level.INFO, "change keystorePass starts");
         Element rootElement = null;
         boolean check = false;
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         File logFile = new File(filePath);
         Document document = factory.newDocumentBuilder().parse(logFile);
         rootElement = document.getDocumentElement();
         logger.log(Level.INFO, " Element Name:" + rootElement.getTagName());
         NodeList childNodelist = rootElement.getChildNodes();
         int childNodelistlength = childNodelist.getLength();
         logger.log(Level.INFO, "ChildNodelist    :" + childNodelist);
         logger.log(Level.INFO, "ChildNodelist length  :" + childNodelistlength);

         for (int i = 0; i < childNodelistlength; i++) {
            Node childNode = childNodelist.item(i);
            String childNodeName = childNode.getNodeName();
            if (childNodeName.equalsIgnoreCase("Service")) {
               NodeList subChildNodelist = ((Element)childNode).getElementsByTagName("Connector");
               int subChildNodelistlength = subChildNodelist.getLength();
               logger.log(Level.INFO, "SubChildNodelist     :" + subChildNodelist);
               logger.log(Level.INFO, "SubChildNodelist length  :" + subChildNodelistlength);

               for (int j = 0; j < subChildNodelistlength; j++) {
                  Node subChildNode = subChildNodelist.item(j);
                  String subChildNodeValue = ((Element)subChildNode).getAttribute("name");
                  if (subChildNodeValue.equalsIgnoreCase("SSL")) {
                     logger.log(Level.INFO, "Inside SSL Connector");
                     check = true;
                     ((Element)subChildNode).setAttribute("keystorePass", keystorePassword);
                  } else {
                     logger.log(Level.INFO, "");
                  }
               }
            }
         }

         if (check) {
            writeToFile2(rootElement, filePath);
         }

         logger.log(Level.INFO, "change keystorePass finished");
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception while ADSSPPersUtil.setKeyStorePassword :: ", (Throwable)var18);
      }
   }

   public static void writeToFile2(Element rootElement, String fileName) {
      try {
         logger.log(Level.INFO, "writeToFile2 starts");
         TransformerFactory fac = TransformerFactory.newInstance();
         Transformer trans = fac.newTransformer();
         trans.setOutputProperty("indent", "yes");
         DOMSource domSource = new DOMSource(rootElement);
         FileWriter writer = new FileWriter(new File(fileName));
         StreamResult streamResult = new StreamResult(writer);
         trans.transform(domSource, streamResult);
         if (writer != null) {
            writer.flush();
            writer.close();
         }

         logger.log(Level.INFO, "writeToFile2 Finished");
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception while ADSSPPersUtil.writeToFile2 :: ", (Throwable)var7);
      }
   }

   public static String getKeyStorePassword(String filePath) {
      try {
         logger.log(Level.INFO, "getting keystorePass");
         Element rootElement = null;
         boolean check = false;
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         File logFile = new File(filePath);
         Document document = factory.newDocumentBuilder().parse(logFile);
         rootElement = document.getDocumentElement();
         logger.log(Level.INFO, " Element Name:" + rootElement.getTagName());
         NodeList childNodelist = rootElement.getChildNodes();
         int childNodelistlength = childNodelist.getLength();
         logger.log(Level.INFO, "ChildNodelist    :" + childNodelist);
         logger.log(Level.INFO, "ChildNodelist length  :" + childNodelistlength);

         for (int i = 0; i < childNodelistlength; i++) {
            Node childNode = childNodelist.item(i);
            String childNodeName = childNode.getNodeName();
            if (childNodeName.equalsIgnoreCase("Service")) {
               NodeList subChildNodelist = ((Element)childNode).getElementsByTagName("Connector");
               int subChildNodelistlength = subChildNodelist.getLength();
               logger.log(Level.INFO, "SubChildNodelist     :" + subChildNodelist);
               logger.log(Level.INFO, "SubChildNodelist length  :" + subChildNodelistlength);

               for (int j = 0; j < subChildNodelistlength; j++) {
                  Node subChildNode = subChildNodelist.item(j);
                  String subChildNodeValue = ((Element)subChildNode).getAttribute("name");
                  String pass = ((Element)subChildNode).getAttribute("keystorePass");
                  if (subChildNodeValue.equalsIgnoreCase("SSL")) {
                     logger.log(Level.INFO, "Inside SSL Connector");
                     return pass;
                  }
               }
            }
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception while ADSSPPersUtil.getKeyStorePassword :: ", (Throwable)var18);
      }

      return null;
   }

   public static void changeLogLevel(String level) throws Exception {
      if (level != null) {
         try {
            logger.log(Level.INFO, "Starts setting the LogLevel");
            setLogLevel(level);
            logger.log(Level.INFO, "Finished setting the LogLevel");
            logger.log(Level.INFO, "Starts updating the LogLevel in DB");
            String dblevel = getSyMParameter("LogLevel");
            if (dblevel != null && dblevel.equalsIgnoreCase(level)) {
               logger.log(Level.INFO, "Both DB Loglevel and input Loglevel are same");
            } else {
               updateSyMParameter("LogLevel", level);
            }

            logger.log(Level.INFO, "Finished updating the LogLevel in DB");
         } catch (Exception var2) {
            logger.log(Level.SEVERE, "Caught exception while changing log level to: " + level, (Throwable)var2);
            throw var2;
         }
      }
   }

   private static void setLogLevel(String level) {
      logger.log(Level.INFO, "Input loglevel string: " + level);
      if (level != null) {
         if (level.equalsIgnoreCase("NORMAL")) {
            level = "INFO";
         } else if (level.equalsIgnoreCase("DEBUG")) {
            level = "ALL";
         }

         String changedLoggers = "";
         List loggerNames = new ArrayList();
         loggerNames.add("ADSMLogger");
         loggerNames.add("ADMangLogger");
         loggerNames.add("DelegLogger");
         loggerNames.add("ADSLogger");
         loggerNames.add("LBLogger");
         loggerNames.add("com.manageengine.ads.fw");
         loggerNames.add("IDMFLogger");
         loggerNames.add("com.manageengine.idmf.fw");
         loggerNames.add("com.manageengine.adssp");
         loggerNames.add("com.adventnet.sym");
         logger.log(Level.INFO, "LoggerNames are: " + loggerNames);
         if (loggerNames != null && level != null) {
            Level l = Level.parse(level);
            int lsize = loggerNames.size();

            for (int j = 0; j < lsize; j++) {
               String loggerName = (String)loggerNames.get(j);

               try {
                  LoggerUtil.setLoggerLevel(loggerName, l, true);
               } catch (Exception var8) {
                  logger.log(Level.SEVERE, "Exception while ADSSPPersUtil.setLogLevel :: ", (Throwable)var8);
               }
            }
         }
      }
   }

   public static boolean isSSLEnabled() throws Exception {
      try {
         String ssl = getSyMParameter("SSL");
         if (ssl != null) {
            return ssl.equalsIgnoreCase("true");
         } else {
            updateSyMParameter("SSL", "false");
            return false;
         }
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Caught exception while checking ssl. ", (Throwable)var1);
         throw var1;
      }
   }

   public static JSONArray getLocaleSettings() throws Exception {
      JSONArray languageList = new JSONArray();

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("LocaleDetails"));
         sq.addSelectColumn(Column.getColumn("LocaleDetails", "*"));
         sq.setCriteria(null);
         sq.addSortColumn(new SortColumn(Column.getColumn("LocaleDetails", "LOCALE_ID"), true));
         DataObject dObj = com.manageengine.ads.fw.util.CommonUtil.getPersistenceLite().get(sq);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("LocaleDetails");

            while (it.hasNext()) {
               JSONObject locale = new JSONObject();
               Row r = (Row)it.next();
               locale.put("LOCALE_DISPLAY", r.get("LOCALE_DISPLAY"));
               locale.put("LOCALE_ID", r.get("LOCALE_ID"));
               locale.put("LOCALE_LANG_COUNTRY", r.get("LOCALE_LANGUAGE") + "_" + r.get("LOCALE_COUNTRY"));
               languageList.put(locale);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception while ADSSPPersUtil.getLocaleSettings :: ", (Throwable)var6);
      }

      return languageList;
   }

   public static void updateUserDisclaimerSettings(JSONObject userDisclaimerDetails) {
      String tableName = "SystemUtility";

      try {
         DataObject dObj = com.manageengine.ads.fw.util.CommonUtil.getPersistenceLite().get(tableName, (Criteria)null);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow(tableName);
            row.set("USER_DISCLAIMER_TITLE", userDisclaimerDetails.get("USER_DISCLAIMER_TITLE"));
            row.set("USER_DISCLAIMER_CONTENT", userDisclaimerDetails.get("USER_DISCLAIMER_CONTENT"));
            row.set("USER_DISCLAIMER_CHKBOX_CONTENT", userDisclaimerDetails.get("USER_DISCLAIMER_CHKBOX_CONTENT"));
            row.set("USER_DISCLAIMER_AGREE_CHKBOX", userDisclaimerDetails.get("USER_DISCLAIMER_AGREE_CHKBOX"));
            dObj.updateRow(row);
         }

         com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).update(dObj);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception while ADSSPPersUtil.updateUserDisclaimerSettings :: ", (Throwable)var4);
      }
   }

   public static void updateUDEnableSettings(String enableStatus) {
      String tableName = "SystemUtility";

      try {
         DataObject dObj = com.manageengine.ads.fw.util.CommonUtil.getPersistenceLite().get(tableName, (Criteria)null);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow(tableName);
            row.set("USER_DISCLAIMER_ENABLE_STATUS", enableStatus);
            dObj.updateRow(row);
         }

         com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).update(dObj);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception while ADSSPPersUtil.updateUDEnableSettings :: ", (Throwable)var4);
      }
   }

   public static JSONObject getUserDisclaimerSettings() {
      JSONObject userDisclaimerDetails = new JSONObject();
      String tableName = "SystemUtility";

      try {
         DataObject dObj = com.manageengine.ads.fw.util.CommonUtil.getCachedPersistence().get(tableName, (Criteria)null);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow(tableName);
            userDisclaimerDetails.put("USER_DISCLAIMER_ENABLE_STATUS", Boolean.parseBoolean(row.get("USER_DISCLAIMER_ENABLE_STATUS").toString()));
            userDisclaimerDetails.put("USER_DISCLAIMER_TITLE", row.get("USER_DISCLAIMER_TITLE"));
            userDisclaimerDetails.put("USER_DISCLAIMER_CONTENT", CommonUtil.removeUnsafeScripts((String)row.get("USER_DISCLAIMER_CONTENT")));
            userDisclaimerDetails.put("USER_DISCLAIMER_CHKBOX_CONTENT", row.get("USER_DISCLAIMER_CHKBOX_CONTENT"));
            userDisclaimerDetails.put("USER_DISCLAIMER_AGREE_CHKBOX", Boolean.parseBoolean(row.get("USER_DISCLAIMER_AGREE_CHKBOX").toString()));
         }
      } catch (Exception var41) {
         logger.log(Level.SEVERE, "Exception while ADSSPPersUtil.getUserDisclaimerSettings :: ", (Throwable)var41);
      }

      return userDisclaimerDetails;
   }

   public static void updateSystemUtilityProps(JSONObject systemUtilityProps, boolean isReset) {
      try {
         DataObject dObj = com.manageengine.ads.fw.util.CommonUtil.getPersistenceLite().get("SystemUtility", (Criteria)null);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("SystemUtility");
            Iterator keys = systemUtilityProps.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               r.set(key, systemUtilityProps.get(key));
            }

            dObj.updateRow(r);
            com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).update(dObj);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception while ADSSPPersUtil.updateSystemUtilityProps :: ", (Throwable)var6);
      }
   }

   public static JSONObject getSystemUtilityProps() {
      JSONObject systemUtilityProps = new JSONObject();

      try {
         DataObject dataObject = com.manageengine.ads.fw.util.CommonUtil.getPersistenceLite().get("SystemUtility", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("SystemUtility");
            DBUtil.getRowAsJSON(row, systemUtilityProps);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception while ADSSPPersUtil.getSystemUtilityProps :: ", (Throwable)var3);
      }

      return systemUtilityProps;
   }

   public static JSONObject getLogoProps() {
      JSONObject logoProps = new JSONObject();

      try {
         String imageWidth = "200";
         String imageHeight = "50";
         String changedImage = "";
         String title = "ManageEngine - ADSelfService Plus";
         String favicon_path = "/images/ssp-favicon.ico";
         DataObject dObj = com.manageengine.ads.fw.util.CommonUtil.getCachedPersistence().get("SystemUtility", (Criteria)null);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("SystemUtility");
            changedImage = (String)r.get("LOGO_PATH");
            imageWidth = (String)r.get("LOGO_WIDTH");
            imageHeight = (String)r.get("LOGO_HEIGHT");
            title = (String)r.get("TITLE");
            favicon_path = (String)r.get("FAVICON_PATH");
         }

         if (!isDefaultLogo(changedImage)) {
            logoProps.put("LOGO_PATH", changedImage.startsWith("/") ? changedImage : "/".concat(changedImage));
            logoProps.put("LOGO_WIDTH", new Integer(imageWidth));
            logoProps.put("LOGO_HEIGHT", new Integer(imageHeight));
         } else {
            logoProps.put("LOGO_PATH", "images/ssp-logo-w@2x.png");
            logoProps.put("LOGO_WIDTH", 196);
            logoProps.put("LOGO_HEIGHT", 35);
         }

         logoProps.put("TITLE", title);
         logoProps.put("FAVICON_PATH", favicon_path);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception while ADSSPPersUtil.getLogoProps :: ", (Throwable)var8);
      }

      return logoProps;
   }

   public static JSONObject getLogonPageProps() {
      JSONObject logonPageProps = new JSONObject();

      try {
         DataObject dObj = com.manageengine.ads.fw.util.CommonUtil.getCachedPersistence().get("SystemUtility", (Criteria)null);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("SystemUtility");
            ArrayList<String> columns = new ArrayList<String>() {
               {
                  this.add("HOME_VIEW_PROPERTIES");
                  this.add("LOGIN_BG_IMAGE_PATH");
               }
            };
            DBUtil.getRowAsJSON(r, logonPageProps, columns);
            JSONObject homeViewProps = new JSONObject(logonPageProps.optString("HOME_VIEW_PROPERTIES", null));
            logonPageProps.put("LOGON_BUTTON_PROPERTIES", homeViewProps.get("LOGON_BUTTON_PROPERTIES"));
            logonPageProps.put("LOGON_HELP_CARD_PROPERTIES", homeViewProps.get("LOGON_HELP_CARD_PROPERTIES"));
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception while ADSSPPersUtil.getLogonPageProps :: ", (Throwable)var5);
      }

      return logonPageProps;
   }

   public static Boolean isUserDisclaimerEnabled() {
      return Boolean.valueOf((String)DBUtil.getColumnValue("SystemUtility", "USER_DISCLAIMER_ENABLE_STATUS", (Criteria)null));
   }

   public static boolean isUserEnumerationEnabled() {
      return Boolean.parseBoolean(getSyMParameter("PREVENT_USERNAME_ENUMERATION"));
   }

   public static boolean isUserEnumerationForced() {
      return Boolean.parseBoolean(getSyMParameter("IS_ADVANCED_ENUMERATION_ENABLED"));
   }

   public static boolean isSQAConfiguredForEnumeration() {
      return Boolean.parseBoolean(getSyMParameter("IS_SQA_CONFIGURED_FOR_ENUMERATION"));
   }

   public static boolean isMailConfiguredForEnumeration() {
      return Boolean.parseBoolean(getSyMParameter("IS_MAIL_CONFIGURED_FOR_ENUMERATION"));
   }

   public static boolean isThaiCalendarEnabled() {
      return Boolean.parseBoolean(getSyMParameter("USE_THAI_CALENDAR"));
   }

   public static boolean isLocalUserFeatureEnabled() {
      return Boolean.parseBoolean(getSyMParameter("IS_LOCAL_USER_FEATURE_ENABLED", true));
   }

   public static boolean isRegistrySyncEnabled() {
      return Boolean.parseBoolean(getSyMParameter("LOGON_AGENT_REGISTRY_SYNC"));
   }

   public static boolean isDefaultLogo(String logoPath) {
      return logoPath.equalsIgnoreCase("images/me-adssp-logo-b.png")
         || logoPath.equalsIgnoreCase("images/ssp-logo-b@2x.png")
         || logoPath.equalsIgnoreCase("images/ssp-logo-w@2x.png");
   }

   public static String getLocaleDisplayName(JSONArray languageList, String selectedLocale) {
      String localeDisplayName = "";

      try {
         for (int i = 1; i < languageList.length(); i++) {
            JSONObject locale = languageList.optJSONObject(i);
            if (locale.getString("LOCALE_LANG_COUNTRY").equalsIgnoreCase(selectedLocale)) {
               localeDisplayName = locale.getString("LOCALE_DISPLAY");
            }
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception while getLocaleDisplayName method :: " + var5.getMessage(), (Throwable)var5);
      }

      return localeDisplayName;
   }

   public static void updateSymDefaultAdminPasswordFlag(boolean isPasswordChanged, boolean isDefaultPassword) {
      try {
         int val = !isPasswordChanged ? 2 : (isDefaultPassword ? 4 : 1);
         updateSyMParameter("IS_PASSWORD_CHANGED", String.valueOf(val));
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in updateSymDefaultAdminPasswordFlag :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static boolean isAdminPasswordChanged() {
      try {
         int val = Integer.parseInt(getSyMParameter("IS_PASSWORD_CHANGED"));
         return val == 1 || val == 4;
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception in isAdminPasswordChanged :: " + var1.getMessage(), (Throwable)var1);
         return false;
      }
   }
}
