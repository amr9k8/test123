package com.adventnet.sym.adsm.common.server.sso;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.NativeError;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.DCConfiguration.DCConfigUtil;
import com.adventnet.sym.adsm.common.server.admin.FilterHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class NTLMHandler {
   private static Logger logger = Logger.getLogger(NTLMHandler.class.getName());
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
         String tableName = "SSPSSOConfig";
         Criteria crit = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainNameList.toArray(new String[domainNameList.size()]), 8, false);
         if (isEnabled != null) {
            crit = crit.and(new Criteria(Column.getColumn(tableName, "IS_ENABLED"), isEnabled, 0, false));
         }

         DataObject dObj = CommonUtil.getPersistence().get(tableName, crit);
         if (!dObj.isEmpty()) {
            for (int i = 0; i < domainNameList.size(); i++) {
               String domainName = (String)domainNameList.get(i);
               Properties props = new Properties();
               Row r = dObj.getRow(tableName, new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0, false));
               if (r != null) {
                  props.setProperty("jespa.service.acctname", (String)r.get("ACCOUNT_NAME"));
                  props.setProperty("jespa.service.password", (String)r.get("PASSWORD"));
                  props.setProperty("is_enabled", String.valueOf(r.get("IS_ENABLED")));
                  String dnsName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DNS_NAME");
                  props.setProperty("jespa.bindstr", dnsName);
                  String dnsServers = (String)r.get("DNS_SERVERS");
                  if (dnsServers != null && !dnsServers.equals("")) {
                     props.setProperty("jespa.dns.servers", dnsServers);
                  }

                  String dnsSite = (String)r.get("DNS_SITE");
                  if (dnsSite != null && !dnsSite.equals("")) {
                     props.setProperty("jespa.dns.site", dnsSite);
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

                        props.setProperty("jespa.bindstr", dcName);
                     }

                     props.setProperty(defaultSSOAttribs[j], value);
                  }
               }

               ssoProps.put(domainName, props);
            }
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return ssoProps;
   }

   public static void setSSOProps(String domainName, Properties ssoProps, boolean createComputerAccount) throws Exception {
      try {
         Credential cred = AuthUtil.getUserCredential();
         Long loginId = cred.getLoginId();
         JSONObject domainJsonObj = DomainHandler.getDomainDetails(domainName);
         String domainDNSName = domainJsonObj.optString("DOMAIN_DNS_NAME", null);
         String defaultNamingContext = domainJsonObj.optString("DEFAULT_NAMING_CONTEXT", null);
         String computerName = ssoProps.getProperty("ACCOUNT_NAME") + "$";
         String password = ssoProps.getProperty("PASSWORD");
         String searchString = "(&(objectClass=computer)(objectCategory=computer)(samAccountName=" + StrUtil.ldapEscape(computerName) + "))";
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
                  ssoProps.getProperty("ACCOUNT_NAME"),
                  computerName,
                  password,
                  new ArrayList(),
                  new ArrayList(),
                  new ArrayList()
               );
               err.checkForException(containerDN);
               err.checkForException(ssoProps.getProperty("ACCOUNT_NAME"));
            }

            String tableName = "SSPSSOConfig";
            Criteria crit = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0, false);
            DataObject dObj = CommonUtil.getPersistence().get(tableName, crit);
            Row r = dObj.getRow(tableName);
            boolean add = false;
            if (r == null) {
               r = new Row(tableName);
               r.set("DOMAIN_NAME", domainName);
               add = true;
            }

            r.set("ACCOUNT_NAME", computerName + "@" + domainDNSName);
            r.set("PASSWORD", password);
            r.set("IS_ENABLED", true);
            if (ssoProps.containsKey("DNS_SERVERS")) {
               r.set("DNS_SERVERS", ssoProps.get("DNS_SERVERS"));
            }

            if (ssoProps.containsKey("DNS_SITE")) {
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
      } catch (NativeException var18) {
         logger.log(Level.INFO, "setSSOProps Exception : " + var18.getExceptionMsg());
         throw new Exception(var18.getExceptionMsg());
      } catch (Exception var19) {
         logger.log(Level.INFO, "setSSOProps Exception : " + var19.getMessage());
         throw new Exception(var19.getMessage());
      }
   }

   public static void setDomainStatus(String domainName, Boolean isEnabled) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSSOConfig", "DOMAIN_NAME"), domainName, 0);
         DataObject dO = CommonUtil.getPersistence().get("SSPSSOConfig", crit);
         if (!dO.isEmpty()) {
            Row row = dO.getRow("SSPSSOConfig");
            row.set("IS_ENABLED", isEnabled);
            dO.updateRow(row);
         }

         CommonUtil.getPersistence().update(dO);
      } catch (Exception var5) {
         logger.log(Level.INFO, "setDomainStatus Exception : " + var5.getMessage());
      }
   }

   public static Boolean isDomainNTLMStatus(String domainName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSSOConfig", "DOMAIN_NAME"), domainName, 0);
         DataObject dO = CommonUtil.getPersistence().get("SSPSSOConfig", crit);
         if (!dO.isEmpty()) {
            Row row = dO.getRow("SSPSSOConfig");
            return (Boolean)row.get("IS_ENABLED");
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "setDomainStatus Exception : " + var4.getMessage());
      }

      return false;
   }
}
