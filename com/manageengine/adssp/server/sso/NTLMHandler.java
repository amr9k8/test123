package com.manageengine.adssp.server.sso;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeError;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.admin.FilterHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.dcconfiguration.DCConfigUtil;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class NTLMHandler {
   private static Logger logger = Logger.getLogger(NTLMHandler.class.getName());
   private static final String NTLM_SSO_CONFIG_TABLE = "ADSSSOConfig";
   private static String[] defaultSSOAttribs = new String[]{
      "excludes",
      "jespa.log.path",
      "jespa.log.level",
      "jespa.account.canonicalForm",
      "http.parameter.username.name",
      "http.parameter.password.name",
      "http.parameter.logout.name",
      "authority.dns.names.resolve"
   };
   private static String[] defaultSSOValues = new String[]{
      "*.css, *.js, *.png, *.bmp, *.jpg, *.gif, /accounts/*, /m/*, *showLogin.cc*, *adminLogin.cc*, *.html",
      "../logs/",
      "4",
      "3",
      "j_username",
      "j_password",
      "logout",
      "false"
   };

   public static JSONObject getSSOProps(ArrayList domainNameList) {
      return getSSOProps(domainNameList, null);
   }

   public static JSONObject getSSOProps(ArrayList domainNameList, Boolean isEnabled) {
      JSONObject ssoProps = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSSSOConfig", "DOMAIN_DNS_NAME"), domainNameList.toArray(new String[domainNameList.size()]), 8, false);
         if (isEnabled != null) {
            crit = crit.and(new Criteria(Column.getColumn("ADSSSOConfig", "IS_ENABLED"), isEnabled, 0, false));
         }

         DataObject dObj = CommonUtil.getPersistence().get("ADSSSOConfig", crit);
         if (!dObj.isEmpty()) {
            for (int i = 0; i < domainNameList.size(); i++) {
               String domainName = (String)domainNameList.get(i);
               Properties props = new Properties();
               Row r = dObj.getRow("ADSSSOConfig", new Criteria(Column.getColumn("ADSSSOConfig", "DOMAIN_DNS_NAME"), domainName, 0, false));
               if (r != null) {
                  props.put("jespa.service.acctname", (String)r.get("ACCOUNT_NAME"));
                  props.put("jespa.service.password", (String)r.get("ACCOUNT_PASSWORD"));
                  props.put("is_enabled", String.valueOf(r.get("IS_ENABLED")));
                  String dnsName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DNS_NAME");
                  props.put("jespa.bindstr", dnsName);
                  String dnsServers = (String)r.get("DNS_SERVER");
                  if (dnsServers != null && !dnsServers.equals("")) {
                     props.put("jespa.dns.servers", dnsServers);
                  }

                  String dnsSite = (String)r.get("DNS_SITE");
                  if (dnsSite != null && !dnsSite.equals("")) {
                     props.put("jespa.dns.site", dnsSite);
                  }

                  for (int j = 0; j < defaultSSOAttribs.length; j++) {
                     String value = defaultSSOValues[j];
                     if (defaultSSOAttribs[j].equalsIgnoreCase("jespa.log.path")) {
                        value = value + domainName + "_jespa.log";
                     } else if (defaultSSOAttribs[j].equalsIgnoreCase("authority.dns.names.resolve") && value.equals("false")) {
                        String dcName = DCConfigUtil.getFirstDC(domainName);
                        if (dcName.toLowerCase().indexOf(dnsName.toLowerCase()) == -1) {
                           dcName = dcName + "." + dnsName;
                        }

                        props.put("jespa.bindstr", dcName);
                     }

                     props.put(defaultSSOAttribs[j], value);
                  }
               }

               ssoProps.put(domainName, props);
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return ssoProps;
   }

   public static boolean isJespaJarExist() {
      try {
         Class.forName("jespa.ntlm.NtlmSecurityProvider");
         return true;
      } catch (ClassNotFoundException var1) {
         logger.log(Level.INFO, "JESPA jar not found");
         return false;
      }
   }

   public static void getNTLMSSOSettings(JSONArray domainsList) throws Exception {
      try {
         for (int i = 0; i < domainsList.length(); i++) {
            JSONObject domainDetails = (JSONObject)domainsList.get(i);
            String domainName = domainDetails.optString("DOMAIN_NAME", null);
            String accountName = "-";
            Boolean isConfigured = false;
            Criteria crit = new Criteria(Column.getColumn("ADSSSOConfig", "DOMAIN_DNS_NAME"), domainName, 0, false);
            DataObject dO = CommonUtil.getPersistence().get("ADSSSOConfig", crit);
            if (!dO.isEmpty()) {
               Row row = dO.getFirstRow("ADSSSOConfig");
               isConfigured = true;
               accountName = (String)row.get("ACCOUNT_NAME");
               int index = accountName.indexOf("$");
               if (index != -1) {
                  accountName = accountName.substring(0, index);
               }

               domainDetails.put("IS_ENABLED", row.get("IS_ENABLED"));
               String dnsServers = (String)row.get("DNS_SERVER");
               String dnsSite = (String)row.get("DNS_SITE");
               domainDetails.put("DNS_SERVER", dnsServers != null ? dnsServers : "");
               domainDetails.put("DNS_SITE", dnsSite != null ? dnsSite : "");
            }

            domainDetails.put("IS_CONFIGURED", isConfigured);
            domainDetails.put("ACCOUNT_NAME", accountName);
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static void setSSOProps(JSONObject ssoProps) throws Exception {
      try {
         Credential cred = AuthUtil.getUserCredential();
         Long loginId = cred.getLoginId();
         String domainName = ssoProps.optString("DOMAIN_NAME", null);
         Boolean createComputerAccount = ssoProps.optBoolean("CREATE_COMP_ACCOUNT", false);
         JSONObject domainJsonObj = DomainHandler.getDomainDetails(domainName);
         String domainDNSName = domainJsonObj.optString("DOMAIN_DNS_NAME", null);
         String defaultNamingContext = domainJsonObj.optString("DEFAULT_NAMING_CONTEXT", null);
         String computerName = ssoProps.optString("ACCOUNT_NAME", null) + "$";
         String password = ClientEncryptionHandler.getPlainText(ssoProps.optString("ACCOUNT_PASSWORD", null));
         String searchString = "(&(objectClass=computer)(objectCategory=computer)(samAccountName=" + StringUtil.ldapEscape(computerName) + "))";
         logger.log(Level.INFO, "Checking the existence of computer account with query : " + searchString);
         ArrayList computerPropsList = ADHandler.getComputers(
            domainName, new String[]{"samAccountName", "objectGUID", "objectSid", "distinguishedName"}, searchString, defaultNamingContext
         );
         Boolean isComputerAccExist = computerPropsList != null && computerPropsList.size() > 0;
         if (!isComputerAccExist && !createComputerAccount) {
            throw new Exception("adssp.error.native.nosuch_object_on_the_server");
         } else if (isComputerAccExist && createComputerAccount) {
            throw new Exception("adssp.error.native.obj_already_exists");
         } else {
            if (createComputerAccount) {
               logger.log(Level.INFO, "CreateComputerAccount starts");
               String containerDN = "CN=Computers," + defaultNamingContext;
               NativeError err = ADHandler.addComputer(
                  domainName,
                  loginId,
                  containerDN,
                  ssoProps.optString("ACCOUNT_NAME", null),
                  computerName,
                  password,
                  new ArrayList(),
                  new ArrayList(),
                  new ArrayList()
               );
               err.checkForException(containerDN);
               err.checkForException(ssoProps.optString("ACCOUNT_NAME", null));
            }

            Criteria crit = new Criteria(Column.getColumn("ADSSSOConfig", "DOMAIN_DNS_NAME"), domainName, 0, false);
            DataObject dObj = CommonUtil.getPersistence().get("ADSSSOConfig", crit);
            Row r = dObj.getRow("ADSSSOConfig");
            boolean add = false;
            if (r == null) {
               r = new Row("ADSSSOConfig");
               r.set("DOMAIN_DNS_NAME", domainName);
               add = true;
            }

            r.set("ACCOUNT_NAME", computerName + "@" + domainDNSName);
            r.set("ACCOUNT_PASSWORD", password);
            r.set("IS_ENABLED", true);
            if (ssoProps.has("DNS_SERVER")) {
               r.set("DNS_SERVER", ssoProps.get("DNS_SERVER"));
            }

            if (ssoProps.has("DNS_SITE")) {
               r.set("DNS_SITE", ssoProps.get("DNS_SITE"));
            }

            if (add) {
               dObj.addRow(r);
            } else {
               dObj.updateRow(r);
            }

            CommonUtil.getPersistence().update(dObj);
            FilterHandler.getInstance().setNTLMService(domainJsonObj.optString("DOMAIN_FLAT_NAME", null), null);
         }
      } catch (NativeException var17) {
         logger.log(Level.INFO, "setSSOProps Exception : " + var17.getExceptionMsg());
         throw new Exception(var17.getExceptionMsg());
      } catch (Exception var18) {
         logger.log(Level.INFO, "setSSOProps Exception : " + var18.getMessage());
         throw new Exception(var18.getMessage());
      }
   }

   public static void setDomainStatus(String domainName, Boolean isEnabled) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSSSOConfig", "DOMAIN_DNS_NAME"), domainName, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSSSOConfig", crit);
         if (!dO.isEmpty()) {
            Row row = dO.getRow("ADSSSOConfig");
            row.set("IS_ENABLED", isEnabled);
            dO.updateRow(row);
         }

         CommonUtil.getPersistence().update(dO);
      } catch (Exception var5) {
         logger.log(Level.INFO, "setDomainStatus Exception : " + var5.getMessage());
      }
   }

   public static Boolean isNTLMEnabled(String domainName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSSSOConfig", "DOMAIN_DNS_NAME"), domainName, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSSSOConfig", crit);
         if (!dO.isEmpty()) {
            Row row = dO.getRow("ADSSSOConfig");
            return (Boolean)row.get("IS_ENABLED");
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "isNTLMEnabled Exception : " + var4.getMessage());
      }

      return false;
   }

   public static void deleteDomainNTLMConf(String domainName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSSSOConfig", "DOMAIN_DNS_NAME"), domainName, 0, false);
         CommonUtil.getPersistence().delete(crit);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static void checkAndDisableSSO() {
      try {
         String sso = ADSSPPersUtil.getSyMParameter("SingleSignOn");
         String ssoAuthType = ADSSPPersUtil.getSyMParameter("SSOAuthType");
         if (sso != null && sso.equals("true") && ssoAuthType != null && ssoAuthType.equals("NTLM")) {
            Criteria crit = new Criteria(Column.getColumn("ADSSSOConfig", "IS_ENABLED"), true, 0);
            DataObject dO = CommonUtil.getPersistence().get("ADSSSOConfig", crit);
            if (dO.isEmpty()) {
               ADSSPPersUtil.updateSyMParameter("SingleSignOn", String.valueOf(false));
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }
}
