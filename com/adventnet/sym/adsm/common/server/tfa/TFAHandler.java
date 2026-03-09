package com.adventnet.sym.adsm.common.server.tfa;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.SecondaryAttributesHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.configuration.APCModuleHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.duosecurity.duoweb.Base64;
import com.duosecurity.duoweb.DuoWeb;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.RADIUSConfigHandler;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.mfa.authenticators.DUOAuthenticator;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.util.StringUtil;
import com.zoho.framework.utils.crypto.CryptoUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.URL;
import java.net.UnknownHostException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import javax.net.ssl.HttpsURLConnection;
import javax.security.auth.login.LoginException;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONArray;
import org.json.JSONObject;

public class TFAHandler {
   public static final String TFAPROVIDERS_TABLE = "SSPTFAProviderModes";
   public static final String TFAPROVIDERPARAMS_TABLE = "SSPTFAModeParams";
   public static final String TFATRUST_TABLE = "SSPTFATrust";
   public static final String TFAMODEVSPOLICY_TABLE = "SSPTFAModesVsPolicies";
   public static final String TFA_COOKIE_VALIDITY = "TFA_COOKIE_VALIDITY";
   public static final String TFA_STRICT_MODE_DISABLED = "TFA_STRICT_MODE_DISABLED";
   public static final String TFA_VC_CODE_LENGTH = "TFA_VC_CODE_LENGTH";
   public static final String TFA_ENABLE_TRUST_BY_DEFAULT = "TFA_ENABLE_TRUST_BY_DEFAULT";
   public static final String EXCLUDE_TFA_FOR_SAML = "EXCLUDE_TFA_FOR_SAML";
   public static final String EXCLUDE_TFA_FOR_OAUTH = "EXCLUDE_TFA_FOR_OAUTH";
   public static final int TFA_DUOWEB_AKEY_LEN = 40;
   public static final String TFA_DUOWEB_ERR_USER = "adssp.login.tfa.tfa_not_configured";
   public static final String TFA_DUOWEB_ERR_IKEY = "adssp.login.tfa.duoweb_ikey_error";
   public static final String TFA_DUOWEB_ERR_SKEY = "adssp.login.tfa.duoweb_skey_error";
   public static final String TFA_DUOWEB_ERR_AKEY = "adssp.login.tfa.duoweb_akey_error";
   public static final String TFA_DUOWEB_ERR_UNKNOWN = "adssp.login.tfa.duoweb_unknown_error";
   public static final String SUPPORTED_SERVER_PROTOCOL = "[\"PAP\",\"CHAP\",\"MSCHAP\",\"MSCHAP2\"]";
   public static final String SUPPORTED_AUTH_RETRIES = "[\"1\",\"2\",\"5\"]";
   public static final String SUPPORTED_TIME_OUT = "[\"5\",\"10\",\"15\",\"20\"]";
   public static final String SUPPORTED_RADIUS_USER_PREFIX_SUFIX = "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]";
   public static final String SUPPORTED_RADIUS_USER_PREFIX_SUFIX_LABEL = "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]";
   public static final String SUPPORTED_RADIUS_USER_INFIX = "[\"%\\\\%\",\"%@%\",\"%%\"]";
   public static final String SUPPORTED_RADIUS_USER_INFIX_LABEL = "[\"\\\\\",\"@\",\"EMPTY\"]";
   public static final String DUO_WEB_AUTHENTICATOR = "DuoWebAuthenticator";
   public static final ArrayList<String> DUO_SENSITIVE_PARAMS = new ArrayList<String>() {
      {
         this.add("I_KEY_DMP");
         this.add("I_KEY");
         this.add("S_KEY");
         this.add("S_KEY_DMP");
      }
   };

   public static JSONObject getTFAProps() {
      return getTFAProps(true, null);
   }

   public static JSONObject getTFAProps(Long policyId) {
      return getTFAProps(true, policyId);
   }

   public static JSONObject getTFAProps(Boolean adminConfigMode, Long policyId) {
      return getTFAProps(adminConfigMode, policyId, "");
   }

   public static JSONObject getTFAProps(Boolean adminConfigMode, Long policyId, String providerName) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      JSONObject tfaProps = new JSONObject();
      JSONObject tfaProviders = new JSONObject();
      JSONArray providerNames = new JSONArray();

      try {
         JSONObject duoConfigDetails = DUOAuthenticator.getServerProps(policyId);
         JSONObject radiusConfigDetails = RADIUSConfigHandler.getServerProps(policyId, MFAConfigurationHandler.RADIUS_VERIFICATION_ID);
         tfaProps.put("ENABLED", false);
         SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaPamModule"));
         sq.addJoin(new Join("AaaPamModule", "SSPTFAProviderModes", new String[]{"PAMMODULE_ID"}, new String[]{"PROVIDER_ID"}, 2));
         sq.addSelectColumn(Column.getColumn("AaaPamModule", "*"));
         sq.addSelectColumn(Column.getColumn("SSPTFAProviderModes", "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("AaaPamModule", "PAMMODULE_ID"), true));
         sq.addSortColumn(new SortColumn(Column.getColumn("SSPTFAProviderModes", "MODE_ID"), true));
         DataObject obj = CommonUtil.getPersistence().get(sq);
         SelectQuery paramQuery = new SelectQueryImpl(Table.getTable("SSPTFAModeParams"));
         paramQuery.addSelectColumn(Column.getColumn("SSPTFAModeParams", "*"));
         paramQuery.addSortColumn(new SortColumn(Column.getColumn("SSPTFAModeParams", "PARAM_ID"), true));
         DataObject paramObj = CommonUtil.getPersistence().get(paramQuery);
         SelectQuery modePolicyQuery = new SelectQueryImpl(Table.getTable("SSPTFAModesVsPolicies"));
         modePolicyQuery.addSelectColumn(Column.getColumn("SSPTFAModesVsPolicies", "*"));
         DataObject modePolicyObj = CommonUtil.getPersistence().get(modePolicyQuery);
         SelectQuery polNotifQuery = new SelectQueryImpl(Table.getTable("PolicyNotifications"));
         polNotifQuery.addSelectColumn(Column.getColumn("PolicyNotifications", "*"));
         DataObject polNotifObj = CommonUtil.getPersistence().get(polNotifQuery);
         Criteria providerCriteria = "".equals(providerName) ? (Criteria)null : new Criteria(Column.getColumn("AaaPamModule", "NAME"), providerName, 0, false);
         Iterator pamIterator = obj.getRows("AaaPamModule", providerCriteria);

         while (pamIterator.hasNext()) {
            Row pamRow = (Row)pamIterator.next();
            JSONObject tfaProviderProps = new JSONObject();
            tfaProviderProps.put("PROVIDER_ID", pamRow.get("PAMMODULE_ID"));
            Boolean isProviderEnabled = false;
            JSONObject tfaProviderModes = new JSONObject();
            JSONArray modeNames = new JSONArray();
            Iterator it = obj.getRows(
               "SSPTFAProviderModes", new Criteria(Column.getColumn("SSPTFAProviderModes", "PROVIDER_ID"), pamRow.get("PAMMODULE_ID"), 0, false)
            );

            while (it.hasNext()) {
               Row r = (Row)it.next();
               if (r != null) {
                  Boolean isEnabled = false;
                  JSONObject tfaProviderMode = new JSONObject();
                  tfaProviderMode.put("MODE_ID", r.get("MODE_ID"));
                  tfaProviderMode.put("MODE_NAME", r.get("MODE_NAME"));
                  Long notifyId = 23L;
                  if ("EMAIL_VERIFICATION_CODE".equalsIgnoreCase((String)r.get("MODE_NAME"))) {
                     notifyId = 22L;
                  }

                  tfaProviderMode.put("MODE_DISPLAY_NAME", r.get("MODE_DISPLAY_NAME"));
                  tfaProviderMode.put("CONFIG_URL", r.get("CONFIG_URL"));
                  tfaProviderMode.put("AUDIT_TYPE", r.get("AUDIT_TYPE"));
                  if (!tfaProviderProps.has("PROVIDER_NAME")) {
                     tfaProviderProps.put("PROVIDER_NAME", (String)pamRow.get("NAME"));
                     tfaProviderProps.put("PROVIDER_DISPLAY_NAME", r.get("PROVIDER_DISPLAY_NAME"));
                  }

                  if (adminConfigMode) {
                     tfaProviderMode.put("CONFIG_STATUS", getModeConfigurationStatus((String)r.get("MODE_NAME")));
                  }

                  Criteria crit = new Criteria(Column.getColumn("SSPTFAModesVsPolicies", "MODE_ID"), r.get("MODE_ID"), 0);
                  if (policyId != null) {
                     crit = crit.and(new Criteria(Column.getColumn("SSPTFAModesVsPolicies", "POLICY_ID"), policyId, 0));
                  }

                  Iterator modePolicyIterator = modePolicyObj.getRows("SSPTFAModesVsPolicies", crit);

                  while (modePolicyIterator.hasNext()) {
                     Row rw = (Row)modePolicyIterator.next();
                     isEnabled = (Boolean)rw.get("ENABLED");
                  }

                  tfaProviderMode.put("ENABLED", isEnabled);
                  isProviderEnabled = isProviderEnabled || isEnabled;
                  JSONObject tfaProviderParams = new JSONObject();
                  JSONArray paramNameArray = new JSONArray();
                  Iterator paramIterator = paramObj.getRows(
                     "SSPTFAModeParams", new Criteria(Column.getColumn("SSPTFAModeParams", "MODE_ID"), r.get("MODE_ID"), 0, false)
                  );

                  while (paramIterator.hasNext()) {
                     Row paramRow = (Row)paramIterator.next();
                     if (paramRow != null) {
                        JSONObject tfaProviderParam = new JSONObject();
                        String paramName = (String)paramRow.get("PARAM_NAME");
                        tfaProviderParam.put("PARAM_NAME", paramRow.get("PARAM_NAME"));
                        tfaProviderParam.put("PARAM_DISPLAY_NAME", paramRow.get("PARAM_DISPLAY_NAME"));
                        String paramValue = (String)paramRow.get("PARAM_VALUE");
                        if ("DuoWebAuthenticator".equals(tfaProviderProps.optString("PROVIDER_NAME", null))) {
                           if (DUO_SENSITIVE_PARAMS.contains(paramName)) {
                              paramValue = "";
                           } else {
                              paramValue = duoConfigDetails.optString(paramName);
                           }
                        } else if ("VCAuthenticator".equals(tfaProviderProps.optString("PROVIDER_NAME", null))
                           && ("SUBJECT".equals(paramName) || "MESSAGE".equals(paramName))) {
                           Criteria criteria = new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), notifyId, 0);
                           if (policyId != null) {
                              criteria = criteria.and(new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), policyId, 0));
                              Iterator polNotifIterator = polNotifObj.getRows("PolicyNotifications", criteria);

                              while (polNotifIterator.hasNext()) {
                                 Row rw = (Row)polNotifIterator.next();
                                 String columnName = "SUBJECT".equals(paramName) ? "SUBJECT" : "MAIL_CONTENT";
                                 paramValue = (String)rw.get(columnName);
                              }

                              paramValue = paramValue != null ? rb.getString(paramValue) : "";
                           }
                        } else if ("RADIUSAuthenticator".equals(tfaProviderProps.optString("PROVIDER_NAME", null))) {
                           paramValue = radiusConfigDetails.optString(paramName);
                        }

                        tfaProviderParam.put("CONFIG_URL", paramRow.get("CONFIG_URL"));
                        tfaProviderParam.put("PARAM_VALUE", paramValue);
                        tfaProviderParams.put(tfaProviderParam.optString("PARAM_NAME", null), tfaProviderParam);
                        paramNameArray.put(tfaProviderParam.optString("PARAM_NAME", null));
                     }
                  }

                  if ("RADIUSAuthenticator".equals(tfaProviderProps.optString("PROVIDER_NAME", null))) {
                     tfaProviderMode.put("SUPPORTED_SERVER_PROTOCOL", new JSONArray("[\"PAP\",\"CHAP\",\"MSCHAP\",\"MSCHAP2\"]"));
                     tfaProviderMode.put("SUPPORTED_AUTH_RETRIES", new JSONArray("[\"1\",\"2\",\"5\"]"));
                     tfaProviderMode.put("SUPPORTED_TIME_OUT", new JSONArray("[\"5\",\"10\",\"15\",\"20\"]"));
                     tfaProviderMode.put(
                        "SUPPORTED_RADIUS_USER_PREFIX_SUFIX",
                        new JSONArray(
                           "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
                        )
                     );
                     tfaProviderMode.put(
                        "SUPPORTED_RADIUS_USER_PREFIX_SUFIX_LABEL",
                        new JSONArray(
                           "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]"
                        )
                     );
                     tfaProviderMode.put("SUPPORTED_RADIUS_USER_INFIX", new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]"));
                     tfaProviderMode.put("SUPPORTED_RADIUS_USER_INFIX_LABEL", new JSONArray("[\"\\\\\",\"@\",\"EMPTY\"]"));
                  }

                  tfaProviderMode.put("PARAMS", tfaProviderParams);
                  tfaProviderMode.put("PARAM_NAMES", paramNameArray);
                  tfaProviderModes.put(tfaProviderMode.optString("MODE_NAME", null), tfaProviderMode);
                  modeNames.put(tfaProviderMode.optString("MODE_NAME", null));
               }
            }

            tfaProviderProps.put("ENABLED", isProviderEnabled);
            tfaProviderProps.put("MODES", tfaProviderModes);
            tfaProviderProps.put("MODE_NAMES", modeNames);
            tfaProviders.put(tfaProviderProps.optString("PROVIDER_NAME", null), tfaProviderProps);
            providerNames.put(tfaProviderProps.optString("PROVIDER_NAME", null));
            tfaProps.put("ENABLED", tfaProps.getBoolean("ENABLED") || isProviderEnabled);
         }

         tfaProps.put("PROVIDERS", tfaProviders);
         tfaProps.put("PROVIDER_NAMES", providerNames);
      } catch (Exception var42) {
         var42.printStackTrace();
      }

      return tfaProps;
   }

   public static Boolean saveTFASettings(HttpServletRequest request) {
      Boolean result = false;

      try {
         Long policyId = Long.parseLong(request.getParameter("policyId"));
         List<Long> enabledModes = new ArrayList<>();
         DataObject obj = CommonUtil.getPersistence().get(new ArrayList<>(Arrays.asList("AaaPamModule", "SSPTFAProviderModes")), (Criteria)null);
         Iterator iterator = obj.getRows("SSPTFAProviderModes");
         DataObject modeVsPolObj = CommonUtil.getPersistence().get("SSPTFAModesVsPolicies", (Criteria)null);

         while (iterator.hasNext()) {
            Row r = (Row)iterator.next();
            Long providerId = (Long)r.get("PROVIDER_ID");
            Long modeId = (Long)r.get("MODE_ID");
            String modeName = (String)r.get("MODE_NAME");
            String tempModeName = modeName.equalsIgnoreCase("DUOWEB")
               ? "DuoWebAuthenticator"
               : (modeName.equalsIgnoreCase("RSA") ? "RSAAuthenticator" : (modeName.equalsIgnoreCase("RADIUS") ? "RADIUSAuthenticator" : modeName));
            Boolean modeEnabled = true;
            if (request.getParameter("TFA") == null) {
               modeEnabled = false;
            } else {
               modeEnabled = false;
               if (providerId.toString().equals(request.getParameter("TFA_MODE"))) {
                  Iterator moduleItr = obj.getRows("SSPTFAProviderModes", new Criteria(Column.getColumn("SSPTFAProviderModes", "PROVIDER_ID"), providerId, 0));
                  int noOfModes = 0;

                  while (moduleItr.hasNext()) {
                     noOfModes++;
                     moduleItr.next();
                  }

                  if (noOfModes == 1 || "true".equalsIgnoreCase(request.getParameter(tempModeName.toString()))) {
                     modeEnabled = true;
                  }
               }
            }

            if (modeEnabled) {
               String configStatus = getModeConfigurationStatus((String)r.get("MODE_NAME"));
               if (!"".equals(configStatus)) {
                  request.setAttribute("message", configStatus);
                  return false;
               }

               enabledModes.add(modeId);
               String subject = request.getParameter(modeId + "_SUBJECT") != null ? request.getParameter(modeId + "_SUBJECT") : "";
               String message = request.getParameter(modeId + "_MESSAGE") != null ? request.getParameter(modeId + "_MESSAGE") : "";
               message = StrUtil.htmlUnescape(message);
               subject = StrUtil.htmlUnescape(subject);
               if (modeName.contains("VERIFICATION_CODE")) {
                  String sendVia = "SMS";
                  String notifyType = "TWO_FACTOR_AUTHENTICATION_MOBILE";
                  Long notifyId = 23L;
                  if ("EMAIL_VERIFICATION_CODE".equalsIgnoreCase(modeName)) {
                     sendVia = "MAIL";
                     notifyType = "TWO_FACTOR_AUTHENTICATION_MAIL";
                     notifyId = 22L;
                  }

                  Criteria notifCriteria = new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), notifyId, 0);
                  notifCriteria = notifCriteria.and(new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), policyId, 0));
                  DataObject notifObj = CommonUtil.getPersistence().get("PolicyNotifications", notifCriteria);
                  if (notifObj.isEmpty()) {
                     Row row = new Row("PolicyNotifications");
                     row.set("POLICY_ID", policyId);
                     row.set("NOTIFICATION_ID", notifyId);
                     row.set("NOTIFICATION_TYPE", notifyType);
                     row.set("SUBJECT", subject);
                     row.set("MAIL_CONTENT", message);
                     row.set("SEND_VIA", sendVia);
                     row.set("MAIL_ID", "");
                     row.set("ENABLED", 1L);
                     notifObj.addRow(row);
                  } else {
                     Row row = notifObj.getFirstRow("PolicyNotifications");
                     row.set("SUBJECT", subject);
                     row.set("MAIL_CONTENT", message);
                     notifObj.updateRow(row);
                  }

                  CommonUtil.getPersistence().update(notifObj);
               } else {
                  boolean updateInDB = false;
                  if ("DUOWEB".equals(modeName) && "true".equals(request.getParameter("isDuoConfigEdited"))) {
                     try {
                        updateInDB = true;
                        isValidDuoWebKey(
                           request.getParameter(modeId + "_I_KEY"), request.getParameter(modeId + "_S_KEY"), request.getParameter(modeId + "_API_HOST_NAME")
                        );
                     } catch (Exception var24) {
                        request.setAttribute("message", var24.getMessage());
                        return false;
                     }
                  } else if ("RADIUS".equals(modeName) && "true".equals(request.getParameter("isRadiusConfigEdited"))) {
                     try {
                        updateInDB = true;
                        if (!isValidRadiusServer(
                           request.getParameter(modeId + "_SERVER_NAME"),
                           request.getParameter(modeId + "_SERVER_PORT"),
                           request.getParameter(modeId + "_SERVER_SECRET"),
                           request.getParameter(modeId + "_SERVER_PROTOCOL"),
                           request.getParameter(modeId + "_TIME_OUT")
                        )) {
                           request.setAttribute("message", "adssp.admin.tfa.radius_server_invalid");
                           return false;
                        }
                     } catch (Exception var23) {
                        request.setAttribute("message", var23.getMessage());
                        return false;
                     }
                  }

                  if (!"DUOWEB".equals(modeName) && !"RADIUS".equals(modeName) || updateInDB) {
                     Criteria c = new Criteria(Column.getColumn("SSPTFAModeParams", "MODE_ID"), modeId, 0);
                     DataObject dObj = CommonUtil.getPersistence().get("SSPTFAModeParams", c);
                     if (!dObj.isEmpty()) {
                        Iterator it = dObj.getRows("SSPTFAModeParams", c);

                        while (it.hasNext()) {
                           Row paramRow = (Row)it.next();
                           String paramName = modeId + "_" + paramRow.get("PARAM_NAME");
                           String paramValue = request.getParameter(paramName);
                           if (paramValue != null) {
                              if ("S_KEY".equals(paramRow.get("PARAM_NAME"))) {
                                 paramValue = CryptoUtil.encrypt(paramValue);
                              }

                              paramRow.set("PARAM_VALUE", paramValue);
                              dObj.updateRow(paramRow);
                           }
                        }

                        CommonUtil.getPersistence().update(dObj);
                     }
                  }
               }
            }

            Criteria modeCriteria = new Criteria(Column.getColumn("SSPTFAModesVsPolicies", "MODE_ID"), modeId, 0);
            modeCriteria = modeCriteria.and(new Criteria(Column.getColumn("SSPTFAModesVsPolicies", "POLICY_ID"), policyId, 0));
            Row row = modeVsPolObj.getRow("SSPTFAModesVsPolicies", modeCriteria);
            if (row == null) {
               Row newRow = new Row("SSPTFAModesVsPolicies");
               newRow.set("MODE_ID", modeId);
               newRow.set("POLICY_ID", policyId);
               newRow.set("ENABLED", modeEnabled ? 1L : 0L);
               modeVsPolObj.addRow(newRow);
            } else {
               row.set("ENABLED", modeEnabled ? 1L : 0L);
               modeVsPolObj.updateRow(row);
            }
         }

         CommonUtil.getPersistence().update(modeVsPolObj);
         result = true;
      } catch (Exception var25) {
         var25.printStackTrace();
      }

      return result;
   }

   public static JSONObject getUserTFAProps(String loginName, String domainName, Long policyId) {
      JSONObject userTFAProps = new JSONObject();

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         Boolean isStrictModeDisabled = "true".equalsIgnoreCase(ADSMPersUtil.getSyMParameter("TFA_STRICT_MODE_DISABLED"));
         String tfaTrustFlag = ADSMPersUtil.getSyMParameter("TFA_ENABLE_TRUST_BY_DEFAULT");
         String trustCheckedValue = tfaTrustFlag != null && !"false".equals(tfaTrustFlag) ? "checked" : "";
         userTFAProps.put("ENABLED", false);
         JSONObject tfaProps = getTFAProps(false, policyId);
         JSONObject tfaProviders = tfaProps.getJSONObject("PROVIDERS");
         JSONArray providerNames = tfaProps.getJSONArray("PROVIDER_NAMES");
         JSONObject userTFAProviders = new JSONObject();
         JSONArray userTFAProviderNames = new JSONArray();

         for (int j = 0; j < providerNames.length(); j++) {
            String providerName = providerNames.getString(j);
            if (tfaProviders.getJSONObject(providerName).getBoolean("ENABLED")) {
               Long enSecMailMobile = 0L;
               Row usersPersonalRow = null;
               JSONObject secondaryAttributes = null;
               String showPartially = "0";
               String isDefValEnabled = "0";
               if ("VCAuthenticator".equals(providerName)) {
                  secondaryAttributes = SecondaryAttributesHandler.getAttributeDetails(domainName);
                  showPartially = AdvancedPolicyHandler.getRequiredPCValue(policyId, "SHOW_IDENTITY_PARTIALLY", "SSPSecurity");
                  isDefValEnabled = AdvancedPolicyHandler.getRequiredPCValue(policyId, "SHOW_SELECT_MAIL_MOB", "SSPSecurity");
                  JSONObject jsonObj = APCModuleHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
                  if (jsonObj.has("ENABLE_SEC_MAIL_MOBILE")) {
                     enSecMailMobile = new Long((String)jsonObj.get("ENABLE_SEC_MAIL_MOBILE"));
                  }

                  Criteria c = new Criteria(Column.getColumn("AaaLogin", "NAME"), loginName, 0, false);
                  c = c.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
                  DataObject obj = CommonUtil.getPersistence().get(new ArrayList<>(Arrays.asList("AaaLogin", "ADMPUsersPersonal")), c);
                  if (!obj.isEmpty()) {
                     usersPersonalRow = obj.getRow("ADMPUsersPersonal");
                  }
               }

               tfaProviders.getJSONObject(providerName).put("ENABLED", false);
               JSONObject tfaProviderModes = tfaProviders.getJSONObject(providerName).getJSONObject("MODES");
               JSONArray modeNames = tfaProviders.getJSONObject(providerName).getJSONArray("MODE_NAMES");
               JSONObject userTFAProviderModes = new JSONObject();
               JSONArray userTFAProviderModeNames = new JSONArray();
               Boolean continueCheckingModes = true;

               for (int m = 0; m < modeNames.length() && continueCheckingModes; m++) {
                  String modeName = modeNames.getString(m);
                  if (tfaProviderModes.getJSONObject(modeName).getBoolean("ENABLED")) {
                     JSONObject tfaProviderModeParams = tfaProviderModes.getJSONObject(modeName).getJSONObject("PARAMS");
                     JSONArray tfaProviderModeParamNames = tfaProviderModes.getJSONObject(modeName).getJSONArray("PARAM_NAMES");
                     JSONObject userTFAProviderModeParams = new JSONObject();
                     JSONArray userTFAProviderModeParamNames = new JSONArray();
                     tfaProviderModes.getJSONObject(modeName).put("IS_VERIFY_MODE", false);
                     if (tfaProviderModeParams.length() == 0) {
                        tfaProviderModes.getJSONObject(modeName).put("IS_VERIFY_MODE", true);
                     }

                     Boolean continueCheckingParams = true;

                     for (int p = 0; p < tfaProviderModeParamNames.length() && continueCheckingParams; p++) {
                        String paramName = tfaProviderModeParamNames.getString(p);
                        if ("VCAuthenticator".equals(providerName) && paramName.equals("AD_ATTRIBUTES")) {
                           String paramValue = tfaProviderModeParams.getJSONObject(paramName).optString("PARAM_VALUE", null);
                           ArrayList attrList = new ArrayList();
                           String usersPersonalColName = "EMAIL_ADDRESSES";
                           String keyName = "mail";
                           if ("SMS_VERIFICATION_CODE".equals(modeName)) {
                              usersPersonalColName = "MOBILE_NUMBERS";
                              keyName = "mobile";
                           }

                           if (secondaryAttributes != null && secondaryAttributes.has(keyName)) {
                              JSONArray attrArr = secondaryAttributes.getJSONArray(keyName);

                              for (int i = 0; i < attrArr.length(); i++) {
                                 String isEnabled = attrArr.getJSONObject(i).optString("IS_ENABLED", null);
                                 if ("true".equalsIgnoreCase(isEnabled)) {
                                    String attrName = attrArr.getJSONObject(i).optString("ATTRIBUTE_NAME", null);
                                    if (!attrList.contains(attrName.trim())) {
                                       attrList.add(attrName.trim());
                                    }
                                 }
                              }
                           }

                           Properties attrProps = UserUtil.getObjValList(loginName, DomainHandler.getConfiguredValues(domainName, new Long(1L)), attrList);
                           if (!attrProps.isEmpty() || usersPersonalRow != null && usersPersonalRow.get(usersPersonalColName) != null) {
                              ArrayList valList = new ArrayList();
                              ArrayList tempList = new ArrayList();

                              for (int ix = 0; ix < attrList.size() && !attrProps.isEmpty(); ix++) {
                                 if (attrProps.get(attrList.get(ix)) != null) {
                                    tempList.addAll((ArrayList)attrProps.get(attrList.get(ix)));
                                 }
                              }

                              if ((enSecMailMobile == 1L || tempList.isEmpty())
                                 && usersPersonalRow != null
                                 && usersPersonalRow.get(usersPersonalColName) != null) {
                                 String[] dBValArr = ((String)usersPersonalRow.get(usersPersonalColName)).split(",");

                                 for (int ixx = 0; ixx < dBValArr.length && !"".equals(dBValArr[ixx].trim()); ixx++) {
                                    valList.add(dBValArr[ixx].trim());
                                 }
                              }

                              valList.addAll(tempList);
                              if (valList.size() > 0) {
                                 int mailMobIndex = "1".equals(isDefValEnabled) ? 1 : 0;
                                 String clientKey = "EMAIL_VERIFICATION_CODE".equals(modeName)
                                    ? "adssp.reset_unlock.accounts.ver_code.select_mail"
                                    : "adssp.reset_unlock.accounts.ver_code.select_mob";
                                 JSONObject valJson = new JSONObject();

                                 for (int ixx = 0; ixx < valList.size(); ixx++) {
                                    String val = (String)valList.get(ixx);
                                    JSONObject json = new JSONObject();
                                    if (val != null && !val.equals("") && (!"EMAIL_VERIFICATION_CODE".equals(modeName) || StrUtil.isValidEmailID(val))) {
                                       json.put("SERVER_VALUE", val);
                                       json.put(
                                          "CLIENT_VALUE",
                                          "1".equals(showPartially)
                                             ? ("EMAIL_VERIFICATION_CODE".equals(modeName) ? StrUtil.getPartialMailID(val) : StrUtil.getPartialMobNo(val))
                                             : val
                                       );
                                       valJson.put(Integer.toString(mailMobIndex++), json);
                                    }
                                 }

                                 if (valJson.length() > 0) {
                                    if ("1".equals(isDefValEnabled)) {
                                       JSONObject init = new JSONObject();
                                       init.put("SERVER_VALUE", "-1");
                                       init.put("CLIENT_VALUE", rb.getString(clientKey));
                                       valJson.put(Integer.toString(0), init);
                                    }

                                    tfaProviderModeParams.getJSONObject(paramName).put("PARAM_DISPLAY_VALUE", valJson);
                                 }
                              }
                           }

                           if (!tfaProviderModeParams.getJSONObject(paramName).has("PARAM_DISPLAY_VALUE")) {
                              tfaProviderModes.getJSONObject(modeName).put("ENABLED", false);
                              continue;
                           }
                        }

                        userTFAProviderModeParams.put(paramName, tfaProviderModeParams.getJSONObject(paramName));
                        userTFAProviderModeParamNames.put(paramName);
                     }

                     if ("DuoWebAuthenticator".equals(providerName)) {
                        JSONObject aKeyJSON = new JSONObject();
                        String pName = "A_KEY";
                        aKeyJSON.put("PARAM_NAME", pName);
                        aKeyJSON.put("PARAM_VALUE", StrUtil.generateUniqueCode(40, ResourceBundleMgr.getInstance().getBundle()));
                        userTFAProviderModeParams.put(pName, aKeyJSON);
                        userTFAProviderModeParamNames.put(pName);
                     }

                     tfaProviderModes.getJSONObject(modeName).put("PARAMS", userTFAProviderModeParams);
                     tfaProviderModes.getJSONObject(modeName).put("PARAM_NAMES", userTFAProviderModeParamNames);
                     if (!isStrictModeDisabled || isStrictModeDisabled && tfaProviderModes.getJSONObject(modeName).getBoolean("ENABLED")) {
                        userTFAProviderModes.put(modeName, tfaProviderModes.getJSONObject(modeName));
                        userTFAProviderModeNames.put(modeName);
                        tfaProviders.getJSONObject(providerName)
                           .put(
                              "ENABLED",
                              tfaProviders.getJSONObject(providerName).getBoolean("ENABLED") || tfaProviderModes.getJSONObject(modeName).getBoolean("ENABLED")
                           );
                     }
                  }
               }

               tfaProviders.getJSONObject(providerName).put("MODES", userTFAProviderModes);
               tfaProviders.getJSONObject(providerName).put("MODE_NAMES", userTFAProviderModeNames);
               tfaProviders.getJSONObject(providerName).put("TRUST", trustCheckedValue);
               if (!isStrictModeDisabled
                  || isStrictModeDisabled && tfaProviders.getJSONObject(providerName).getBoolean("ENABLED") && userTFAProviderModes.length() > 0) {
                  userTFAProviders.put(providerName, tfaProviders.getJSONObject(providerName));
                  userTFAProviderNames.put(providerName);
               }
            }
         }

         if (userTFAProviders.length() > 0) {
            userTFAProps.put("PROVIDERS", userTFAProviders);
            userTFAProps.put("PROVIDER_NAMES", userTFAProviderNames);
         }
      } catch (Exception var55) {
         var55.printStackTrace();
      } finally {
         try {
            if (userTFAProps.has("PROVIDERS") && userTFAProps.getJSONObject("PROVIDERS").length() > 0) {
               userTFAProps.put("ENABLED", true);
            }
         } catch (Exception var54) {
            var54.printStackTrace();
         }
      }

      return userTFAProps;
   }

   public static int getTFACookieValidity() {
      int days = 180;

      try {
         String daysString = ADSMPersUtil.getSyMParameter("TFA_COOKIE_VALIDITY");
         days = Integer.parseInt(daysString);
      } catch (NumberFormatException var2) {
         ADSMPersUtil.updateSyMParameter("TFA_COOKIE_VALIDITY", "180");
      }

      return days;
   }

   public static String getModeConfigurationStatus(String modeName) {
      String configStatus = "";

      try {
         if ("RSA".equalsIgnoreCase(modeName)) {
            if (!new File(System.getProperty("server.home") + File.separator + "bin" + File.separator + "sdconf.rec").exists()) {
               configStatus = "adssp_login_tfa_rsa_not_configured_copy_config_file";
            }
         } else if ("EMAIL_VERIFICATION_CODE".equalsIgnoreCase(modeName)) {
            Properties mailProp = ADSMPersUtil.getMailServerSettings();
            String mailServer = (String)mailProp.get("MAIL_SERVER");
            if ("".equals(mailServer)) {
               configStatus = "adssp_login_tfa_alert_confiure_mail_server";
            }
         } else if ("SMS_VERIFICATION_CODE".equalsIgnoreCase(modeName)) {
            JSONObject smsProp = ServerUtil.getSMSSettings();
            String smsProvider = "";
            if (!smsProp.isNull("SELECTED_PROVIDER")) {
               smsProvider = smsProp.optString("SELECTED_PROVIDER", null);
            }

            if ("".equals(smsProvider)) {
               configStatus = "adssp_login_tfa_alert_confiure_sms_server";
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return configStatus;
   }

   public static boolean isValidRadiusServer(String radiusServer, String port, String radiusSecret, String protocal, String timeout) throws Exception {
      boolean result = false;
      int intResult = 0;
      String tempUserName = "tespADSSP";
      String tempPassword = System.currentTimeMillis() + "pass";

      try {
         Properties serverProps = new Properties();
         serverProps.setProperty("SERVERNAME", radiusServer);
         serverProps.setProperty("PORT", port);
         serverProps.setProperty("SERVERSECRET", radiusSecret);
         serverProps.setProperty("RETRIES", "2");
         serverProps.setProperty("PROTOCOL", protocal);
         serverProps.setProperty("TIMEOUT", timeout);
         intResult = RADIUSAuthenticator.radiusAuthenticate(tempUserName, tempPassword, serverProps);
         result = intResult >= 0;
      } catch (Exception var13) {
         result = false;
         var13.printStackTrace();
      } finally {
         if (intResult == -3) {
            throw new Exception("adssp.login.radius.error.unknown_host");
         }
      }

      return result;
   }

   public static boolean isValidDuoWebKey(String ikey, String skey, String apiHostName) throws Exception {
      String akey = StrUtil.generateUniqueCode(40, ResourceBundleMgr.getInstance().getBundle());
      getDuoWebSignedRequest(ikey, skey, akey, "abcd");
      boolean result = false;
      int responseCode = 0;

      try {
         String uri = "/auth/v2/check";
         String url = "https://" + apiHostName + uri;
         URL obj = new URL(url);
         HttpsURLConnection con = (HttpsURLConnection)obj.openConnection();
         con.setRequestMethod("GET");
         con.setRequestProperty("Host", apiHostName);
         SimpleDateFormat RFC_2822_DATE_FORMAT = new SimpleDateFormat("EEE', 'dd' 'MMM' 'yyyy' 'HH:mm:ss' 'Z", Locale.US);
         String date = RFC_2822_DATE_FORMAT.format(new Date());
         con.setRequestProperty("Date", date);
         String canonRequest = date + "\nGET\n" + apiHostName.toLowerCase() + "\n" + uri + "\n";
         String sig = SecurityHandler.getHMACHash(skey, canonRequest, "HmacSHA1");
         if (sig.equals("")) {
            sig = SecurityHandler.getHMACHash(skey, canonRequest, "HMAC-SHA-1");
         }

         String auth = ikey + ":" + sig;
         String header = "Basic " + Base64.encodeBytes(auth.getBytes());
         con.setRequestProperty("Authorization", header);
         con.setRequestProperty("Content-Length", "35");
         con.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
         responseCode = con.getResponseCode();
         if (responseCode == 0) {
            result = true;
         }

         BufferedReader in = new BufferedReader(new InputStreamReader(con.getInputStream()));
         StringBuffer response = new StringBuffer();

         String inputLine;
         while ((inputLine = in.readLine()) != null) {
            response.append(inputLine);
         }

         in.close();
         return result;
      } catch (ConnectException var19) {
         var19.printStackTrace();
         throw new Exception("adssp.login.tfa.duoweb_connection_timed_out");
      } catch (UnknownHostException var20) {
         var20.printStackTrace();
         throw new Exception("adssp.login.tfa.duoweb_unknown_host_exception");
      } catch (Exception var21) {
         var21.printStackTrace();
         if (responseCode == 401) {
            throw new Exception("adssp.login.tfa.duoweb_invalid_key");
         } else {
            throw var21;
         }
      }
   }

   public static String getDuoWebSignedRequest(String ikey, String skey, String akey, String duoUserName) throws Exception {
      String signErr = "";
      String signRequest = DuoWeb.signRequest(ikey, skey, akey, duoUserName);
      if ("ERR|The username passed to sign_request() is invalid.".equals(signRequest)) {
         signErr = "adssp.login.tfa.tfa_not_configured";
      } else if ("ERR|The Duo integration key passed to sign_request() is invalid.".equals(signRequest)) {
         signErr = "adssp.login.tfa.duoweb_ikey_error";
      } else if ("ERR|The Duo secret key passed to sign_request() is invalid.".equals(signRequest)) {
         signErr = "adssp.login.tfa.duoweb_skey_error";
      } else if ("ERR|The application secret key passed to sign_request() must be at least 40 characters.".equals(signRequest)) {
         signErr = "adssp.login.tfa.duoweb_akey_error";
      } else if ("ERR|An unknown error has occurred.".equals(signRequest)) {
         signErr = "adssp.login.tfa.duoweb_unknown_error";
      }

      if (!"".equals(signErr)) {
         throw new Exception(signErr);
      } else {
         return signRequest;
      }
   }

   public static Cookie createADSSPTFACookie(HttpServletRequest request, String loginName, String domainName) {
      try {
         String authRule = request.getParameter("AUTHRULE_NAME");
         JSONObject tfaProviderProps = ((JSONObject)request.getSession().getAttribute("AUTH_STATUS")).getJSONObject(authRule);
         Long modeId = 0L;
         if (tfaProviderProps.has("SELECTED_MODE")) {
            modeId = tfaProviderProps.getLong("SELECTED_MODE");
         } else {
            String modeName = tfaProviderProps.getJSONArray("MODE_NAMES").getString(0);
            modeId = tfaProviderProps.getJSONObject("MODES").getJSONObject(modeName).getLong("MODE_ID");
         }

         String ip = request.getRemoteAddr();
         String userAgent = request.getHeader("user-agent");
         Long time = System.currentTimeMillis();
         Criteria crit = new Criteria(Column.getColumn("SSPTFATrust", "LOGIN_NAME"), loginName, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), domainName, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "IP"), ip, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "USER_AGENT"), userAgent, 0));
         CommonUtil.getPersistence().delete(crit);
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("SSPTFATrust");
         r.set("MODE_ID", modeId);
         r.set("LOGIN_NAME", loginName);
         r.set("DOMAIN_NAME", domainName);
         r.set("IP", ip);
         r.set("USER_AGENT", userAgent);
         r.set("TIME", time);
         obj.addRow(r);
         CommonUtil.getPersistence().update(obj);
         JSONObject cookieParams = new JSONObject();
         cookieParams.put("MODE_ID", modeId);
         cookieParams.put("LOGIN_NAME", loginName);
         cookieParams.put("DOMAIN_NAME", domainName);
         cookieParams.put("IP", ip);
         cookieParams.put("USER_AGENT", userAgent);
         Cookie cookie = new Cookie("ADSSPTFA", AuthUtil.getEncryptedPassword(cookieParams.toString(), String.valueOf(time), "MD5"));
         cookie.setPath("/");
         if (request.isSecure()) {
            cookie.setSecure(true);
         }

         cookie.setMaxAge(86400 * getTFACookieValidity());
         return cookie;
      } catch (Exception var14) {
         var14.printStackTrace();
         return null;
      }
   }

   public static Boolean isValidCookiePresent(HttpServletRequest request, String loginName, String domainName, Long policyId) {
      try {
         String tfaCookie = UserUtil.getCookieValue(request, "ADSSPTFA");
         if (tfaCookie != null && !tfaCookie.equals("")) {
            String ip = request.getRemoteAddr();
            String userAgent = request.getHeader("user-agent");
            Criteria crit = new Criteria(Column.getColumn("SSPTFATrust", "LOGIN_NAME"), loginName, 0);
            crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), domainName, 0));
            crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "IP"), ip, 0));
            crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "USER_AGENT"), userAgent, 0));
            DataObject trustDO = CommonUtil.getPersistence().get("SSPTFATrust", crit);
            if (!trustDO.isEmpty()) {
               Row r = trustDO.getRow("SSPTFATrust");
               String time = String.valueOf(r.get("TIME"));
               Criteria criteria = new Criteria(Column.getColumn("SSPTFAModesVsPolicies", "ENABLED"), true, 0);
               criteria = criteria.and(new Criteria(Column.getColumn("SSPTFAModesVsPolicies", "POLICY_ID"), policyId, 0));
               DataObject providerModesDO = CommonUtil.getPersistence().get("SSPTFAModesVsPolicies", criteria);
               if (!providerModesDO.isEmpty()) {
                  Iterator it = providerModesDO.getRows("SSPTFAModesVsPolicies");

                  while (it.hasNext()) {
                     Row providerModeRow = (Row)it.next();
                     JSONObject cookieParams = new JSONObject();
                     cookieParams.put("MODE_ID", (Long)providerModeRow.get("MODE_ID"));
                     cookieParams.put("LOGIN_NAME", loginName);
                     cookieParams.put("DOMAIN_NAME", domainName);
                     cookieParams.put("IP", ip);
                     cookieParams.put("USER_AGENT", userAgent);
                     if (tfaCookie.equals(AuthUtil.getEncryptedPassword(cookieParams.toString(), time, "MD5"))) {
                        return true;
                     }
                  }
               }
            }
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return false;
   }

   public static JSONObject generateAKEYforDuo() {
      JSONObject aKeyJSON = new JSONObject();

      try {
         String pName = "A_KEY";
         aKeyJSON.put("PARAM_NAME", pName);
         aKeyJSON.put("PARAM_VALUE", StrUtil.generateUniqueCode(40, ResourceBundleMgr.getInstance().getBundle()));
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return aKeyJSON;
   }

   private static String getRadiusUserName(HttpServletRequest request, JSONObject response) {
      try {
         HttpSession session = request.getSession();
         DynaValidatorForm bean = (DynaValidatorForm)session.getAttribute("LoginBean");
         String loginName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         JSONObject tfaProviderProps = response.getJSONObject("MFA_AUTH_STATUS").getJSONObject("RADIUSAuthenticator");
         JSONArray tfaProviderModesNames = tfaProviderProps.getJSONArray("MODE_NAMES");
         String modeName = tfaProviderModesNames.getString(0);
         JSONObject tfaProviderMode = tfaProviderProps.getJSONObject("MODES").getJSONObject(modeName);
         JSONObject tfaProviderModeParams = tfaProviderMode.getJSONObject("PARAMS");
         String radiusUserPattern = tfaProviderModeParams.getJSONObject("RADIUS_USER_NAME").optString("PARAM_VALUE", null);
         String radiusUserName;
         if (radiusUserPattern.toLowerCase().indexOf("domainDNSName%".toLowerCase()) != -1) {
            domainName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DNS_NAME");
            radiusUserName = radiusUserPattern.indexOf("%domainDNSName%") != -1
               ? radiusUserPattern.replace("%domainDNSName%", domainName.toLowerCase())
               : radiusUserPattern.replace("%capsDomainDNSName%", domainName.toUpperCase());
         } else if (radiusUserPattern.toLowerCase().indexOf("domainFlatName%".toLowerCase()) != -1) {
            domainName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_FLAT_NAME");
            radiusUserName = radiusUserPattern.indexOf("%domainFlatName%") != -1
               ? radiusUserPattern.replace("%domainFlatName%", domainName.toLowerCase())
               : radiusUserPattern.replace("%capsDomainFlatName%", domainName.toUpperCase());
         } else {
            radiusUserName = radiusUserPattern;
         }

         if (radiusUserName.toLowerCase().indexOf("userName%".toLowerCase()) != -1) {
            radiusUserName = radiusUserName.replace("%userName%", loginName.toLowerCase());
            radiusUserName = radiusUserName.replace("%capsUserName%", loginName.toUpperCase());
         }

         if (radiusUserName.toLowerCase().contains("userPrincipalName%".toLowerCase())) {
            Properties properties = com.manageengine.adssp.server.domain.DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
            ArrayList<String> attrList = new ArrayList<>();
            attrList.add("userPrincipalName");
            String userPrincipalName = "";
            Properties userDetails = UserUtil.getObjValList(loginName, properties, attrList);
            if (userDetails.get("userPrincipalName") != null) {
               userPrincipalName = (String)((ArrayList)userDetails.get("userPrincipalName")).get(0);
            }

            radiusUserName = radiusUserName.replace("%userPrincipalName%", userPrincipalName);
         }

         radiusUserName = radiusUserName.replace("%\\%", "\\");
         radiusUserName = radiusUserName.replace("%@%", "@");
         radiusUserName = radiusUserName.replace("%%", "");
         if ("".equals(radiusUserName)) {
            radiusUserName = loginName;
         }

         session.setAttribute("radiusUserName", radiusUserName);
         return radiusUserName;
      } catch (Exception var17) {
         var17.printStackTrace();
         return null;
      }
   }

   public static void setPropsinRequest(HttpServletRequest request, Long policyId, String providerName, String modeName, JSONObject response) {
      try {
         setPropsinRequest(request, policyId, providerName, modeName);
         HttpSession session = request.getSession();
         ADSSPResourceBundle rb = com.manageengine.adssp.server.i18n.ResourceBundleMgr.getInstance().getBundle();
         response.put("MFA_AUTH_STATUS", (JSONObject)session.getAttribute("MFA_AUTH_STATUS"));
         if (providerName.equals("RADIUSAuthenticator")) {
            String radiusUserName = getRadiusUserName(request, response);
            response.getJSONObject("MFA_AUTH_STATUS").getJSONObject("RADIUSAuthenticator").put("RADIUS_USER_NAME", radiusUserName);
         }

         if (providerName.equals("DuoWebAuthenticator")) {
            JSONObject duoProps = DUOAuthenticator.getServerProps(policyId);
            String ikey = duoProps.optString("I_KEY", null);
            String skey = duoProps.optString("S_KEY", null);
            String ikeyAuthAPI = duoProps.optString("I_KEY_AUTHAPI", null);
            String skeyAuthAPI = duoProps.optString("S_KEY_AUTHAPI", null);
            String i_key_dmp = duoProps.optString("I_KEY_DMP", null);
            String s_key_dmp = duoProps.optString("S_KEY_DMP", null);
            Integer duoWebSDKVersion = duoProps.optInt("WEB_SDK_VERSION", 2);
            String userName = duoProps.optString("USER_NAME", null);
            String apiHostName = duoProps.optString("API_HOST_NAME", null);
            if (MobileUtil.isNativeApp(request) && !MobileUtil.isDuoV4SupportedForNativeApp(request)) {
               duoWebSDKVersion = 2;
            }

            boolean IS_DUO_DMP_CONFIGURED = false;
            boolean IS_DUO_AUTH_API_CONFIGURED = !StringUtil.isEmpty(ikeyAuthAPI);
            if (response.optBoolean("DUO_ENROLLED", false) && i_key_dmp != null && !StrUtil.isEmpty(i_key_dmp)) {
               ikey = i_key_dmp;
               skey = s_key_dmp;
               IS_DUO_DMP_CONFIGURED = true;
            }

            session.setAttribute("IS_DUO_DMP_CONFIGURED", IS_DUO_DMP_CONFIGURED);
            session.setAttribute("IS_DUO_AUTH_API_CONFIGURED", IS_DUO_AUTH_API_CONFIGURED);
            if (duoWebSDKVersion == 2) {
               isValidDuoWebKey(ikey, skey, apiHostName);
            }

            Long loginId = response.getLong("LOGIN_ID");
            Properties prop = ADAuthHandler.getLoginUserDetails(loginId);
            String loginName = prop.getProperty("LOGIN_NAME");
            String domainName = prop.getProperty("LOGIN_DOMAIN_NAME");
            if (!StringUtil.isEmpty(ikeyAuthAPI) && !StringUtil.isEmpty(skeyAuthAPI) && !StringUtil.isEmpty(apiHostName)) {
               try {
                  DUOAuthenticator.isValidDuoAuthAPIKeys(ikeyAuthAPI, skeyAuthAPI, apiHostName, true);
               } catch (Exception var27) {
                  throw new LoginException(rb.getString(var27.getMessage()));
               }
            }

            if (duoWebSDKVersion == 4) {
               if (!DUOAuthenticator.hasDuoV4Response(session)) {
                  JSONObject result = new JSONObject();
                  result.put("IS_REDIRECT_TO_DMP", IS_DUO_DMP_CONFIGURED);
                  session.setAttribute("IS_NATIVE_APP", MobileUtil.isNativeApp(request));
                  session.setAttribute("REQUEST_URL", com.manageengine.adssp.server.util.CommonUtil.getRequestURL(request));
                  DUOAuthenticator.initDuoV4Session(ikey, skey, apiHostName, userName, domainName, loginName, session, result, "ENROLLMENT");
                  if (!result.optString("eSTATUS").equals("")) {
                     throw new LoginException(result.optString("eSTATUS"));
                  }

                  if (result.has("AUTH_ERROR_MESSAGE")) {
                     throw new LoginException(result.optString("AUTH_ERROR_MESSAGE"));
                  }

                  response.getJSONObject("MFA_AUTH_STATUS")
                     .getJSONObject("DuoWebAuthenticator")
                     .put("DUO_V4_REDIRECT_URI", result.optString("DUO_V4_REDIRECT_URI"));
                  if (MobileUtil.isNativeApp(request)) {
                     response.getJSONObject("MFA_AUTH_STATUS")
                        .getJSONObject("DuoWebAuthenticator")
                        .put("DUO_V4_TRANSACTION_ID", session.getAttribute("DUO_V4_TRANSACTION_ID"));
                     response.getJSONObject("MFA_AUTH_STATUS")
                        .getJSONObject("DuoWebAuthenticator")
                        .put("IS_DUO_AUTH_API_CONFIGURED", IS_DUO_AUTH_API_CONFIGURED);
                     response.getJSONObject("MFA_AUTH_STATUS").getJSONObject("DuoWebAuthenticator").put("IS_DUO_DMP_CONFIGURED", IS_DUO_DMP_CONFIGURED);
                  }

                  if (!StringUtil.isEmpty(response.getJSONObject("MFA_AUTH_STATUS").getJSONObject("DuoWebAuthenticator").optString("SIGN_REQUEST"))) {
                     response.getJSONObject("MFA_AUTH_STATUS").getJSONObject("DuoWebAuthenticator").remove("SIGN_REQUEST");
                  }
               }
            } else {
               String akey = ((JSONObject)session.getAttribute("MFA_AUTH_STATUS"))
                  .getJSONObject("DuoWebAuthenticator")
                  .getJSONObject("MODES")
                  .getJSONObject("DUOWEB")
                  .getJSONObject("PARAMS")
                  .getJSONObject("A_KEY")
                  .optString("PARAM_VALUE", null);
               String signRequest = getDuoWebSignedRequest(ikey, skey, akey, DUOAuthenticator.getUserName(userName, domainName, loginName));
               response.getJSONObject("MFA_AUTH_STATUS").getJSONObject("DuoWebAuthenticator").put("SIGN_REQUEST", signRequest);
               if (!StringUtil.isEmpty(response.getJSONObject("MFA_AUTH_STATUS").getJSONObject("DuoWebAuthenticator").optString("DUO_V4_REDIRECT_URI"))) {
                  response.getJSONObject("MFA_AUTH_STATUS").getJSONObject("DuoWebAuthenticator").remove("DUO_V4_REDIRECT_URI");
               }
            }

            JSONObject mfaAuthStatusJSON = new JSONObject(session.getAttribute("MFA_AUTH_STATUS").toString());
            mfaAuthStatusJSON.getJSONObject("DuoWebAuthenticator")
               .getJSONObject("MODES")
               .getJSONObject("DUOWEB")
               .getJSONObject("PARAMS")
               .getJSONObject("A_KEY")
               .put("PARAM_VALUE", "");
            if (providerName.equals("DuoWebAuthenticator") && MobileUtil.isDuoV4SupportedForNativeApp(request)) {
               for (String param : new JSONObject(session.getAttribute("MFA_AUTH_STATUS").toString())
                  .getJSONObject("DuoWebAuthenticator")
                  .getJSONObject("MODES")
                  .getJSONObject("DUOWEB")
                  .getJSONObject("PARAMS")
                  .keySet()) {
                  if (DUO_SENSITIVE_PARAMS.contains(param) || param.equals("A_KEY")) {
                     mfaAuthStatusJSON.getJSONObject("DuoWebAuthenticator")
                        .getJSONObject("MODES")
                        .getJSONObject("DUOWEB")
                        .getJSONObject("PARAMS")
                        .remove(param);
                  }
               }

               mfaAuthStatusJSON.getJSONObject("DuoWebAuthenticator").getJSONObject("MODES").getJSONObject("DUOWEB").remove("PARAM_NAMES");
            }

            response.put("MFA_AUTH_STATUS", mfaAuthStatusJSON);
         }
      } catch (Exception var28) {
         Exception e = var28;

         try {
            if (providerName.equals("DuoWebAuthenticator")) {
               String signErr = e.getMessage();
               response.getJSONObject("MFA_AUTH_STATUS").getJSONObject("DuoWebAuthenticator").put("SIGN_ERROR", signErr);
            }
         } catch (Exception var26) {
            var26.getMessage();
         }

         var28.printStackTrace();
      }
   }

   public static void setPropsinRequest(HttpServletRequest request, Long policyId, String providerName, String modeName) {
      try {
         HttpSession session = request.getSession();
         JSONObject authStatus = new JSONObject();
         JSONArray authenticators = new JSONArray();
         JSONObject prevAuthStatus = (JSONObject)session.getAttribute("MFA_AUTH_STATUS");
         JSONObject tfaProviderProps = prevAuthStatus != null ? (prevAuthStatus.has(providerName) ? prevAuthStatus.getJSONObject(providerName) : null) : null;
         if (tfaProviderProps == null) {
            JSONObject tFAProps = getTFAProps(false, policyId, providerName);
            JSONObject tfaProviders = tFAProps.getJSONObject("PROVIDERS");
            JSONObject providerProps = tfaProviders.getJSONObject(providerName);
            providerProps.put("AUTH_STATE", 1);
            JSONObject modeProps = providerProps.getJSONObject("MODES").getJSONObject(modeName);
            if ("DuoWebAuthenticator".equals(providerName)) {
               JSONObject aKeyJSON = generateAKEYforDuo();
               modeProps.getJSONObject("PARAMS").put((String)aKeyJSON.get("PARAM_NAME"), aKeyJSON);
               modeProps.getJSONArray("PARAM_NAMES").put((String)aKeyJSON.get("PARAM_NAME"));
            }

            providerProps.getJSONObject("MODES").put(modeName, modeProps);
            authStatus.put(providerName, providerProps);
            authenticators.put(providerName);
            authStatus.put("AUTHENTICATORS", authenticators);
            session.setAttribute("MFA_AUTH_STATUS", authStatus);
         } else {
            session.setAttribute("MFA_AUTH_STATUS", prevAuthStatus);
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }
   }

   public static Boolean isTFAExcludedForSAML(Long policyId) {
      return AdvancedPolicyHandler.getRequiredPCValue(policyId, "EXCLUDE_TFA_FOR_SAML", "SSPSecurity").equals("1") ? true : false;
   }

   public static Boolean isTFAExcludedForOAuth(Long policyId) {
      return AdvancedPolicyHandler.getRequiredPCValue(policyId, "EXCLUDE_TFA_FOR_OAUTH", "SSPSecurity").equals("1") ? true : false;
   }

   public static Boolean isLoginTFAEnabled() {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPTFAModesVsPolicies", "ENABLED"), true, 0);
         int count = 0;
         DataObject dataobject = CommonUtil.getPersistence().get("SSPTFAModesVsPolicies", c);
         count = dataobject.size("SSPTFAModesVsPolicies");
         if (count > 0) {
            return true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public static int isWindowsLogonTFAEnabled() {
      int status = 0;

      try {
         Criteria c = new Criteria(Column.getColumn("SSPASCustomValues", "WINDOWS_LOGON_TFA"), true, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("SSPASCustomValues", c);
         if (!dataobject.isEmpty()) {
            Row row = dataobject.getFirstRow("SSPASCustomValues");
            boolean bypassStatus = (Boolean)row.get("BYPASS_ADSSPSERVER_UNREACH");
            if (bypassStatus) {
               status = 1;
            } else {
               status = 2;
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return status;
   }
}
