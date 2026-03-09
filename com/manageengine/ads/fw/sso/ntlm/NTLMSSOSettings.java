package com.manageengine.ads.fw.sso.ntlm;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADErrorHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import jespa.http.HttpSecurityService;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class NTLMSSOSettings {
   private static final char[] ALPHA_LOWER = new char[]{
      'a', 'b', 'c', 'd', 'e', 'f', 'g', 'h', 'i', 'j', 'k', 'l', 'm', 'n', 'o', 'p', 'q', 'r', 's', 't', 'u', 'v', 'w', 'x', 'y', 'z'
   };
   private static final char[] ALPHA_UPPER = new char[]{
      'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I', 'J', 'K', 'L', 'M', 'N', 'O', 'P', 'Q', 'R', 'S', 'T', 'U', 'V', 'W', 'X', 'Y', 'Z'
   };
   private static final char[] NUMERIC = new char[]{'0', '1', '2', '3', '3', '4', '5', '6', '7', '8', '9'};
   private static final char[] SPL_CHARS = new char[]{'!', '@', '#', '$', '-', '+', '(', ')', '_', '[', ']', '|', '/', '&', '%'};
   private static Logger out = Logger.getLogger("ADSLogger");
   private static JSONObject domainVsService = new JSONObject();

   public static HttpSecurityService getNTLMService(String domainDnsName) {
      HttpSecurityService service = null;

      try {
         Hashtable<String, String> hash = getSSOProperties(domainDnsName);
         if (domainVsService.has(domainDnsName) && Boolean.valueOf(hash.get("IS_ENABLED"))) {
            service = (HttpSecurityService)domainVsService.get(domainDnsName);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return service;
   }

   public static void setNTLMService(String domainDnsName, HttpSecurityService service) {
      try {
         destroyNTLMService(domainDnsName);
         if (service != null) {
            domainVsService.put(domainDnsName, service);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static void destroyNTLMService(String domainDnsName) {
      try {
         if (domainVsService.has(domainDnsName)) {
            try {
               ((HttpSecurityService)domainVsService.get(domainDnsName)).destroy();
            } catch (Exception var2) {
               out.log(Level.INFO, "Exception in destroying jespa service : " + var2.getMessage());
            }

            domainVsService.remove(domainDnsName);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static Properties getSSOProperties(JSONArray domainList) {
      Properties ssoProps = new Properties();

      try {
         String tableName = "ADSSSOConfig";
         ArrayList domainDnsNameList = new ArrayList();

         for (int i = 0; i < domainList.length(); i++) {
            JSONObject props = (JSONObject)domainList.get(i);
            domainDnsNameList.add(String.valueOf(props.get("DOMAIN_DNS_NAME")));
         }

         Criteria crit = new Criteria(Column.getColumn(tableName, "DOMAIN_DNS_NAME"), domainDnsNameList.toArray(new String[domainDnsNameList.size()]), 8, false);
         DataObject dObj = CommonUtil.getPersistence().get(tableName, crit);
         if (!dObj.isEmpty()) {
            for (int i = 0; i < domainDnsNameList.size(); i++) {
               String domainDnsName = (String)domainDnsNameList.get(i);
               Properties props = new Properties();
               Row r = dObj.getRow(tableName, new Criteria(Column.getColumn(tableName, "DOMAIN_DNS_NAME"), domainDnsName, 0, false));
               if (r != null) {
                  props.setProperty("jespa.service.acctname", (String)r.get("ACCOUNT_NAME"));
                  props.setProperty("jespa.service.password", "**********");
                  props.setProperty("jespa.bindstr", domainDnsName);
                  String dnsServers = (String)r.get("DNS_SERVER");
                  if (dnsServers != null && !dnsServers.equals("")) {
                     props.setProperty("jespa.dns.servers", dnsServers);
                  }

                  String dnsSite = (String)r.get("DNS_SITE");
                  if (dnsSite != null && !dnsSite.equals("")) {
                     props.setProperty("jespa.dns.site", dnsSite);
                  }

                  Boolean isEnabled = (Boolean)r.get("IS_ENABLED");
                  if (isEnabled != null) {
                     props.setProperty("IS_ENABLED", isEnabled ? "true" : "false");
                  }
               }

               ssoProps.put(domainDnsName, props);
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return ssoProps;
   }

   public static Hashtable<String, String> getSSOProperties(String domain) throws Exception {
      Hashtable<String, String> hash = new Hashtable<>();
      Table table = new Table("ADSSSOConfig");
      SelectQuery sq = new SelectQueryImpl(table);
      Column col = new Column("ADSSSOConfig", "*");
      sq.addSelectColumn(col);
      Criteria c = new Criteria(new Column("ADSSSOConfig", "DOMAIN_DNS_NAME"), ADSDomainHandler.getDomainDetails(domain).get("DOMAIN_DNS_NAME"), 0);
      sq.setCriteria(c);
      Persistence per = (Persistence)BeanUtil.lookup("Persistence");
      DataObject DO = per.get(sq);
      Iterator itr = DO.getRows("ADSSSOConfig");
      new ArrayList();

      while (itr.hasNext()) {
         Row row = (Row)itr.next();
         ArrayList<String> list = (ArrayList)row.getColumns();
         String domainName = "";
         String domainDNSName = "";

         for (int i = 1; i <= list.size(); i++) {
            String value = String.valueOf(row.get(i));
            if (((String)list.get(i - 1)).equalsIgnoreCase("DOMAIN_DNS_NAME")) {
               JSONObject domainDetails = ADSDomainHandler.getDomainDetails((String)row.get(i));
               domainName = domainDetails.optString("DOMAIN_NAME", null);
               domainDNSName = (String)row.get(i);
               hash.put("DOMAIN_DNS_NAME", domainDNSName);
            }

            if (((String)list.get(i - 1)).equalsIgnoreCase("DNS_SERVER") && String.valueOf(row.get(i)).equalsIgnoreCase("")) {
               List<String> domainList = ADSDomainHandler.getDCList(domainName);
               value = domainList.toString().substring(1, domainList.toString().length() - 1);
            }

            if (((String)list.get(i - 1)).equalsIgnoreCase("DNS_SITE") && String.valueOf(row.get(i)).equalsIgnoreCase("")) {
               value = "Default-First-Site-Name";
            }

            hash.put(String.valueOf(list.get(i - 1)), value);
         }
      }

      return hash;
   }

   public static Properties parseRequestObject(HttpServletRequest request) {
      String domainName = request.getParameter("domainName");
      String computerAccount = request.getParameter("computerAccount");
      String password = request.getParameter("password");
      boolean createComputerAccount = request.getParameter("createComputerAccount") != null
         && request.getParameter("createComputerAccount").equalsIgnoreCase("true");
      Properties ssoProps = new Properties();
      ssoProps.setProperty("ACCOUNT_NAME", computerAccount);
      if (password != null) {
         ssoProps.setProperty("PASSWORD", password);
      }

      ssoProps.setProperty("DOMAIN_NAME", domainName);
      ssoProps.setProperty("createComputerAccount", String.valueOf(createComputerAccount));
      String dnsServers = request.getParameter("dnsServers");
      String dnsSite = request.getParameter("dnsSite");
      String isEnabled = request.getParameter("isEnabled");
      if (request.getParameter("dnsServers") != null && !dnsServers.equals("")) {
         ssoProps.setProperty("DNS_SERVERS", request.getParameter("dnsServers"));
      }

      if (request.getParameter("dnsSite") != null && !dnsSite.equals("")) {
         ssoProps.setProperty("DNS_SITE", request.getParameter("dnsSite"));
      } else {
         ssoProps.setProperty("DNS_SITE", "Default-First-Site-Name");
      }

      if (request.getParameter("isEnabled") != null && !isEnabled.equals("")) {
         ssoProps.setProperty("IS_ENABLED", request.getParameter("isEnabled"));
      }

      return ssoProps;
   }

   private static synchronized boolean computerAccountExists(Properties domainDetails, String computerName) throws JSONException, Exception {
      String defaultNamingContext = (String)domainDetails.get("DEFAULT_NAMING_CONTEXT");
      String searchString = "(&(objectClass=computer)(objectCategory=computer)(samAccountName=" + computerName + "))";
      String containerDN = "CN=Computers," + defaultNamingContext;
      ArrayList computerPropsList = ADSNativeHandler.executeADQuery(
         domainDetails, new String[]{"samAccountName", "objectGUID", "objectSid", "distinguishedName"}, searchString, defaultNamingContext
      );
      return computerPropsList != null && computerPropsList.size() > 0;
   }

   private static String generateRandomAccount() throws NoSuchAlgorithmException {
      String computerName = "ADSComputer";
      Random random = null;
      Random var3 = SecureRandom.getInstance("SHA1PRNG");
      StringBuilder account = new StringBuilder(computerName);
      account.append(ALPHA_LOWER[var3.nextInt(ALPHA_LOWER.length)]);
      account.append(ALPHA_LOWER[var3.nextInt(ALPHA_LOWER.length)]);
      account.append(ALPHA_LOWER[var3.nextInt(ALPHA_LOWER.length)]);
      return account.toString();
   }

   private static String generatePassword() throws NoSuchAlgorithmException {
      Random random = null;
      Random var2 = SecureRandom.getInstance("SHA1PRNG");
      StringBuilder password = new StringBuilder();
      password.append(ALPHA_UPPER[var2.nextInt(ALPHA_UPPER.length)]);
      password.append(ALPHA_LOWER[var2.nextInt(ALPHA_LOWER.length)]);
      password.append(ALPHA_LOWER[var2.nextInt(ALPHA_LOWER.length)]);
      password.append(ALPHA_LOWER[var2.nextInt(ALPHA_LOWER.length)]);
      password.append(SPL_CHARS[var2.nextInt(SPL_CHARS.length)]);
      password.append(SPL_CHARS[var2.nextInt(SPL_CHARS.length)]);
      password.append(NUMERIC[var2.nextInt(NUMERIC.length)]);
      password.append(NUMERIC[var2.nextInt(NUMERIC.length)]);
      return password.toString();
   }

   public static String setSSOProperties(HttpServletRequest request, String domainName, boolean isAutoCreate) {
      String result = "success";

      try {
         JSONObject params = JSONUtil.convertRequestToJSON(request);
         Hashtable errors = null;
         Properties ssoProps = new Properties();

         try {
            if (!isAutoCreate) {
               ssoProps = parseRequestObject(request);
            } else {
               ssoProps.setProperty("ACCOUNT_NAME", generateRandomAccount());
               String p = generatePassword();
               ssoProps.setProperty("PASSWORD", p);
               ssoProps.setProperty("DOMAIN_NAME", domainName);
               ssoProps.setProperty("createComputerAccount", "true");
               ssoProps.setProperty("DNS_SITE", "Default-First-Site-Name");
               ssoProps.setProperty("IS_ENABLED", "true");
            }
         } catch (Exception var32) {
            result = "ads.admin.product_settings.general.sso.ntlm_computer_creation_error";
            var32.printStackTrace();
         }

         if (request != null && request.getParameter("DOMAIN_USER_NAME") != null) {
            ssoProps.setProperty("DOMAIN_USER_NAME", request.getParameter("DOMAIN_USER_NAME"));
         }

         if (request != null && request.getParameter("DOMAIN_PASSWORD") != null) {
            ssoProps.setProperty("DOMAIN_PASSWORD", request.getParameter("DOMAIN_PASSWORD"));
         }

         domainName = (String)ssoProps.get("DOMAIN_NAME");
         boolean createComputerAccount = false;
         boolean computerAccountExists = false;
         if (isAutoCreate) {
            createComputerAccount = true;
         } else {
            createComputerAccount = request.getParameter("createComputerAccount") != null
               && request.getParameter("createComputerAccount").equalsIgnoreCase("true");
         }

         JSONObject prop = ADSDomainHandler.getDomainDetails(domainName);
         if (prop.has("DNS_SITE")) {
            ssoProps.setProperty("DNS_SITE", (String)prop.get("DNS_SITE"));
         }

         String domainDNSName = null;

         try {
            domainDNSName = (String)prop.get("DOMAIN_DNS_NAME");
         } catch (Exception var31) {
            return "ads.admin.product_settings.general.sso.domain_not_found";
         }

         String defaultNamingContext = (String)prop.get("DEFAULT_NAMING_CONTEXT");
         String computerName = ssoProps.getProperty("ACCOUNT_NAME") + "$";
         String password = ssoProps.getProperty("PASSWORD");
         String domainUserName = ssoProps.getProperty("DOMAIN_USER_NAME");
         String domainPassword = ssoProps.getProperty("DOMAIN_PASSWORD");
         String domainDistinguishedName = null;
         if (domainUserName != null) {
            domainDistinguishedName = (String)prop.get("DOMAIN_FLAT_NAME") + "\\" + domainUserName;
            if (domainUserName.contains("@") || domainUserName.contains("\\")) {
               domainDistinguishedName = domainUserName;
               int backSlashindex = domainUserName.indexOf("\\");
               int atIndex = domainUserName.indexOf("@");
               if (backSlashindex != -1) {
                  domainUserName = domainUserName.substring(backSlashindex + 1);
               } else if (atIndex != -1) {
                  domainUserName = domainUserName.substring(0, atIndex);
               }
            }
         }

         String computerContainerName = CommonUtil.getProductParamValue("NTLM_AD_COMPUTER_CONTAINER_NAME");
         computerContainerName = computerContainerName != null ? computerContainerName : "Computers";
         String containerDN = "CN=" + computerContainerName + "," + defaultNamingContext;

         try {
            Properties domainDetails = ADSDomainHandler.getDomainCredentialValues(domainName);
            if (ssoProps.containsKey("DOMAIN_USER_NAME")) {
               domainDetails.put("USER_NAME", domainUserName);
               domainDetails.put("USER_DISTINGUISHED_NAME", domainDistinguishedName);
               domainDetails.put("PASSWORD", domainPassword);
               domainDetails.put("IS_AUTHENTICATION_REQUIRED", "true");
            }

            if (computerAccountExists(domainDetails, computerName)) {
               computerAccountExists = true;
               if (ssoProps.containsKey("DOMAIN_USER_NAME") && !createComputerAccount && !isAutoCreate) {
                  updateCredentails(domainName, ssoProps.getProperty("DOMAIN_USER_NAME"), domainPassword);
               }

               if (createComputerAccount && !isAutoCreate) {
                  return "ads.error.native.computer_account_already_exists";
               }

               if (isAutoCreate) {
                  int count = 2;

                  while (count > 0) {
                     String accountName = generateRandomAccount();
                     computerName = accountName + "$";
                     if (!computerAccountExists(domainDetails, computerName)) {
                        ssoProps.setProperty("ACCOUNT_NAME", accountName);
                        computerAccountExists = false;
                        break;
                     }
                  }
               }
            }

            if (!computerAccountExists) {
               if (createComputerAccount) {
                  try {
                     Long loginId = null;
                     if (!isAutoCreate) {
                        Credential cred = AuthUtil.getUserCredential();
                        loginId = cred.getLoginId();
                     }

                     domainDetails = ADSNativeHandler.getDomainDetails(domainName, loginId);
                     if (ssoProps.containsKey("DOMAIN_USER_NAME")) {
                        domainDetails.setProperty("USER_NAME", domainUserName);
                        domainDetails.setProperty("USER_DISTINGUISHED_NAME", domainDistinguishedName);
                        domainDetails.setProperty("PASSWORD", domainPassword);
                        domainDetails.setProperty("IS_AUTHENTICATION_REQUIRED", "true");
                     }

                     ADSADErrorHandler errHdlr = ADSNativeHandler.addComputer(
                        domainDetails,
                        containerDN,
                        ssoProps.getProperty("ACCOUNT_NAME"),
                        computerName,
                        password,
                        new ArrayList(),
                        new ArrayList(),
                        new ArrayList()
                     );
                     errors = errHdlr.getErrors();
                     if (errors == null && domainUserName != null && domainPassword != null) {
                        updateCredentails(domainName, ssoProps.getProperty("DOMAIN_USER_NAME"), domainPassword);
                     } else if (errors != null) {
                        ArrayList errorList = (ArrayList)errors.get(domainName);
                        Hashtable errorHash = (Hashtable)errorList.get(0);
                        String errorMessage = (String)errorHash.get("ERROR_MESSAGE");
                        ADSResourceBundle rb = I18N.getInstance().getBundle(request);
                        result = errorMessage;
                        if (rb.getString(errorMessage) == null) {
                           result = "ads.admin.product_settings.general.sso.ntlm_computer_creation_error";
                        }

                        String errorhash = (String)errorHash.get("ERROR_CODE");
                        out.log(Level.INFO, "Error Code While Creating Computer Account:" + errorhash);
                        if ("8007202f".equalsIgnoreCase(errorhash)
                           || "8007052e".equalsIgnoreCase(errorhash)
                           || "80072020".equalsIgnoreCase(errorhash)
                           || "80070005".equalsIgnoreCase(errorhash)) {
                           result = "updateCredentaials";
                        }
                     }
                  } catch (Exception var33) {
                     result = "ads.admin.product_settings.general.sso.ntlm_computer_creation_error";
                     var33.printStackTrace();
                  }
               } else {
                  result = "ads.error.native.nosuch_computer_object_on_the_server";
               }
            }
         } catch (Exception var34) {
            result = var34.getMessage();
            if (result.equalsIgnoreCase("ads.domain_confg.native.failure.given_servers_not_opertional")) {
               result = "ads.error.native.servers_not_operational";
            }

            Boolean isAuthenticationRequired = false;
            if (!ssoProps.containsKey("DOMAIN_USER_NAME") && !result.equalsIgnoreCase("ads.error.native.servers_not_operational")) {
               isAuthenticationRequired = !ADSDomainHandler.getDomainDetails(domainName).getBoolean("IS_AUTHENTICATION_REQUIRED");
            }

            if (isAuthenticationRequired
               || result.equalsIgnoreCase("ads.error.native.domainutil.invalid_user_pwd")
               || result.equalsIgnoreCase("ads.error.native.object.authentication_problem")) {
               result = "updateCredentaials";
            }

            return result;
         }

         if (!result.equalsIgnoreCase("success")) {
            return result;
         }

         String tableName = "ADSSSOConfig";
         Criteria crit = new Criteria(Column.getColumn(tableName, "DOMAIN_DNS_NAME"), domainDNSName, 0, false);
         DataObject dObj = CommonUtil.getPersistence().get(tableName, crit);
         Row r = dObj.getRow(tableName);
         boolean add = false;
         if (r == null) {
            r = new Row(tableName);
            r.set("DOMAIN_DNS_NAME", domainDNSName);
            add = true;
         } else {
            destroyNTLMService(domainDNSName);
         }

         r.set("ACCOUNT_NAME", computerName + "@" + domainDNSName);
         if (ssoProps.containsKey("PASSWORD")) {
            r.set("ACCOUNT_PASSWORD", password);
         }

         if (ssoProps.containsKey("DNS_SERVERS")) {
            r.set("DNS_SERVER", ssoProps.get("DNS_SERVERS"));
         } else {
            List<String> list = ADSDomainHandler.getDCList(domainName);
            int i = 0;
            String dnsServer = null;

            for (String dns : list) {
               String ipAddress = CommonUtil.getIPAddress(dns);
               dns = ipAddress != "" ? ipAddress : dns;
               if (i == 0) {
                  dnsServer = dns;
               } else {
                  dnsServer = dnsServer + "," + dns;
               }

               i++;
            }

            ssoProps.setProperty("DNS_SERVERS", dnsServer);
            r.set("DNS_SERVER", dnsServer);
         }

         if (ssoProps.containsKey("DNS_SITE")) {
            r.set("DNS_SITE", ssoProps.get("DNS_SITE"));
         }

         if (ssoProps.containsKey("IS_ENABLED")) {
            r.set("IS_ENABLED", ssoProps.getProperty("IS_ENABLED").equalsIgnoreCase("true"));
         }

         if (add) {
            dObj.addRow(r);
         } else {
            dObj.updateRow(r);
         }

         CommonUtil.getPersistence().update(dObj);
      } catch (Exception var35) {
         result = var35.getMessage();
         var35.printStackTrace();
      }

      return result;
   }

   private static void updateCredentails(String domainName, String userName, String password) {
      try {
         String tableName = "ADSCredentials";
         Criteria c = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         DataObject dObj = CommonUtil.getPersistence().get(tableName, c);
         boolean isNew = false;
         Row r;
         if (!dObj.isEmpty()) {
            r = dObj.getFirstRow(tableName);
         } else {
            r = new Row(tableName);
            r.set("DOMAIN_NAME", domainName);
            isNew = true;
         }

         r.set("USER_NAME", userName);
         r.set("PASSWORD", password);
         Object credentailId = r.get("CREDENTIAL_ID");
         if (isNew) {
            dObj.addRow(r);
         } else {
            dObj.updateRow(r);
         }

         CommonUtil.getPersistence().update(dObj);
         tableName = "ADSDomainConfiguration";
         c = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         dObj = CommonUtil.getPersistence().get(tableName, c);
         if (!dObj.isEmpty()) {
            r = dObj.getFirstRow(tableName);
            r.set("CREDENTIAL_ID", credentailId);
            r.set("IS_AUTHENTICATION_REQUIRED", true);
            dObj.updateRow(r);
            CommonUtil.getPersistence().update(dObj);
         }
      } catch (Exception var9) {
         out.log(Level.INFO, "Exception in updateCredentails :" + var9.getMessage());
      }
   }

   public static JSONObject getSSOSettings(JSONArray domainList) {
      JSONObject result = new JSONObject();

      try {
         Properties properties = getSSOProperties(domainList);
         Enumeration e = properties.keys();

         while (e.hasMoreElements()) {
            String key = (String)e.nextElement();
            result.put(key, new JSONObject((Properties)properties.get(key)));
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return result;
   }

   public JSONObject setSSOConfiguration(JSONArray domainConfig) {
      JSONObject result = new JSONObject();

      try {
         JSONObject resultObject = new JSONObject();
         ExecutorService executor = Executors.newCachedThreadPool();

         for (int i = 0; i < domainConfig.length(); i++) {
            JSONObject domain = (JSONObject)domainConfig.get(i);
            String domainName = domain.optString("ID", null);
            boolean isEnabled = domain.getBoolean("IS_ENABLED");
            NTLMSSOSettings.NTLMSSOConfiguration obj = new NTLMSSOSettings.NTLMSSOConfiguration(domainName, isEnabled);
            FutureTask<Object> futObj = new FutureTask<>(obj);
            resultObject.put(domainName, futObj);
            executor.execute(futObj);
         }

         executor.shutdown();

         try {
            int waitTime = 180000;
            executor.awaitTermination(waitTime, TimeUnit.MILLISECONDS);
         } catch (InterruptedException var11) {
            out.log(Level.INFO, "Await Temination task Interrrupted in setSSOConfiguration");
         }

         Iterator it = resultObject.keys();

         while (it.hasNext()) {
            String domainName = (String)it.next();
            FutureTask<Object> obj = (FutureTask<Object>)resultObject.get(domainName);
            JSONObject res = (JSONObject)obj.get();
            if (res.has(domainName)) {
               result.put(domainName, res);
            }
         }
      } catch (Exception var12) {
         out.log(Level.INFO, "Exception in setSSOConfiguration : " + var12.getMessage());
      }

      return result;
   }

   public static JSONObject ntlmEnableDisable(String domainName, boolean isEnabled) throws Exception {
      JSONObject result = new JSONObject();

      try {
         if (isEnabled) {
            result = enableNTLMSSO(domainName);
         } else {
            result = disableNTLMSSO(domainName);
         }
      } catch (Exception var5) {
         String response = var5.getMessage();
         result.put(domainName, response);
         out.log(Level.INFO, "Exception in  ntlmEnableDisable for domainName :" + domainName + " message:", (Throwable)var5);
      }

      return result;
   }

   public static JSONObject enableNTLMSSO(String domainName) throws Exception {
      JSONObject result = new JSONObject();

      try {
         String tableName = "ADSSSOConfig";
         Criteria crit = new Criteria(
            Column.getColumn(tableName, "DOMAIN_DNS_NAME"), ADSDomainHandler.getDomainDetails(domainName).get("DOMAIN_DNS_NAME"), 0, false
         );
         DataObject dObj = CommonUtil.getPersistence().get(tableName, crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getRow(tableName);
            String accountName = r.get("ACCOUNT_NAME").toString();
            int atIndex = accountName.indexOf(64);
            String computerName = accountName.substring(0, atIndex);
            Properties domainDetails = ADSDomainHandler.getDomainCredentialValues(domainName);

            try {
               if (computerAccountExists(domainDetails, computerName)) {
                  r.set("IS_ENABLED", true);
                  dObj.updateRow(r);
                  CommonUtil.getPersistence().update(dObj);
                  result.put(domainName, "success");
               } else {
                  String response = setSSOProperties(null, domainName, true);
                  if (!"success".equalsIgnoreCase(response)) {
                     r.set("IS_ENABLED", false);
                     dObj.updateRow(r);
                     CommonUtil.getPersistence().update(dObj);
                  }

                  result.put(domainName, response);
               }
            } catch (Exception var12) {
               if ((Boolean)r.get("IS_ENABLED")) {
                  r.set("IS_ENABLED", false);
                  dObj.updateRow(r);
                  CommonUtil.getPersistence().update(dObj);
               }

               String res = var12.getMessage();
               if (res.equalsIgnoreCase("ads.error.native.domainutil.invalid_user_pwd")
                  || res.equalsIgnoreCase("ads.error.native.object.authentication_problem")) {
                  res = "updateCredentaials";
               } else if (res.equalsIgnoreCase("ads.domain_confg.native.failure.given_servers_not_opertional")) {
                  res = "ads.error.native.servers_not_operational";
               }

               result.put(domainName, res);
            }
         } else {
            String response = setSSOProperties(null, domainName, true);
            result.put(domainName, response);
         }

         return result;
      } catch (Exception var13) {
         out.log(Level.INFO, "Exception in  enableNTLMSSO for domainName :" + domainName + " message:" + var13.getMessage());
         throw var13;
      }
   }

   public static JSONObject disableNTLMSSO(String domainName) throws Exception {
      JSONObject result = new JSONObject();

      try {
         String tableName = "ADSSSOConfig";
         Criteria crit = new Criteria(
            Column.getColumn(tableName, "DOMAIN_DNS_NAME"), ADSDomainHandler.getDomainDetails(domainName).get("DOMAIN_DNS_NAME"), 0, false
         );
         DataObject dObj = CommonUtil.getPersistence().get(tableName, crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getRow(tableName);
            if ((Boolean)r.get("IS_ENABLED")) {
               r.set("IS_ENABLED", false);
               dObj.updateRow(r);
               CommonUtil.getPersistence().update(dObj);
               result.put(domainName, "success");
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in  disableNTLMSSO for domainName :" + domainName + " message:" + var6.getMessage());
         result.put(domainName, "failed");
      }

      return result;
   }

   public static void deleteSSOConfiguration(String domainDnsName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSSSOConfig", "DOMAIN_DNS_NAME"), domainDnsName, 0, false);
         CommonUtil.getPersistence().delete(crit);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static Properties getSSOProps(String domainDnsName, Hashtable<String, String> pro) {
      Properties ssoProps = new Properties();

      try {
         String tableName = "ADSSSOConfig";
         Criteria crit = new Criteria(Column.getColumn(tableName, "DOMAIN_DNS_NAME"), domainDnsName, 0, false);
         DataObject dObj = CommonUtil.getPersistence().get(tableName, crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow(tableName);
            if (r != null && (Boolean)r.get("IS_ENABLED")) {
               ssoProps.setProperty("jespa.service.acctname", (String)r.get("ACCOUNT_NAME"));
               ssoProps.setProperty("jespa.service.password", (String)r.get("ACCOUNT_PASSWORD"));
               ssoProps.setProperty("jespa.bindstr", domainDnsName);
               String dnsServers = (String)r.get("DNS_SERVER");
               if (!"".equalsIgnoreCase(dnsServers)) {
                  ssoProps.setProperty("jespa.dns.servers", dnsServers);
               }

               String dnsSite = (String)r.get("DNS_SITE");
               if (!"".equalsIgnoreCase(dnsSite)) {
                  ssoProps.setProperty("jespa.dns.site", dnsSite);
               }

               ssoProps.setProperty("http.parameter.username.name", "j_username");
               ssoProps.setProperty("http.parameter.password.name", "j_password");
               ssoProps.setProperty("fallback.location", pro.get("FALL_BACK_LOCATION"));
               ssoProps.setProperty("excludes", pro.get("JESPA_EXCLUDE_URL"));
               ssoProps.setProperty("jespa.log.path", "..//logs//" + domainDnsName + "_jespa.log");
               ssoProps.setProperty("jespa.log.level", "4");
               ssoProps.setProperty("jespa.account.canonicalForm", "3");
               ssoProps.setProperty("http.parameter.logout.name", "logout");
               ssoProps.setProperty("authority.dns.names.resolve", "false");
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return ssoProps;
   }

   public static boolean ntlmComputerStatus(String domainName) {
      try {
         String tableName = "ADSSSOConfig";
         Criteria crit = new Criteria(
            Column.getColumn(tableName, "DOMAIN_DNS_NAME"), ADSDomainHandler.getDomainDetails(domainName).get("DOMAIN_DNS_NAME"), 0, false
         );
         DataObject dObj = CommonUtil.getPersistence().get(tableName, crit);
         Row r = dObj.getRow(tableName);
         if (r != null) {
            String accountName = r.get("ACCOUNT_NAME").toString();
            int atIndex = accountName.indexOf(64);
            String computerName = accountName.substring(0, atIndex);
            Properties domainDetails = ADSDomainHandler.getDomainCredentialValues(domainName);
            return computerAccountExists(domainDetails, computerName);
         } else {
            return false;
         }
      } catch (Exception var9) {
         var9.printStackTrace();
         return false;
      }
   }

   public static JSONObject syncSSOSettings(JSONObject settings) {
      JSONObject result = new JSONObject();

      try {
         String config = CommonUtil.getCentralizedSettings("NTLM_ENABLED_PRODUCTS");
         JSONObject initalConfig = config != null ? new JSONObject(config) : new JSONObject();
         JSONObject currentConfig = new JSONObject();
         JSONArray configuredProducts = new JSONArray();
         Iterator it = settings.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            JSONObject product = (JSONObject)settings.get(key);
            currentConfig.put(product.optString("ID"), product.getBoolean("IS_ENABLED"));
            configuredProducts.put(product);
         }

         if (NTLMSSOUtil.setNTLMConfiguredProducts(configuredProducts)) {
            JSONArray syncFailedProducts = NTLMSSOUtil.failedSyncDetails(configuredProducts);
            if (syncFailedProducts.length() > 0) {
               JSONArray failedSync = new JSONArray();

               for (int i = 0; i < syncFailedProducts.length(); i++) {
                  JSONObject syncstatus = syncFailedProducts.getJSONObject(i);
                  String displayName = syncstatus.optString("PRODUCT_NAME", null);
                  String tagName = CommonUtil.getADSProductDetails("DISPLAY_NAME", displayName).optString("TAG_NAME", null);
                  if (currentConfig.getBoolean(tagName) || currentConfig.getBoolean(tagName) != initalConfig.optBoolean(tagName)) {
                     failedSync.put(syncstatus);
                  }
               }

               if (failedSync.length() > 0) {
                  result.put("SYNC_STATUS", failedSync);
               }
            }
         } else {
            result.put("SAVE_SETTINGS_FAILED", false);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return result;
   }

   public static JSONArray getDomainList(Long loginId) {
      JSONArray domainList = new JSONArray();

      try {
         JSONArray domainDetails = ADSDomainHandler.getAllDomainDetails(loginId);

         for (int i = 0; i < domainDetails.length(); i++) {
            JSONObject fullDetails = domainDetails.getJSONObject(i);
            JSONObject requiredDetails = new JSONObject();
            requiredDetails.put("DOMAIN_DNS_NAME", fullDetails.optString("DOMAIN_DNS_NAME"));
            requiredDetails.put("DOMAIN_NAME", fullDetails.optString("DOMAIN_NAME"));
            requiredDetails.put("USER_NAME", fullDetails.optString("USER_NAME"));
            requiredDetails.put("DOMAIN_FLAT_NAME", fullDetails.optString("DOMAIN_FLAT_NAME"));
            domainList.put(requiredDetails);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return domainList;
   }

   public class NTLMSSOConfiguration implements Callable<Object> {
      private String domainName;
      private boolean isEnabled;

      public NTLMSSOConfiguration(String domainName, boolean isEnabled) {
         this.domainName = domainName;
         this.isEnabled = isEnabled;
      }

      @Override
      public Object call() throws Exception {
         return NTLMSSOSettings.ntlmEnableDisable(this.domainName, this.isEnabled);
      }
   }
}
