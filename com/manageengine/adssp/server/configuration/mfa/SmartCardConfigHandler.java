package com.manageengine.adssp.server.configuration.mfa;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.authentication.smartcard.SmartCardHandler;
import com.manageengine.ads.fw.security.CipherUtil;
import com.manageengine.ads.fw.ssl.SSLHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.mfa.MFAConstants;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Date;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.naming.ldap.LdapName;
import javax.security.cert.X509Certificate;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class SmartCardConfigHandler {
   static Logger logger = Logger.getLogger(SmartCardConfigHandler.class.getName());
   private static Boolean isRestartRequired = Boolean.FALSE;
   private static String initialClientAuthVal = SSLHandler.getClientAuthValue();
   private static String certificateBackupLocation = CommonUtil.getProductParamValue("SMARTCARD_CERTIFICATE_BACKUP_LOCATION");
   public static final String SMART_CARD_VS_POLICY = "SSPSmartCardVsPolicy";
   public static final String SMART_CARD_DETAILS = "ADSSmartCardDetails";
   public static final String SMARTCARD_ID = "SMARTCARD_ID";
   public static final String CERTIFICATE_NAME = "CERTIFICATE_NAME";
   public static final String CERTIFICATE_FILE_NAME = "CERTIFICATE_FILE_NAME";
   public static final String ALIAS_NAME = "ALIAS_NAME";
   public static final String CA_NAME = "CA_DN";
   public static final String EXPIRES_ON = "EXPIRES_ON";
   public static final String CRETIFICATE_MAPPING_ATTRIBUTE = "CRETIFICATE_MAPPING_ATTRIBUTE";
   public static final String AD_MAPPING_ATTRIBUTE = "AD_MAPPING_ATTRIBUTE";
   public static final String OCSP_SERVER_NAME = "OCSP_SERVER_NAME";
   public static final String OCSP_SERVER_PORT = "OCSP_SERVER_PORT";
   public static final String IS_ENABLED = "IS_ENABLED";
   public static final String EXPIRES_ON_TIME = "EXPIRES_ON_TIME";
   public static final String DEFAULT_MAPPING_ATTIBIUTES_IN_CERTIFICATE = "SAN.OtherName";
   public static final String DEFAULT_MAPPING_ATTIBIUTES_IN_AD = "userPrincipalName";
   public static final String SUCCESS = "success";
   public static final String[] MAPPING_ATTIBIUTES_IN_CERTIFICATE = new String[]{
      "SAN.OtherName", "SAN.RFC822Name", "SAN.DNSName", "SAN.DirName", "SAN.URI", "emailaddress", "DN", "CommonName"
   };
   public static final String[] MAPPING_ATTIBIUTES_IN_AD = new String[]{
      "userPrincipalName",
      "sAMAccountName",
      "distinguishedName",
      "mail",
      "mobile",
      "name",
      "displayName",
      "givenName",
      "objectGUID",
      "objectSid",
      "cn",
      "employeeID",
      "employeeNumber"
   };

   public static Boolean getIsRestartRequired() {
      return isRestartRequired;
   }

   public static void setIsRestartRequired(Boolean restartFlag) {
      isRestartRequired = restartFlag;
   }

   public static JSONObject addNewSmartCard(
      byte[] licenseFileContents, String licenseFileSHA2Sum, String certFileName, JSONObject smartCardConfig, Long policyId, Long authId
   ) throws Exception {
      X509Certificate x509Cert = null;
      JSONObject result = new JSONObject();
      if (!SSLHandler.isSSLEnabled()) {
         result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.alert_enable_ssl_port");
         return result;
      } else {
         InputStream fileContent = new ByteArrayInputStream(licenseFileContents);

         try {
            try {
               x509Cert = X509Certificate.getInstance(licenseFileContents);
            } catch (Exception var17) {
               result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.alert_root_certificate_import_failed");
               throw var17;
            }

            Date expiredOn = x509Cert.getNotAfter();
            Date currentDate = new Date();
            if (currentDate.before(expiredOn)) {
               Long randomAliasName = System.currentTimeMillis();
               String certificateResult = null;
               File existingCertificateFile = SmartCardHandler.getExistingCertificateFile(licenseFileSHA2Sum);
               if (existingCertificateFile == null) {
                  certFileName = SmartCardHandler.getUnqiueSmartCardCerFileName(certFileName);
                  certificateResult = SmartCardHandler.addCertificateToTrustedStore(certFileName, fileContent, randomAliasName);
               }

               if (existingCertificateFile == null && !certificateResult.startsWith("success")) {
                  result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.failed_to_add_smartcard");
                  return result;
               }

               String fileName = existingCertificateFile != null ? existingCertificateFile.getName() : certFileName;
               Long aliasName = SmartCardHandler.getAliasName(fileName);
               aliasName = aliasName != null ? aliasName : randomAliasName;
               boolean returnStatus = isConfigAlreadyPresent(x509Cert, licenseFileSHA2Sum, certFileName, smartCardConfig, policyId);
               if (returnStatus) {
                  result.put("eSTATUS", "adssp.mfa.smartcard_settings.duplicate_entry");
               } else {
                  addSmartCardDetails(x509Cert, smartCardConfig, fileName, aliasName, policyId, authId);
                  result.put("sSTATUS", "ads.admin.logon_settings.smartcard_settings.successfully_added_smartcard");
               }
            } else {
               result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.alert_root_certificate_expired");
            }
         } catch (Exception var18) {
            if (!result.has("eSTATUS")) {
               result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.failed_to_add_smartcard");
            }
         }

         return result;
      }
   }

   public static void addSmartCardDetails(X509Certificate x509Cert, JSONObject jsonObj, String certFileName, Long randomAliasName, Long policyId, Long authId) throws Exception {
      try {
         String caName = x509Cert.getSubjectDN().getName();
         LdapName ldapName = new LdapName(caName);
         String certName = ldapName.getRdn(ldapName.size() - 1).getValue().toString();
         Date expiredOn = x509Cert.getNotAfter();
         jsonObj.put("CA_DN", caName);
         jsonObj.put("CERTIFICATE_NAME", certName);
         jsonObj.put("CERTIFICATE_FILE_NAME", certFileName);
         jsonObj.put("ALIAS_NAME", randomAliasName.toString());
         jsonObj.put("EXPIRES_ON", expiredOn.getTime());
         addSmartCardDetails(policyId, jsonObj);
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception in addSmartCardDetails : " + var10.getMessage());
         throw var10;
      }
   }

   public static void addSmartCardDetails(Long policyId, JSONObject details) {
      try {
         DataObject dataObj = DBUtil.getPersistenceLite().constructDataObject();
         Row row = new Row("ADSSmartCardDetails");
         row.set("CERTIFICATE_NAME", details.get("CERTIFICATE_NAME"));
         row.set("CA_DN", details.get("CA_DN"));
         row.set("CERTIFICATE_FILE_NAME", details.get("CERTIFICATE_FILE_NAME"));
         row.set("ALIAS_NAME", details.get("ALIAS_NAME"));
         row.set("EXPIRES_ON", details.get("EXPIRES_ON"));
         row.set("CRETIFICATE_MAPPING_ATTRIBUTE", "SAN.OtherName");
         row.set("AD_MAPPING_ATTRIBUTE", "userPrincipalName");
         row.set("OCSP_SERVER_NAME", details.opt("OCSP_SERVER_NAME"));
         row.set("OCSP_SERVER_PORT", details.opt("OCSP_SERVER_PORT"));
         if (details.has("IS_ENABLED")) {
            row.set("IS_ENABLED", details.getBoolean("IS_ENABLED"));
         }

         dataObj.addRow(row);
         DBUtil.getPersistenceLite().add(dataObj);
         setAuthConfigVsPolicyMapping(policyId, (Long)row.get("SMARTCARD_ID"));
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static boolean isConfigAlreadyPresent(X509Certificate x509Cert, String licenseFileSHA2Sum, String fileName, JSONObject smartCardConfig, Long policyId) {
      try {
         String caName = x509Cert.getSubjectDN().getName();
         LdapName ldapName = new LdapName(caName);
         String certName = ldapName.getRdn(ldapName.size() - 1).getValue().toString();
         return isConfigAlreadyPresent(certName, caName, licenseFileSHA2Sum, fileName, smartCardConfig, policyId);
      } catch (Exception var8) {
         logger.log(Level.INFO, "Error checkIfDuplicateEntry: " + var8.getMessage());
         return false;
      }
   }

   public static boolean isConfigAlreadyPresent(JSONObject smartCardConfig, Long policyId) throws Exception {
      String certificateDirectory = System.getProperty("server.dir") + File.separator + certificateBackupLocation;
      String fileName = smartCardConfig.optString("CERTIFICATE_FILE_NAME", null);
      File file = FileUtils.getFile(new String[]{certificateDirectory, fileName});
      String fileMD5 = CipherUtil.getSHA2Sum(file);
      String fileSHA2 = CipherUtil.getSHA2Sum(file);
      String certName = smartCardConfig.optString("CERTIFICATE_NAME", null);
      String caName = smartCardConfig.optString("CA_DN", null);
      return isConfigAlreadyPresent(certName, caName, fileSHA2, fileName, smartCardConfig, policyId);
   }

   public static boolean isConfigAlreadyPresent(
      String certName, String caName, String licenseFileSHA2Sum, String fileName, JSONObject smartCardConfig, Long policyId
   ) throws Exception {
      String certificateDirectory = System.getProperty("server.dir") + File.separator + certificateBackupLocation;
      if (new File(certificateDirectory).exists()) {
         Iterator it = FileUtils.iterateFiles(new File(certificateDirectory), null, false);

         while (it.hasNext()) {
            File file = (File)it.next();
            String fileSHA2 = CipherUtil.getSHA2Sum(file);
            if (fileSHA2.equalsIgnoreCase(licenseFileSHA2Sum)) {
               String ocspServerName = smartCardConfig.has("OCSP_SERVER_NAME") ? smartCardConfig.optString("OCSP_SERVER_NAME", null) : null;
               Integer ocspServerPort = smartCardConfig.has("OCSP_SERVER_PORT") ? smartCardConfig.getInt("OCSP_SERVER_PORT") : null;
               Criteria criteria = new Criteria(Column.getColumn("ADSSmartCardDetails", "CERTIFICATE_FILE_NAME"), fileName, 0);
               criteria = criteria.and(new Criteria(Column.getColumn("ADSSmartCardDetails", "CERTIFICATE_NAME"), certName, 0));
               criteria = criteria.and(new Criteria(Column.getColumn("ADSSmartCardDetails", "CA_DN"), caName, 0));
               if (smartCardConfig.has("SMARTCARD_ID")) {
                  criteria = criteria.and(new Criteria(Column.getColumn("ADSSmartCardDetails", "SMARTCARD_ID"), smartCardConfig.optLong("SMARTCARD_ID"), 1));
               }

               if (ocspServerName != null) {
                  criteria = criteria.and(new Criteria(Column.getColumn("ADSSmartCardDetails", "OCSP_SERVER_NAME"), ocspServerName, 0));
               }

               if (ocspServerPort != null) {
                  criteria = criteria.and(new Criteria(Column.getColumn("ADSSmartCardDetails", "OCSP_SERVER_PORT"), ocspServerPort, 0));
               }

               Criteria currentCriteria = criteria.and(new Criteria(Column.getColumn("SSPSmartCardVsPolicy", "POLICY_ID"), policyId, 0));
               ArrayList<String> tableList = new ArrayList<>();
               tableList.add("ADSSmartCardDetails");
               tableList.add("SSPSmartCardVsPolicy");
               DataObject dobj = DBUtil.getPersistenceLite().get(tableList, currentCriteria);
               if (dobj != null && !dobj.isEmpty() && dobj.containsTable("ADSSmartCardDetails") && dobj.containsTable("SSPSmartCardVsPolicy")) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public static boolean updateSmartCardConfig(JSONObject smartCardDetails, Long policyId) throws Exception {
      if (isConfigAlreadyPresent(smartCardDetails, policyId)) {
         throw new Exception("adssp.mfa.smartcard_settings.duplicate_entry");
      } else {
         String smartCardId = smartCardDetails.optString("SMARTCARD_ID", null);
         String ocspServerName = smartCardDetails.has("OCSP_SERVER_NAME") ? smartCardDetails.optString("OCSP_SERVER_NAME", null) : null;
         Integer ocspServerPort = smartCardDetails.has("OCSP_SERVER_PORT") ? smartCardDetails.getInt("OCSP_SERVER_PORT") : null;
         Boolean isEnabled = smartCardDetails.getBoolean("IS_ENABLED");
         DataObject dataObj = null;

         try {
            Criteria crit = new Criteria(Column.getColumn("ADSSmartCardDetails", "SMARTCARD_ID"), smartCardId, 0);
            SelectQuery query = new SelectQueryImpl(Table.getTable("ADSSmartCardDetails"));
            query.addSelectColumn(Column.getColumn(null, "*"));
            query.setCriteria(crit);
            dataObj = DBUtil.getPersistenceLite().get(query);
            Row row = dataObj.getRow("ADSSmartCardDetails", (Criteria)null);
            if (row != null) {
               row.set("OCSP_SERVER_NAME", ocspServerName);
               row.set("OCSP_SERVER_PORT", ocspServerPort);
               if (isEnabled != null) {
                  row.set("IS_ENABLED", isEnabled);
               }

               dataObj.updateRow(row);
            }

            DBUtil.getPersistenceLite().update(dataObj);
            return Boolean.TRUE;
         } catch (Exception var10) {
            logger.log(Level.INFO, "", (Throwable)var10);
            return false;
         }
      }
   }

   public static void setAuthConfigVsPolicyMapping(Long policyId, Long configId) {
      try {
         DataObject dataObject = DBUtil.getPersistenceLite().constructDataObject();
         Row authVsPolicyRow = new Row("SSPSmartCardVsPolicy");
         authVsPolicyRow.set("POLICY_ID", policyId);
         authVsPolicyRow.set("SMARTCARD_ID", configId);
         dataObject.addRow(authVsPolicyRow);
         DBUtil.getPersistenceLite().add(dataObject);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static JSONArray getSmartCardDetails(Long policyId, boolean dateFormatFlag) {
      JSONArray smartCardList = new JSONArray();

      try {
         SelectQuery smartCardQuery = new SelectQueryImpl(Table.getTable("ADSSmartCardDetails"));
         Criteria policyCrit = new Criteria(Column.getColumn("SSPSmartCardVsPolicy", "POLICY_ID"), policyId, 0);
         Join policyMappingRelJoin = new Join("ADSSmartCardDetails", "SSPSmartCardVsPolicy", new String[]{"SMARTCARD_ID"}, new String[]{"SMARTCARD_ID"}, 2);
         smartCardQuery.addJoin(policyMappingRelJoin);
         smartCardQuery.addSelectColumn(Column.getColumn(null, "*"));
         smartCardQuery.setCriteria(policyCrit);
         DataObject smartCardDObj = DBUtil.getPersistenceLite().get(smartCardQuery);
         Iterator iterator = smartCardDObj.getRows("ADSSmartCardDetails");

         while (iterator.hasNext()) {
            Row r = (Row)iterator.next();
            JSONObject smartCardDetails = new JSONObject();
            Long smartCardId = (Long)r.get("SMARTCARD_ID");
            smartCardDetails.put("SMARTCARD_ID", smartCardId);
            smartCardDetails.put("CERTIFICATE_NAME", (String)r.get("CERTIFICATE_NAME"));
            smartCardDetails.put("CERTIFICATE_FILE_NAME", (String)r.get("CERTIFICATE_FILE_NAME"));
            smartCardDetails.put("CA_DN", (String)r.get("CA_DN"));
            smartCardDetails.put("EXPIRES_ON", dateFormatFlag ? new Date((Long)r.get("EXPIRES_ON")) : r.get("EXPIRES_ON"));
            smartCardDetails.put("EXPIRES_ON_TIME", (Long)r.get("EXPIRES_ON"));
            smartCardDetails.put("CRETIFICATE_MAPPING_ATTRIBUTE", (String)r.get("CRETIFICATE_MAPPING_ATTRIBUTE"));
            smartCardDetails.put("AD_MAPPING_ATTRIBUTE", (String)r.get("AD_MAPPING_ATTRIBUTE"));
            smartCardDetails.put("ALIAS_NAME", r.get("ALIAS_NAME"));
            if (r.get("OCSP_SERVER_NAME") != null && r.get("OCSP_SERVER_PORT") != null) {
               smartCardDetails.put("OCSP_SERVER_NAME", (String)r.get("OCSP_SERVER_NAME"));
               smartCardDetails.put("OCSP_SERVER_PORT", (Integer)r.get("OCSP_SERVER_PORT"));
            }

            smartCardDetails.put("IS_ENABLED", (Boolean)r.get("IS_ENABLED"));
            smartCardDetails.put("PRODUCT_NAME", CommonUtil.getProductDisplayName());
            smartCardDetails.put("IS_DISABLED", !SSLHandler.isSSLEnabled());
            smartCardDetails.put("IS_SMARTCARD_ENABLED", SmartCardHandler.isSmartCardEnabled());
            smartCardList.put(smartCardDetails);
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, " ", (Throwable)var11);
      }

      return smartCardList;
   }

   public static ArrayList<Hashtable> getEnabledSmartCardList(Long policyID) {
      ArrayList<Hashtable> smartCardList = new ArrayList<>();

      try {
         SelectQuery smartCardQuery = new SelectQueryImpl(Table.getTable("ADSSmartCardDetails"));
         Join policyMappingRelJoin = new Join("ADSSmartCardDetails", "SSPSmartCardVsPolicy", new String[]{"SMARTCARD_ID"}, new String[]{"SMARTCARD_ID"}, 2);
         smartCardQuery.addSelectColumn(Column.getColumn(null, "*"));
         Criteria enabledCriteria = new Criteria(Column.getColumn("ADSSmartCardDetails", "IS_ENABLED"), Boolean.TRUE, 0);
         Criteria policyCrit = new Criteria(Column.getColumn("SSPSmartCardVsPolicy", "POLICY_ID"), policyID, 0);
         smartCardQuery.setCriteria(enabledCriteria.and(policyCrit));
         smartCardQuery.addJoin(policyMappingRelJoin);
         DataObject dataObj = DBUtil.getPersistenceLite().get(smartCardQuery);
         Iterator iterator = dataObj.getRows("ADSSmartCardDetails");

         while (iterator.hasNext()) {
            Row r = (Row)iterator.next();
            Properties prop = new Properties();
            Long smartCardId = (Long)r.get("SMARTCARD_ID");
            prop.put("SMARTCARD_ID", smartCardId);
            prop.put("CERTIFICATE_NAME", (String)r.get("CERTIFICATE_NAME"));
            prop.put("CA_DN", (String)r.get("CA_DN"));
            prop.put("EXPIRES_ON", new Date((Long)r.get("EXPIRES_ON")));
            prop.put("CRETIFICATE_MAPPING_ATTRIBUTE", (String)r.get("CRETIFICATE_MAPPING_ATTRIBUTE"));
            prop.put("AD_MAPPING_ATTRIBUTE", (String)r.get("AD_MAPPING_ATTRIBUTE"));
            if (r.get("OCSP_SERVER_NAME") != null && r.get("OCSP_SERVER_PORT") != null) {
               prop.put("OCSP_SERVER_NAME", (String)r.get("OCSP_SERVER_NAME"));
               prop.put("OCSP_SERVER_PORT", (Integer)r.get("OCSP_SERVER_PORT"));
            }

            prop.put("IS_ENABLED", (Boolean)r.get("IS_ENABLED"));
            smartCardList.add(prop);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return smartCardList;
   }

   public static void deleteSmartCardDetails(Long smartCardId) {
      SmartCardHandler.deleteSmartCardDetails(smartCardId);
   }

   public static void deleteAllSmartCardForDomain(String domainName) {
      ArrayList policyIds = PolicyHandler.getAllPolicyIdsForDomain(domainName);
      deleteAllSmartCardForPolicy(policyIds);
   }

   public static void deleteAllSmartCardForPolicy(ArrayList policyIds) {
      try {
         List<Long> delteSmartCardIds = new ArrayList<>();
         Criteria configCriteria = new Criteria(Column.getColumn("SSPSmartCardVsPolicy", "POLICY_ID"), policyIds.toArray(), 8);
         DataObject dataObject = DBUtil.getPersistenceLite().get("SSPSmartCardVsPolicy", configCriteria);
         Iterator iterator = dataObject.getRows("SSPSmartCardVsPolicy");

         while (iterator.hasNext()) {
            Row smartCardRow = (Row)iterator.next();
            Long smartCardId = (Long)smartCardRow.get("SMARTCARD_ID");
            delteSmartCardIds.add(smartCardId);
         }

         DBUtil.getPersistenceLite().delete(configCriteria);

         for (int i = 0; i < delteSmartCardIds.size(); i++) {
            deleteSmartCardDetails(delteSmartCardIds.get(i));
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static ArrayList<Hashtable> getEnabledSmartCardList() {
      ArrayList<Hashtable> smartCardList = new ArrayList<>();

      try {
         SelectQuery smartCardQuery = new SelectQueryImpl(Table.getTable("ADSSmartCardDetails"));
         Criteria enabledCriteria = new Criteria(Column.getColumn("ADSSmartCardDetails", "IS_ENABLED"), Boolean.TRUE, 0);
         Join policyMappingRelJoin = new Join("ADSSmartCardDetails", "SSPSmartCardVsPolicy", new String[]{"SMARTCARD_ID"}, new String[]{"SMARTCARD_ID"}, 2);
         smartCardQuery.addJoin(policyMappingRelJoin);
         smartCardQuery.setCriteria(enabledCriteria);
         smartCardQuery.addSelectColumn(Column.getColumn(null, "*"));
         DataObject dataObj = DBUtil.getPersistenceLite().get(smartCardQuery);
         Iterator iterator = dataObj.getRows("ADSSmartCardDetails");

         while (iterator.hasNext()) {
            Row r = (Row)iterator.next();
            Properties prop = new Properties();
            Long smartCardId = (Long)r.get("SMARTCARD_ID");
            prop.put("SMARTCARD_ID", smartCardId);
            prop.put("CERTIFICATE_NAME", (String)r.get("CERTIFICATE_NAME"));
            prop.put("CA_DN", (String)r.get("CA_DN"));
            prop.put("EXPIRES_ON", new Date((Long)r.get("EXPIRES_ON")));
            prop.put("CRETIFICATE_MAPPING_ATTRIBUTE", (String)r.get("CRETIFICATE_MAPPING_ATTRIBUTE"));
            prop.put("AD_MAPPING_ATTRIBUTE", (String)r.get("AD_MAPPING_ATTRIBUTE"));
            if (r.get("OCSP_SERVER_NAME") != null && r.get("OCSP_SERVER_PORT") != null) {
               prop.put("OCSP_SERVER_NAME", (String)r.get("OCSP_SERVER_NAME"));
               prop.put("OCSP_SERVER_PORT", (Integer)r.get("OCSP_SERVER_PORT"));
            }

            prop.put("IS_ENABLED", (Boolean)r.get("IS_ENABLED"));
            smartCardList.add(prop);
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }

      return smartCardList;
   }

   public static boolean isSCAEnabledForPolicy(Long policyID) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPMFASettings", "AUTHENTICATOR_ID"), MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), policyID, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "IS_ENABLED"), Boolean.TRUE, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAConstants.MFAAccessModule.PRODUCT_LOGIN_MODULE_ID, 0));
         DataObject dataObject = DBUtil.getPersistenceLite().get("SSPMFASettings", criteria);
         return !dataObject.isEmpty();
      } catch (Exception var3) {
         var3.printStackTrace();
         return false;
      }
   }

   public static void cloneSmartCardDetails(Long oldPolicyID, Long newPolicyId) {
      JSONArray smartCardDetails = getSmartCardDetails(oldPolicyID, false);

      try {
         for (int i = 0; i < smartCardDetails.length(); i++) {
            addSmartCardDetails(newPolicyId, smartCardDetails.getJSONObject(i));
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static Long getPolicyId(Long smartCardId) {
      try {
         Criteria configCriteria = new Criteria(Column.getColumn("SSPSmartCardVsPolicy", "SMARTCARD_ID"), smartCardId, 0);
         DataObject dataObject = DBUtil.getPersistenceLite().get("SSPSmartCardVsPolicy", configCriteria);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("SSPSmartCardVsPolicy");
            if (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               return (Long)row.get("POLICY_ID");
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return null;
   }

   public static void updateClientAuth(Long policyId, boolean isTfaMapped, String newClientAuth) throws Exception {
      String clientAuthValue = SSLHandler.getClientAuthValue();
      boolean isClientAuthChanged = false;
      if (isTfaMapped && !clientAuthValue.equalsIgnoreCase(newClientAuth)) {
         SSLHandler.setClientAuthValue("want");
         isClientAuthChanged = true;
      } else if (!isTfaMapped && clientAuthValue != null && !clientAuthValue.equalsIgnoreCase(newClientAuth) && !SmartCardHandler.isSmartCardEnabled()) {
         SSLHandler.setClientAuthValue("false");
         isClientAuthChanged = true;
      }

      if (isClientAuthChanged && !newClientAuth.equalsIgnoreCase(initialClientAuthVal) || isTfaMapped && !newClientAuth.equalsIgnoreCase(initialClientAuthVal)) {
         setIsRestartRequired(Boolean.TRUE);
      }

      if (!isTfaMapped && initialClientAuthVal == null || newClientAuth.equalsIgnoreCase(initialClientAuthVal) || !isTfaMapped && !isClientAuthChanged) {
         setIsRestartRequired(Boolean.FALSE);
      }
   }

   public static int getTfaAssociatedScaCount() throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("SSPMFASettings", "AUTHENTICATOR_ID"), MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "IS_ENABLED"), Boolean.TRUE, 0));
      criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAConstants.MFAAccessModule.PRODUCT_LOGIN_MODULE_ID, 0));
      DataObject dataObject = DBUtil.getPersistenceLite().get("SSPMFASettings", criteria);
      int count = 0;
      if (!dataObject.isEmpty()) {
         Iterator it = dataObject.getRows("SSPMFASettings");

         while (it.hasNext()) {
            count++;
            it.next();
         }
      }

      return count;
   }

   public static boolean isSmartCardAssociatedForTFA() throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("SSPMFASettings", "AUTHENTICATOR_ID"), MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "IS_ENABLED"), Boolean.TRUE, 0));
      criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAConstants.MFAAccessModule.PRODUCT_LOGIN_MODULE_ID, 0));
      DataObject dataObject = DBUtil.getPersistenceLite().get("SSPMFASettings", criteria);
      return !dataObject.isEmpty();
   }

   public static boolean isAnySmartCardConfigEnabled() {
      ArrayList<Hashtable> enabledSmartCardList = getEnabledSmartCardList();
      return enabledSmartCardList.size() > 0;
   }

   public static boolean enableDisableSCA(Long policyId, Long configId, Long authId, boolean isEnabled) throws Exception {
      List<Long> assosiatedPolicies = new ArrayList<>();
      assosiatedPolicies.add(policyId);
      ArrayList<Hashtable> enabledSmartCardList = getEnabledSmartCardList(policyId);
      if (!isEnabled && enabledSmartCardList.size() == 1 && MFAConfigurationHandler.isAuthenticatorInUse(assosiatedPolicies, authId)) {
         throw new Exception("adssp.config.selfservice.identity_ver.status.cannot_disable");
      } else if (!SmartCardHandler.enableDisableSmartCardConfig(configId, isEnabled)) {
         throw new Exception("ads.admin.logon_settings.smartcard_settings.enable_disable_failed");
      } else {
         if (!isEnabled && enabledSmartCardList.size() == 1) {
            MFAConfigurationHandler.disableConfiguration(authId, assosiatedPolicies);
         } else if (isEnabled && enabledSmartCardList.size() < 1) {
            MFAConfigurationHandler.updateIdentityDetail(policyId, authId, "SSPEnrollmentSettings", isEnabled);
         }

         return true;
      }
   }

   static {
      certificateBackupLocation = certificateBackupLocation != null ? certificateBackupLocation : "Backup";
   }
}
