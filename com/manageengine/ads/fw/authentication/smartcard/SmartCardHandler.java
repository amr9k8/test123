package com.manageengine.ads.fw.authentication.smartcard;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIErrorHandlerImpl;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.security.CipherUtil;
import com.manageengine.ads.fw.ssl.SSLHandler;
import com.manageengine.ads.fw.ssl.TrustStoreUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.KeyStore;
import java.security.Security;
import java.security.cert.CertPath;
import java.security.cert.CertPathValidator;
import java.security.cert.CertPathValidatorException;
import java.security.cert.CertificateFactory;
import java.security.cert.PKIXCertPathValidatorResult;
import java.security.cert.PKIXParameters;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.TimeZone;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.naming.ldap.LdapName;
import javax.security.auth.x500.X500Principal;
import javax.security.cert.X509Certificate;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.struts.upload.FormFile;
import org.bouncycastle.asn1.ASN1Encodable;
import org.bouncycastle.asn1.ASN1InputStream;
import org.bouncycastle.asn1.ASN1Primitive;
import org.bouncycastle.asn1.ASN1String;
import org.bouncycastle.asn1.DLSequence;
import org.bouncycastle.asn1.DLTaggedObject;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x500.style.BCStyle;
import org.bouncycastle.asn1.x500.style.IETFUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class SmartCardHandler implements SmartCardConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static Boolean isRestartRequired = Boolean.FALSE;
   private static String initialClientAuthVal = SSLHandler.getClientAuthValue();
   private static String certificateBackupLocation = CommonUtil.getProductParamValue("SMARTCARD_CERTIFICATE_BACKUP_LOCATION");

   public static Boolean getIsRestartRequired() {
      return isRestartRequired;
   }

   public static void setIsRestartRequired(Boolean restartFlag) {
      isRestartRequired = restartFlag;
   }

   public static boolean isSmartCardEnabled() {
      boolean result = Boolean.FALSE;

      try {
         result = FeatureUtil.getProductFeatureStatus("SMARTCARD_AUTHENTICATION");
         if (result) {
            result = isAnySmartCardConfigEnabled();
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "", (Throwable)var2);
      }

      return result;
   }

   public static boolean isAnySmartCardConfigEnabled() {
      boolean result = Boolean.FALSE;

      try {
         ArrayList<Hashtable> enabledSmartCardList = getEnabledSmartCardList();
         if (enabledSmartCardList.size() > 0) {
            result = Boolean.TRUE;
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "", (Throwable)var2);
      }

      return result;
   }

   public static boolean enableDisableSmarCard(Boolean isEnabled) {
      boolean result = Boolean.TRUE;

      try {
         FeatureUtil.setProductFeatureStatus("SMARTCARD_AUTHENTICATION", isEnabled);
         if (isEnabled) {
            updateClientAuth("want");
         } else {
            updateClientAuth("false");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "", (Throwable)var3);
         result = Boolean.FALSE;
      }

      return result;
   }

   public static boolean enableDisableSmartCardConfig(Long smartCardId, Boolean isEnabled) {
      boolean result = Boolean.TRUE;

      try {
         Criteria configCri = new Criteria(Column.getColumn("ADSSmartCardDetails", "SMARTCARD_ID"), smartCardId, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("ADSSmartCardDetails", configCri);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getRow("ADSSmartCardDetails");
            row.set("IS_ENABLED", isEnabled);
            dataObj.updateRow(row);
            CommonUtil.getPersistence().update(dataObj);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "", (Throwable)var6);
         result = Boolean.FALSE;
      }

      return result;
   }

   public static boolean enableDisableSmartCardConfig(Boolean isEnabled) {
      boolean result = Boolean.TRUE;

      try {
         DataObject dataObject = CommonUtil.getPersistence().get("ADSSmartCardDetails", (Criteria)null);
         dataObject.set("ADSSmartCardDetails", "IS_ENABLED", isEnabled);
         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Error in disableAll SmartCard", (Throwable)var3);
         result = Boolean.FALSE;
      }

      return result;
   }

   public static void updateClientAuth(String newClientAuthVal) {
      try {
         String clientAuthValue = SSLHandler.getClientAuthValue();
         if (!clientAuthValue.equalsIgnoreCase(newClientAuthVal)) {
            SSLHandler.setClientAuthValue(newClientAuthVal);
            setIsRestartRequired(Boolean.TRUE);
         }

         if (newClientAuthVal.equalsIgnoreCase(initialClientAuthVal)) {
            setIsRestartRequired(Boolean.FALSE);
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, " ", (Throwable)var2);
      }
   }

   public static Long getTotalSmartCardCount() {
      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSSmartCardVsDomain"));
         query.addSelectColumn(Column.getColumn("ADSSmartCardVsDomain", "SMARTCARD_ID"));
         query.setDistinct(true);
         return DBUtil.getCount(query);
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception occurred in getTotalSmartCardCount", (Throwable)var1);
         return 0L;
      }
   }

   public static ArrayList<Hashtable> getSmartCardList() {
      ArrayList<Hashtable> smartCardList = new ArrayList<>();

      try {
         ArrayList<String> tableList = new ArrayList<>();
         tableList.add("ADSSmartCardDetails");
         tableList.add("ADSSmartCardVsDomain");
         DataObject dataObj = CommonUtil.getPersistence().get(tableList, (Criteria)null);
         Iterator iterator = dataObj.getRows("ADSSmartCardDetails");

         while (iterator.hasNext()) {
            Row r = (Row)iterator.next();
            Properties prop = new Properties();
            Long smartCardId = (Long)r.get("SMARTCARD_ID");
            JSONArray linkedDomains = getLinkedDomain(smartCardId, dataObj);
            if (linkedDomains.length() != 0) {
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
               prop.put("LINKED_DOMAINS", linkedDomains);
               smartCardList.add(prop);
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, " ", (Throwable)var8);
      }

      return smartCardList;
   }

   public static ArrayList<Hashtable> getEnabledSmartCardList() {
      ArrayList<Hashtable> smartCardList = new ArrayList<>();

      try {
         ArrayList<String> tableList = new ArrayList<>();
         tableList.add("ADSSmartCardDetails");
         tableList.add("ADSSmartCardVsDomain");
         Criteria enabledCriteria = new Criteria(Column.getColumn("ADSSmartCardDetails", "IS_ENABLED"), Boolean.TRUE, 0);
         DataObject dataObj = CommonUtil.getPersistence().get(tableList, enabledCriteria);
         Iterator iterator = dataObj.getRows("ADSSmartCardDetails");

         while (iterator.hasNext()) {
            Row r = (Row)iterator.next();
            Properties prop = new Properties();
            Long smartCardId = (Long)r.get("SMARTCARD_ID");
            JSONArray linkedDomains = getLinkedDomain(smartCardId, dataObj, false);
            if (linkedDomains.length() != 0) {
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
               prop.put("LINKED_DOMAINS", linkedDomains);
               smartCardList.add(prop);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, " ", (Throwable)var9);
      }

      return smartCardList;
   }

   public static JSONArray getSmartCardDetails(JSONObject queryParams) {
      JSONArray smartCardList = new JSONArray();
      Criteria certNameCriteria = null;

      try {
         SelectQuery smartCardQuery = new SelectQueryImpl(Table.getTable("ADSSmartCardDetails"));
         smartCardQuery.addSelectColumn(Column.getColumn("ADSSmartCardDetails", "*"));
         smartCardQuery.addSortColumn(new SortColumn(Column.getColumn("ADSSmartCardDetails", "SMARTCARD_ID"), true));
         if (queryParams.has("SEARCH_CERTIFICATE") && !queryParams.optString("SEARCH_CERTIFICATE").isEmpty()) {
            certNameCriteria = new Criteria(
               Column.getColumn("ADSSmartCardDetails", "CERTIFICATE_NAME"), queryParams.optString("SEARCH_CERTIFICATE", null), 12, false
            );
         }

         ArrayList<String> allowedDomainList = ADSDomainHandler.getAllowedDomainList(UserHandler.getLoginId());
         Criteria linkedDomainCriteria = new Criteria(Column.getColumn("ADSSmartCardVsDomain", "DOMAIN_DNS_NAME"), allowedDomainList.toArray(), 8);
         if (queryParams.has("SEARCH_LINKED_DOMAINS") && !queryParams.optString("SEARCH_LINKED_DOMAINS").isEmpty()) {
            linkedDomainCriteria = linkedDomainCriteria.and(
               new Criteria(Column.getColumn("ADSSmartCardVsDomain", "DOMAIN_DNS_NAME"), queryParams.optString("SEARCH_LINKED_DOMAINS", null), 12, false)
            );
         }

         if (certNameCriteria != null) {
            smartCardQuery.setCriteria(certNameCriteria);
         }

         DataObject smartCardDObj = CommonUtil.getPersistence().get(smartCardQuery);
         SelectQuery domainLinkQuery = new SelectQueryImpl(Table.getTable("ADSSmartCardVsDomain"));
         domainLinkQuery.addSelectColumn(Column.getColumn("ADSSmartCardVsDomain", "*"));
         if (linkedDomainCriteria != null) {
            domainLinkQuery.setCriteria(linkedDomainCriteria);
         }

         DataObject domainLinkDObj = CommonUtil.getPersistence().get(domainLinkQuery);
         Iterator iterator = smartCardDObj.getRows("ADSSmartCardDetails");

         while (iterator.hasNext()) {
            Row r = (Row)iterator.next();
            JSONObject smartCardDetails = new JSONObject();
            Long smartCardId = (Long)r.get("SMARTCARD_ID");
            JSONArray linkedDomains = getLinkedDomain(smartCardId, domainLinkDObj);
            if (linkedDomains.length() != 0) {
               smartCardDetails.put("SMARTCARD_ID", smartCardId);
               smartCardDetails.put("CERTIFICATE_NAME", (String)r.get("CERTIFICATE_NAME"));
               smartCardDetails.put("CERTIFICATE_FILE_NAME", (String)r.get("CERTIFICATE_FILE_NAME"));
               smartCardDetails.put("CA_DN", (String)r.get("CA_DN"));
               smartCardDetails.put("EXPIRES_ON", new Date((Long)r.get("EXPIRES_ON")));
               smartCardDetails.put("EXPIRES_ON_TIME", (Long)r.get("EXPIRES_ON"));
               smartCardDetails.put("CRETIFICATE_MAPPING_ATTRIBUTE", (String)r.get("CRETIFICATE_MAPPING_ATTRIBUTE"));
               smartCardDetails.put("AD_MAPPING_ATTRIBUTE", (String)r.get("AD_MAPPING_ATTRIBUTE"));
               if (r.get("OCSP_SERVER_NAME") != null && r.get("OCSP_SERVER_PORT") != null) {
                  smartCardDetails.put("OCSP_SERVER_NAME", (String)r.get("OCSP_SERVER_NAME"));
                  smartCardDetails.put("OCSP_SERVER_PORT", (Integer)r.get("OCSP_SERVER_PORT"));
               }

               smartCardDetails.put("IS_ENABLED", (Boolean)r.get("IS_ENABLED"));
               smartCardDetails.put("LINKED_DOMAINS", linkedDomains);
               smartCardDetails.put("PRODUCT_NAME", CommonUtil.getProductDisplayName());
               smartCardDetails.put("IS_DISABLED", !SSLHandler.isSSLEnabled());
               smartCardDetails.put("IS_SMARTCARD_ENABLED", isSmartCardEnabled());
               smartCardList.put(smartCardDetails);
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, " ", (Throwable)var14);
      }

      return smartCardList;
   }

   public static JSONObject getSmartCardDetails(Long smartCardId) {
      JSONObject smartCardDetails = new JSONObject();

      try {
         ArrayList<String> tableList = new ArrayList<>();
         tableList.add("ADSSmartCardDetails");
         tableList.add("ADSSmartCardVsDomain");
         Criteria smartCardCri = new Criteria(Column.getColumn("ADSSmartCardDetails", "SMARTCARD_ID"), smartCardId, 0);
         DataObject dataObj = CommonUtil.getPersistence().get(tableList, smartCardCri);
         Iterator iterator = dataObj.getRows("ADSSmartCardDetails");

         while (iterator.hasNext()) {
            Row r = (Row)iterator.next();
            Long scId = (Long)r.get("SMARTCARD_ID");
            JSONArray linkedDomains = getLinkedDomain(scId, dataObj);
            if (linkedDomains.length() != 0) {
               smartCardDetails.put("SMARTCARD_ID", scId);
               smartCardDetails.put("CERTIFICATE_NAME", (String)r.get("CERTIFICATE_NAME"));
               smartCardDetails.put("EXPIRES_ON", new Date((Long)r.get("EXPIRES_ON")));
               smartCardDetails.put("CRETIFICATE_MAPPING_ATTRIBUTE", (String)r.get("CRETIFICATE_MAPPING_ATTRIBUTE"));
               smartCardDetails.put("AD_MAPPING_ATTRIBUTE", (String)r.get("AD_MAPPING_ATTRIBUTE"));
               if (r.get("OCSP_SERVER_NAME") != null && r.get("OCSP_SERVER_PORT") != null) {
                  smartCardDetails.put("OCSP_SERVER_NAME", (String)r.get("OCSP_SERVER_NAME"));
                  smartCardDetails.put("OCSP_SERVER_PORT", (Integer)r.get("OCSP_SERVER_PORT"));
               }

               smartCardDetails.put("IS_ENABLED", (Boolean)r.get("IS_ENABLED"));
               smartCardDetails.put("LINKED_DOMAINS", linkedDomains);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, " ", (Throwable)var9);
      }

      return smartCardDetails;
   }

   private static JSONArray getLinkedDomain(Long smartCardId, DataObject dataObj) {
      return getLinkedDomain(smartCardId, dataObj, true);
   }

   private static JSONArray getLinkedDomain(Long smartCardId, DataObject dataObj, boolean isAllowedOnlyDomains) {
      JSONArray domainsList = new JSONArray();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSSmartCardVsDomain", "SMARTCARD_ID"), smartCardId, 0);
         if (isAllowedOnlyDomains) {
            ArrayList<String> allowedDomainList = ADSDomainHandler.getAllowedDomainList(UserHandler.getLoginId());
            crit = crit.and(new Criteria(Column.getColumn("ADSSmartCardVsDomain", "DOMAIN_DNS_NAME"), allowedDomainList.toArray(), 8));
         }

         Iterator iterator = dataObj.getRows("ADSSmartCardVsDomain", crit);

         while (iterator.hasNext()) {
            Row r = (Row)iterator.next();
            String domainName = (String)r.get("DOMAIN_DNS_NAME");
            domainsList.put(domainName);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getLinkedDomain : " + var8.getMessage());
      }

      return domainsList;
   }

   public static ArrayList<String> getAllLinkedDomains(Long smartCardId) {
      ArrayList<String> domainsList = new ArrayList<>();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSSmartCardVsDomain", "SMARTCARD_ID"), smartCardId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSSmartCardVsDomain", crit);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("ADSSmartCardVsDomain");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               String domainName = (String)r.get("DOMAIN_DNS_NAME");
               domainsList.add(domainName);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception occurred in getLinkedAllDomains : " + var7.getMessage());
      }

      return domainsList;
   }

   public static boolean isSmartCardDetailsEmpty() {
      boolean isEmpty = Boolean.FALSE;

      try {
         DataObject dataObj = CommonUtil.getPersistence().get("ADSSmartCardDetails", (Criteria)null);
         if (dataObj.isEmpty()) {
            isEmpty = Boolean.TRUE;
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in isSmartCardDetailsEmpty : " + var2.getMessage());
      }

      return isEmpty;
   }

   public static void deleteSmartCardDetails(Long smartCardId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSSmartCardDetails", "SMARTCARD_ID"), smartCardId, 0);
         DataObject dObj = CommonUtil.getPersistence().get("ADSSmartCardDetails", criteria);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow("ADSSmartCardDetails");
            String aliasName = (String)row.get("ALIAS_NAME");
            String certFileName = (String)row.get("CERTIFICATE_FILE_NAME");
            Criteria aliasCri = new Criteria(Column.getColumn("ADSSmartCardDetails", "ALIAS_NAME"), aliasName, 0);
            Long noOfSameAlias = DBUtil.getCount("ADSSmartCardDetails", aliasCri);
            if (noOfSameAlias == 1L) {
               TrustStoreUtil.removeCertificateFromTrustedStore(aliasName);
               String destFileLocation = System.getProperty("server.dir") + File.separator + certificateBackupLocation + File.separator;
               File certificateFile = SecurityFileUtil.getFile(destFileLocation + certFileName, destFileLocation);
               if (certificateFile.exists()) {
                  try {
                     FileUtils.forceDelete(certificateFile);
                  } catch (Exception var11) {
                     logger.log(Level.SEVERE, "Unable to delete smartcard file : " + var11.getMessage());
                  }
               }
            }
         }

         CommonUtil.getPersistence().delete(criteria);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in deleteSmartCardDetails : " + var12.getMessage());
      }
   }

   public static void addSmartCardDetails(X509Certificate x509Cert, JSONObject jsonObj, String certFileName, Long randomAliasName) throws Exception {
      try {
         String caName = x509Cert.getSubjectDN().getName();
         LdapName ldapName = new LdapName(caName);
         String cretName = ldapName.getRdn(ldapName.size() - 1).getValue().toString();
         Date expiredOn = x509Cert.getNotAfter();
         String cretMappingAttr = jsonObj.optString("CRETIFICATE_MAPPING_ATTRIBUTE", null);
         String adMappingAttr = jsonObj.optString("AD_MAPPING_ATTRIBUTE", null);
         String ocspServerName = jsonObj.optString("OCSP_SERVER_NAME", null);
         Integer ocspServerPort = jsonObj.has("OCSP_SERVER_PORT") ? jsonObj.getInt("OCSP_SERVER_PORT") : null;
         JSONObject linkedDomains = (JSONObject)jsonObj.get("LINKED_DOMAINS");
         DataObject dataObj = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("ADSSmartCardDetails");
         row.set("CERTIFICATE_NAME", cretName);
         row.set("CA_DN", caName);
         row.set("CERTIFICATE_FILE_NAME", certFileName);
         row.set("ALIAS_NAME", randomAliasName.toString());
         row.set("EXPIRES_ON", expiredOn.getTime());
         row.set("CRETIFICATE_MAPPING_ATTRIBUTE", cretMappingAttr);
         row.set("AD_MAPPING_ATTRIBUTE", adMappingAttr);
         row.set("OCSP_SERVER_NAME", ocspServerName);
         row.set("OCSP_SERVER_PORT", ocspServerPort);
         if (jsonObj.has("IS_ENABLED")) {
            row.set("IS_ENABLED", jsonObj.getBoolean("IS_ENABLED"));
         }

         dataObj.addRow(row);
         Iterator itr = linkedDomains.keys();

         while (itr.hasNext()) {
            Row linkedDomainRow = new Row("ADSSmartCardVsDomain");
            String domainName = (String)itr.next();
            linkedDomainRow.set("DOMAIN_DNS_NAME", domainName);
            linkedDomainRow.set("SMARTCARD_ID", row.get("SMARTCARD_ID"));
            dataObj.addRow(linkedDomainRow);
         }

         CommonUtil.getPersistence().add(dataObj);
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception in addSmartCardDetails : " + var18.getMessage());
         throw var18;
      }
   }

   public static File getExistingCertificateFile(String licenseFileSHA2Sum) {
      try {
         String certificateDirectory = System.getProperty("server.dir") + File.separator + certificateBackupLocation;
         if (new File(certificateDirectory).exists()) {
            Iterator it = FileUtils.iterateFiles(new File(certificateDirectory), null, false);

            while (it.hasNext()) {
               File file = (File)it.next();
               String fileSHA2 = CipherUtil.getSHA2Sum(file);
               if (fileSHA2.equalsIgnoreCase(licenseFileSHA2Sum)) {
                  String fileName = file.getName();
                  Criteria criteria = new Criteria(Column.getColumn("ADSSmartCardDetails", "CERTIFICATE_FILE_NAME"), fileName, 0);
                  Long numberOfmatches = DBUtil.getCount("ADSSmartCardDetails", criteria);
                  if (numberOfmatches > 0L) {
                     return file;
                  }

                  String base = FilenameUtils.removeExtension(fileName);
                  String extension = FilenameUtils.getExtension(fileName);
                  String newFileName = base + "_" + System.currentTimeMillis() + "." + extension;
                  File newFile = new File(file.getParent() + File.separator + newFileName);
                  file.renameTo(newFile);
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "", (Throwable)var12);
      }

      return null;
   }

   public static String addCertificateToTrustedStore(FormFile certFile, FileInputStream licenseFileContents, Long randomAliasName) throws Exception {
      return addCertificateToTrustedStore(certFile.getFileName(), licenseFileContents, randomAliasName);
   }

   public static String addCertificateToTrustedStore(String certFileName, InputStream licenseFileContents, Long randomAliasName) throws Exception {
      try {
         if (licenseFileContents != null) {
            byte[] b = new byte[licenseFileContents.available()];
            if (b.length > 16777216) {
               return null;
            }
         }

         ByteArrayInputStream certBAIS = null;
         String home = System.getProperty("server.dir");
         String certificateDirectory = home + File.separator + certificateBackupLocation;
         String FilePath = certificateDirectory + File.separator + certFileName;
         if (!new File(certificateDirectory).exists()) {
            new File(certificateDirectory).mkdirs();
         }

         File tmpCertFile = SecurityFileUtil.getFile(FilePath, certificateDirectory + File.separator);
         FileOutputStream certFos = new FileOutputStream(tmpCertFile);

         try {
            certBAIS = (ByteArrayInputStream)licenseFileContents;
            int data = 0;

            while ((data = certBAIS.read()) != -1) {
               char c = (char)data;
               certFos.write(c);
            }

            certFos.flush();
            certFos.close();
         } catch (Exception var16) {
            logger.log(Level.SEVERE, "", (Throwable)var16);
         } finally {
            certBAIS.close();
            certFos.close();
         }

         TrustStoreUtil.addCertificateToTrustedStore(tmpCertFile, String.valueOf(randomAliasName));
         return "success";
      } catch (Exception var18) {
         throw var18;
      }
   }

   public static boolean updateSmartCardDetails(
      String smartCardId,
      String cretMappingAttr,
      String adMappingAttr,
      String ocspServerName,
      Integer ocspServerPort,
      Boolean isEnabled,
      JSONObject linkedDomains
   ) {
      DataObject dataObj = null;

      try {
         logger.log(Level.SEVERE, "Update Smart Card Details is called " + smartCardId);
         Criteria crit = new Criteria(Column.getColumn("ADSSmartCardDetails", "SMARTCARD_ID"), smartCardId, 0);
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSSmartCardDetails"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.setCriteria(crit);
         Join join = new Join("ADSSmartCardDetails", "ADSSmartCardVsDomain", new String[]{"SMARTCARD_ID"}, new String[]{"SMARTCARD_ID"}, 2);
         query.addJoin(join);
         dataObj = CommonUtil.getPersistence().get(query);
         Row row = dataObj.getRow("ADSSmartCardDetails", (Criteria)null);
         if (row != null) {
            row.set("CRETIFICATE_MAPPING_ATTRIBUTE", cretMappingAttr);
            row.set("AD_MAPPING_ATTRIBUTE", adMappingAttr);
            row.set("OCSP_SERVER_NAME", ocspServerName);
            row.set("OCSP_SERVER_PORT", ocspServerPort);
            if (isEnabled != null) {
               row.set("IS_ENABLED", isEnabled);
            }

            dataObj.updateRow(row);
         }

         ArrayList<String> domainList = new ArrayList<>();
         crit = new Criteria(Column.getColumn("ADSSmartCardVsDomain", "SMARTCARD_ID"), smartCardId, 0);
         Iterator itr = linkedDomains.keys();

         while (itr.hasNext()) {
            domainList.add((String)itr.next());
         }

         Iterator it = dataObj.getRows("ADSSmartCardVsDomain", crit);

         while (it.hasNext()) {
            Row r1 = (Row)it.next();
            String domainName = (String)r1.get("DOMAIN_DNS_NAME");
            if (domainList.contains(domainName)) {
               domainList.remove(domainName);
            } else {
               dataObj.deleteRow(r1);
            }
         }

         for (String domainName : domainList) {
            Row linkedDomainRow = new Row("ADSSmartCardVsDomain");
            linkedDomainRow.set("DOMAIN_DNS_NAME", domainName);
            linkedDomainRow.set("SMARTCARD_ID", smartCardId);
            dataObj.addRow(linkedDomainRow);
         }

         CommonUtil.getPersistence().update(dataObj);
         return Boolean.TRUE;
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "", (Throwable)var18);
         return false;
      }
   }

   public static Hashtable<String, Object> authorizeUsingCertificates(HttpServletRequest request) {
      Hashtable<String, Object> hash = new Hashtable<>();

      try {
         ArrayList<Hashtable> smartCardHashList = getEnabledSmartCardList();
         String errorMessage = new String();
         if (getIsRestartRequired()) {
            errorMessage = "ads.login.smartcard_authentication_error.restart_product_for_smartcard_changes_to_reflect";
         } else {
            for (Hashtable smartCardHash : smartCardHashList) {
               String certAttribute = (String)smartCardHash.get("CRETIFICATE_MAPPING_ATTRIBUTE");
               String caName = (String)smartCardHash.get("CA_DN");
               String adAttribute = (String)smartCardHash.get("AD_MAPPING_ATTRIBUTE");
               String ocspServerName = (String)smartCardHash.get("OCSP_SERVER_NAME");
               Integer ocspServerPort = (Integer)smartCardHash.get("OCSP_SERVER_PORT");
               JSONArray linkedDomains = (JSONArray)smartCardHash.get("LINKED_DOMAINS");
               Boolean isCAMatched = Boolean.FALSE;
               String attValue = null;
               java.security.cert.X509Certificate inputCertificate = null;
               java.security.cert.X509Certificate[] certArray = (java.security.cert.X509Certificate[])request.getAttribute(
                  "javax.servlet.request.X509Certificate"
               );
               if (certArray != null && certArray.length > 0) {
                  for (int i = 0; i < certArray.length; i++) {
                     inputCertificate = certArray[i];
                     if (!caName.equals(inputCertificate.getIssuerDN().getName()) && !isCAMatched) {
                        if (errorMessage.equalsIgnoreCase("")) {
                           errorMessage = "ads.login.smartcard_authentication_error.certificate_issuer_is_not_authorized";
                        }
                        break;
                     }

                     isCAMatched = Boolean.TRUE;

                     try {
                        attValue = getCertificateAttrValue(inputCertificate, certAttribute);
                        if (attValue == null && i == certArray.length - 1) {
                           errorMessage = "ads.login.smartcard_authentication_error.unable_to_fetch_user_details_from_certificate_please_contact_adminstrator";
                        }
                     } catch (Exception var23) {
                        errorMessage = "ads.login.smartcard_authentication_error.unable_to_fetch_user_details_from_certificate_please_contact_adminstrator";
                        logger.log(Level.SEVERE, "", (Throwable)var23);
                     }

                     if (attValue != null) {
                        for (int domainCounter = 0; domainCounter < linkedDomains.length(); domainCounter++) {
                           Properties userProps = getUserDetailsAndCertificate(adAttribute, attValue, (String)linkedDomains.get(domainCounter));
                           String userDN = (String)userProps.get("distinguishedName");
                           if (userDN != null && !userDN.equalsIgnoreCase("-")) {
                              Hashtable userHash = smartCardADAuthentication(userProps, inputCertificate, (String)linkedDomains.get(domainCounter));
                              if (userHash.containsKey("IS_AUTHORIZED") && (Boolean)userHash.get("IS_AUTHORIZED")) {
                                 if ("-".equals(ocspServerName) || ocspServerPort == null || ocspServerPort == 0) {
                                    hash.put("IS_AUTHORIZED", Boolean.TRUE);
                                    hash.put("LOGIN_NAME", (String)userHash.get("LOGIN_NAME"));
                                    hash.put("DOMAIN_NAME", (String)userHash.get("DOMAIN_NAME"));
                                    hash.put("DOMAIN_DNS_NAME", (String)userHash.get("DOMAIN_DNS_NAME"));
                                    hash.put("DOMAIN_FLAT_NAME", (String)userHash.get("DOMAIN_FLAT_NAME"));
                                    return hash;
                                 }

                                 try {
                                    String ocspMessage = ocspValidate(inputCertificate, ocspServerName, ocspServerPort);
                                    if (ocspMessage.equals("SUCCESS")) {
                                       hash.put("IS_AUTHORIZED", Boolean.TRUE);
                                       hash.put("LOGIN_NAME", (String)userHash.get("LOGIN_NAME"));
                                       hash.put("DOMAIN_NAME", (String)userHash.get("DOMAIN_NAME"));
                                       hash.put("DOMAIN_DNS_NAME", (String)userHash.get("DOMAIN_DNS_NAME"));
                                       hash.put("DOMAIN_FLAT_NAME", (String)userHash.get("DOMAIN_FLAT_NAME"));
                                       return hash;
                                    }

                                    errorMessage = "ads.login.smartcard_authentication_error.certificate_is_in_revocation_list";
                                 } catch (Exception var22) {
                                    errorMessage = "ads.login.smartcard_authentication_error.unable_to_bind_with_ocsp_server";
                                    logger.log(Level.SEVERE, "", (Throwable)var22);
                                 }
                              } else if (!userHash.containsKey("IS_AUTHORIZED")) {
                                 errorMessage = (String)userHash.get("ErrorMessage");
                              } else {
                                 errorMessage = "ads.login.smartcard_authentication_error.unable_to_authorize_using_smart_card_certificates";
                              }
                           } else {
                              errorMessage = "ads.login.smartcard_authentication_error.unable_to_find_tech_using_the_ad_mapping";
                           }
                        }
                     }
                  }
               } else {
                  errorMessage = "ads.login.smartcard_authentication_error.unable_to_fetch_user_certificate";
               }
            }
         }

         hash.put("IS_AUTHORIZED", Boolean.FALSE);
         hash.put("ErrorMessage", errorMessage);
      } catch (Exception var24) {
         logger.log(Level.SEVERE, "", (Throwable)var24);
      }

      return hash;
   }

   private static String getCertificateAttrValue(java.security.cert.X509Certificate inputCertificate, String certAttribute) {
      String attValue = null;

      try {
         if (certAttribute.startsWith("SAN")) {
            attValue = getSANValue(inputCertificate.getSubjectAlternativeNames(), certAttribute);
         } else if (certAttribute.equalsIgnoreCase("CommonName") || certAttribute.equalsIgnoreCase("Subject")) {
            X500Principal principal = inputCertificate.getSubjectX500Principal();
            X500Name x500name = new X500Name(principal.getName());
            String CNvalue = IETFUtils.valueToString(x500name.getRDNs(BCStyle.CN)[0].getFirst().getValue());
            attValue = CNvalue.replaceAll("\\\\", "");
         } else if (!certAttribute.equalsIgnoreCase("emailaddress") && certAttribute.indexOf("email") <= 0) {
            if (!certAttribute.equals("DN") && certAttribute.toLowerCase().indexOf("distinguished") == -1) {
               String subject = inputCertificate.getSubjectX500Principal().toString();
               int index = -1;
               if (subject != null) {
                  index = subject.indexOf(certAttribute);
               }

               if (index != -1) {
                  subject = subject.substring(index);
                  index = subject.indexOf(",");
                  subject = subject.substring(0, index);
                  String[] sNumber = subject.split("=");
                  attValue = sNumber[1].trim();
               }
            } else {
               attValue = inputCertificate.getSubjectX500Principal().getName();
            }
         } else {
            String cert = inputCertificate.getSubjectX500Principal().toString();
            int indexx = cert.indexOf("E=");
            if (indexx != -1) {
               cert = cert.substring(indexx);
               indexx = cert.indexOf(",");
               attValue = cert.substring(2, indexx);
            }

            indexx = cert.indexOf("EMAILADDRESS=");
            if (indexx != -1) {
               cert = cert.substring(indexx);
               indexx = cert.indexOf(",");
               attValue = cert.substring(13, indexx);
            }
         }

         if (attValue != null && attValue.startsWith("\"") && attValue.endsWith("\"")) {
            attValue = attValue.substring(1, attValue.length() - 1);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "", (Throwable)var6);
      }

      return attValue;
   }

   public static Hashtable<String, Object> smartCardADAuthentication(
      Properties userProp, java.security.cert.X509Certificate inputCertificate, String domainName
   ) {
      Hashtable<String, Object> hash = new Hashtable<>();

      try {
         Boolean userHasCertificate = Boolean.FALSE;
         String loginName = (String)userProp.get("sAMAccountName");
         ArrayList certsList = (ArrayList)userProp.get("userCertificate");

         for (int counter = 0; counter < certsList.size(); counter++) {
            String certs = (String)certsList.get(counter);
            userHasCertificate = Boolean.TRUE;

            try {
               java.security.cert.X509Certificate userADCert = (java.security.cert.X509Certificate)CertificateFactory.getInstance("X.509")
                  .generateCertificate(new ByteArrayInputStream(hexStringToByteArray(certs)));
               if (inputCertificate.equals(userADCert)) {
                  JSONObject domainJSON = ADSDomainHandler.getDomainDetails(domainName);
                  hash.put("IS_AUTHORIZED", Boolean.TRUE);
                  hash.put("LOGIN_NAME", loginName);
                  hash.put("DOMAIN_NAME", domainJSON.get("DOMAIN_NAME"));
                  hash.put("DOMAIN_DNS_NAME", domainJSON.get("DOMAIN_DNS_NAME"));
                  hash.put("DOMAIN_FLAT_NAME", domainJSON.get("DOMAIN_FLAT_NAME"));
                  return hash;
               }

               hash.put("IS_AUTHORIZED", Boolean.FALSE);
               hash.put("ErrorMessage", "ads.login.smartcard_authentication_error.user_certificate_does_not_matches");
            } catch (Exception var11) {
               logger.log(Level.SEVERE, "", (Throwable)var11);
               hash.put("IS_AUTHORIZED", Boolean.FALSE);
               hash.put("ErrorMessage", "ads.login.smartcard_authentication_error.unable_to_find_user_provided_user_certificate_in_AD");
            }
         }

         if (!userHasCertificate) {
            hash.put("IS_AUTHORIZED", Boolean.FALSE);
            hash.put("ErrorMessage", "ads.login.smartcard_authentication_error.unable_to_find_provided_user_certificate_in_AD");
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "", (Throwable)var12);
      }

      return hash;
   }

   public static String getSANValue(Collection col, String certAttribute) {
      String sanValue = null;

      try {
         if (col != null && !col.isEmpty()) {
            for (List list : col) {
               Integer val = (Integer)list.get(0);
               if (val == 0 && certAttribute.equals("SAN.OtherName")) {
                  byte[] aVal = (byte[])list.get(1);
                  ASN1InputStream decoder = new ASN1InputStream(aVal);
                  ASN1Primitive primitive = decoder.readObject();
                  decoder.close();
                  if (primitive instanceof DLSequence) {
                     ASN1Encodable encoded = ((DLSequence)primitive).getObjectAt(1);
                     if (encoded instanceof DLTaggedObject) {
                        ASN1Primitive innerPrimitive = ((DLTaggedObject)encoded).getBaseObject().toASN1Primitive();
                        if (innerPrimitive instanceof DLTaggedObject) {
                           ASN1Primitive finalPrimitive = ((DLTaggedObject)innerPrimitive).getBaseObject().toASN1Primitive();
                           if (finalPrimitive instanceof ASN1String) {
                              sanValue = ((ASN1String)finalPrimitive).getString();
                           } else {
                              logger.log(Level.INFO, "Expected ASN1String but found " + finalPrimitive.getClass().getName());
                           }
                        } else {
                           logger.log(Level.INFO, "Expected DLTaggedObject but found " + innerPrimitive.getClass().getName());
                        }
                     } else {
                        logger.log(Level.INFO, "Expected DLTaggedObject but found " + encoded.getClass().getName());
                     }
                  } else {
                     logger.log(Level.INFO, "Expected DLSequence but found " + primitive.getClass().getName());
                  }
                  break;
               }

               if (val == 1 && certAttribute.equals("SAN.RFC822Name")) {
                  sanValue = (String)list.get(1);
                  break;
               }

               if (val == 2 && certAttribute.equals("SAN.DNSName")) {
                  sanValue = (String)list.get(1);
                  break;
               }

               if (val == 4 && certAttribute.equals("SAN.DirName")) {
                  sanValue = (String)list.get(1);
                  break;
               }

               if (val == 6 && certAttribute.equals("SAN.URI")) {
                  sanValue = (String)list.get(1);
                  break;
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "", (Throwable)var12);
      }

      return sanValue;
   }

   public static byte[] hexStringToByteArray(String s) {
      byte[] b = null;

      try {
         b = new byte[s.length() / 2];
         String file_string = new String();

         for (int i = 0; i < b.length; i++) {
            int index = i * 2;
            int v = Integer.parseInt(s.substring(index, index + 2), 16);
            b[i] = (byte)v;
            file_string = file_string + b[i];
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "", (Throwable)var6);
      }

      return b;
   }

   public static String ocspValidate(java.security.cert.X509Certificate certificate, String ocspServerName, Integer ocspServerPort) {
      try {
         Security.setProperty("ocsp.enable", "true");
         CertPath cp = null;
         Vector certs = new Vector();
         certs.add(certificate);
         CertificateFactory cf = CertificateFactory.getInstance("X509");
         cp = cf.generateCertPath(certs);
         KeyStore keyStore = KeyStore.getInstance(KeyStore.getDefaultType());
         String password = "changeit";
         String home = System.getProperty("server.dir");
         String trustStoreFile = home + File.separator + "jre/lib/security/cacerts";
         FileInputStream fis = null;

         try {
            fis = new FileInputStream(trustStoreFile);
            keyStore.load(fis, password.toCharArray());
         } catch (Exception var22) {
            logger.log(Level.SEVERE, "", (Throwable)var22);
         } finally {
            if (fis != null) {
               try {
                  fis.close();
               } catch (Exception var21) {
                  logger.log(Level.SEVERE, "", (Throwable)var21);
               }
            }
         }

         PKIXParameters params = new PKIXParameters(keyStore);
         params.setRevocationEnabled(true);
         CertPathValidator pathValidator = CertPathValidator.getInstance("PKIX");
         PKIXCertPathValidatorResult e = (PKIXCertPathValidatorResult)pathValidator.validate(cp, params);
         return "SUCCESS";
      } catch (CertPathValidatorException var24) {
         String errMessage = var24.getMessage();
         if (errMessage == null
            || !errMessage.equals("Must specify the location of an OCSP Responder") && !errMessage.equals("Cannot find the location of the OCSP Responder")) {
            logger.log(Level.SEVERE, var24.getMessage(), (Throwable)var24);
            return var24.getMessage();
         } else {
            return "SUCCESS";
         }
      } catch (Exception var25) {
         logger.log(Level.SEVERE, var25.getMessage(), (Throwable)var25);
         return var25.getMessage();
      }
   }

   public static Properties getUserDetailsAndCertificate(String adAttribute, String mappingValue, String domainName) {
      Properties ret = new Properties();

      try {
         String[] props = new String[]{"distinguishedName", "userCertificate", "sAMAccountName"};
         ArrayList attributeList = new ArrayList();

         for (int i = 0; i < props.length; i++) {
            attributeList.add(props[i]);
         }

         String searchString = "(&(objectClass=user)(objectCategory=person)(" + adAttribute + "=" + StrUtil.ldapEscape(mappingValue) + "))";
         Properties domainDetails = ADSDomainHandler.getDomainCredentialValues(domainName);
         ArrayList list = ADSNativeHandler.getObjectsWithOutListener(
            domainDetails, (String)domainDetails.get("DEFAULT_NAMING_CONTEXT"), attributeList, searchString
         );
         if (list.size() > 0) {
            Properties p = (Properties)list.get(0);

            for (int i = 0; i < props.length; i++) {
               ArrayList values = (ArrayList)p.get(props[i]);
               String key = props[i];
               if (key.equals("userCertificate")) {
                  if (values != null && values.size() > 0) {
                     ret.put(key, values);
                  } else {
                     ret.put(key, new ArrayList());
                  }
               } else if (values != null && values.size() > 0) {
                  ret.put(key, values.get(0));
               } else {
                  ret.put(key, "-");
               }
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "", (Throwable)var13);
      }

      return ret;
   }

   public static Long getAliasName(String fileName) {
      Long aliasName = null;

      try {
         Criteria fileNameCriteria = new Criteria(Column.getColumn("ADSSmartCardDetails", "CERTIFICATE_FILE_NAME"), fileName, 0);
         DataObject dObj = CommonUtil.getPersistence().get("ADSSmartCardDetails", fileNameCriteria);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow("ADSSmartCardDetails");
            aliasName = Long.valueOf((String)row.get("ALIAS_NAME"));
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "", (Throwable)var5);
      }

      logger.log(Level.SEVERE, "getAliasName : " + aliasName);
      return aliasName;
   }

   public static JSONArray getCertificateMappingAttributes() {
      JSONArray certificateAttributes = new JSONArray();

      try {
         List<String> newCertAttributes = new ArrayList<>();
         List<String> certAttributes = new ArrayList<>(Arrays.asList(MAPPING_ATTIBIUTES_IN_CERTIFICATE));
         DataObject dObj = CommonUtil.getPersistence().get("ADSSmartCardDetails", (Criteria)null);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("ADSSmartCardDetails");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String certificateMapping = (String)row.get("CRETIFICATE_MAPPING_ATTRIBUTE");
               if (!certAttributes.contains(certificateMapping) && !newCertAttributes.contains(certificateMapping)) {
                  newCertAttributes.add(certificateMapping);
               }
            }
         }

         if (newCertAttributes.size() > 0) {
            newCertAttributes.addAll(certAttributes);
            Collections.sort(newCertAttributes, String.CASE_INSENSITIVE_ORDER);
            certificateAttributes = new JSONArray(newCertAttributes);
         } else {
            Collections.sort(certAttributes, String.CASE_INSENSITIVE_ORDER);
            certificateAttributes = new JSONArray(certAttributes);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "", (Throwable)var7);
      }

      return certificateAttributes;
   }

   public static JSONArray getADMappingAttributes() {
      JSONArray adAttributes = new JSONArray();

      try {
         List<String> newAttributes = new ArrayList<>();
         List<String> attributes = new ArrayList<>(Arrays.asList(MAPPING_ATTIBIUTES_IN_AD));
         DataObject dObj = CommonUtil.getPersistence().get("ADSSmartCardDetails", (Criteria)null);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("ADSSmartCardDetails");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String adMapping = (String)row.get("AD_MAPPING_ATTRIBUTE");
               if (!attributes.contains(adMapping) && !newAttributes.contains(adMapping)) {
                  newAttributes.add(adMapping);
               }
            }
         }

         if (newAttributes.size() > 0) {
            newAttributes.addAll(attributes);
            Collections.sort(newAttributes, String.CASE_INSENSITIVE_ORDER);
            adAttributes = new JSONArray(newAttributes);
         } else {
            Collections.sort(attributes, String.CASE_INSENSITIVE_ORDER);
            adAttributes = new JSONArray(attributes);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "", (Throwable)var7);
      }

      return adAttributes;
   }

   public static String getUnqiueSmartCardCerFileName(String filename) {
      try {
         String certificateDirectory = System.getProperty("server.dir") + File.separator + certificateBackupLocation;
         if (!new File(certificateDirectory).exists()) {
            new File(certificateDirectory).mkdirs();
         }

         String tempCertFileName = certificateDirectory + File.separator + filename;
         if (new File(tempCertFileName).exists()) {
            String base = FilenameUtils.removeExtension(filename);
            String extension = FilenameUtils.getExtension(filename);
            filename = base + "_" + System.currentTimeMillis() + "." + extension;
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "", (Throwable)var5);
      }

      return filename;
   }

   public static void deleteSmartCardDetails(String domainDnsName) {
      ArrayList<String> domainList = new ArrayList<>();
      domainList.add(domainDnsName);
      deleteSmartCardDetails(null, domainList);
   }

   public static void deleteSmartCardDetails(Long deleteSmartCardId, ArrayList<String> domainDnsNameList) {
      try {
         List<Long> delteSmartCardIds = new ArrayList<>();
         Criteria cri = new Criteria(Column.getColumn("ADSSmartCardVsDomain", "DOMAIN_DNS_NAME"), domainDnsNameList.toArray(), 8);
         if (deleteSmartCardId != null) {
            cri = cri.and(new Criteria(Column.getColumn("ADSSmartCardVsDomain", "SMARTCARD_ID"), deleteSmartCardId, 0));
         }

         DataObject dataObj = CommonUtil.getPersistence().get("ADSSmartCardVsDomain", cri);
         DataObject dataObjClone = (DataObject)dataObj.clone();
         Iterator iterator = dataObjClone.getRows("ADSSmartCardVsDomain");

         while (iterator.hasNext()) {
            Row smartCardRow = (Row)iterator.next();
            Long smartCardId = (Long)smartCardRow.get("SMARTCARD_ID");
            Long count = DBUtil.getCount("ADSSmartCardVsDomain", new Criteria(Column.getColumn("ADSSmartCardVsDomain", "SMARTCARD_ID"), smartCardId, 0));
            if (count == 1L) {
               delteSmartCardIds.add(smartCardId);
            } else {
               dataObj.deleteRow(smartCardRow);
            }
         }

         CommonUtil.getPersistence().update(dataObj);

         for (int i = 0; i < delteSmartCardIds.size(); i++) {
            deleteSmartCardDetails(delteSmartCardIds.get(i));
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "", (Throwable)var10);
      }
   }

   public static JSONArray checkLinkeddomain(JSONObject smartCardConfig) {
      JSONArray domains = new JSONArray();
      JSONObject linked = new JSONObject();
      boolean flag = true;

      try {
         JSONObject linkedDomains = (JSONObject)smartCardConfig.get("LINKED_DOMAINS");
         Iterator itr = linkedDomains.keys();

         while (itr.hasNext()) {
            String domainName = (String)itr.next();
            if (!ADSDomainHandler.checkDomainExists(domainName)) {
               domains.put(domainName);
            } else {
               linked.put(domainName, domainName);
            }
         }

         smartCardConfig.put("LINKED_DOMAINS", linked);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Error in checkLinked Domains" + var7.getMessage());
      }

      return domains;
   }

   public static JSONObject addNewSmartCard(byte[] licenseFileContents, String licenseFileSHA2Sum, String certFileName, JSONObject smartCardConfig) throws Exception {
      X509Certificate x509Cert = null;
      JSONObject result = new JSONObject();
      if (!SSLHandler.isSSLEnabled()) {
         result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.alert_enable_ssl_port");
         return result;
      } else {
         InputStream fileContent = new ByteArrayInputStream(licenseFileContents);
         JSONArray checkDomain = checkLinkeddomain(smartCardConfig);
         if (checkDomain.length() > 0) {
            result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.some_domains_are_not_linked");
            result.put("PARAMS", checkDomain);
            if (JSONUtil.getJSONLength(smartCardConfig.getJSONObject("LINKED_DOMAINS")) == 0) {
               return result;
            }
         }

         try {
            try {
               x509Cert = X509Certificate.getInstance(licenseFileContents);
            } catch (Exception var16) {
               result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.alert_root_certificate_import_failed");
               throw var16;
            }

            Date expiredOn = x509Cert.getNotAfter();
            Date currentDate = new Date();
            if (currentDate.before(expiredOn)) {
               if (smartCardConfig.has("CRETIFICATE_MAPPING_ATTRIBUTE") && smartCardConfig.has("AD_MAPPING_ATTRIBUTE")) {
                  Long randomAliasName = System.currentTimeMillis();
                  String certificateResult = null;
                  File existingCertificateFile = getExistingCertificateFile(licenseFileSHA2Sum);
                  if (existingCertificateFile == null) {
                     certFileName = getUnqiueSmartCardCerFileName(certFileName);
                     certificateResult = addCertificateToTrustedStore(certFileName, fileContent, randomAliasName);
                     logger.log(Level.SEVERE, "Certificate To Trusted Store is result" + certificateResult);
                  }

                  if (existingCertificateFile == null && !certificateResult.startsWith("success")) {
                     result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.failed_to_add_smartcard");
                  } else {
                     String fileName = existingCertificateFile != null ? existingCertificateFile.getName() : certFileName;
                     Long aliasName = getAliasName(fileName);
                     aliasName = aliasName != null ? aliasName : randomAliasName;
                     JSONObject returnStatus = isConfigAlreadyPresent(x509Cert, licenseFileSHA2Sum, certFileName, smartCardConfig);
                     if (returnStatus.has("eSTATUS")) {
                        result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.duplicate_entry");
                        result.put("duplicateDomains", returnStatus.optString("eSTATUS", null));
                     } else {
                        addSmartCardDetails(x509Cert, smartCardConfig, fileName, aliasName);
                        if (!isSmartCardEnabled()) {
                           enableDisableSmarCard(Boolean.TRUE);
                        }

                        if (isRestartRequired) {
                           result.put("sSTATUS", "ads.admin.logon_settings.smartcard_settings.restart_product_for_smartcard_changes_to_reflect");
                        } else {
                           result.put("sSTATUS", "ads.admin.logon_settings.smartcard_settings.successfully_added_smartcard");
                        }
                     }
                  }
               }
            } else {
               result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.alert_root_certificate_expired");
            }
         } catch (Exception var17) {
            logger.log(Level.SEVERE, "", (Throwable)var17);
            if (!result.has("eSTATUS")) {
               result.put("eSTATUS", "ads.admin.logon_settings.smartcard_settings.failed_to_add_smartcard");
            }
         }

         return result;
      }
   }

   public static JSONObject applyCertificates(
      ArrayList<String> productList, byte[] licenseFileContents, String licenseFileSHA2Sum, String certFileName, JSONObject smartcardConfig
   ) {
      JSONObject statusMessage = new JSONObject();
      JSONObject status = new JSONObject();
      Properties params = new Properties();

      try {
         String currentProduct = String.valueOf(CommonUtil.getProductId());
         if (productList.contains(currentProduct)) {
            productList.remove(currentProduct);
            JSONObject config = new JSONObject(smartcardConfig.toString());
            status = addNewSmartCard(licenseFileContents, licenseFileSHA2Sum, certFileName, config);
            setSmartCardErrorStatus(CommonUtil.getProductId(), status, statusMessage);
            if (getSmartCardErrorStatus(status)) {
               if (!productList.isEmpty()) {
                  productList.clear();
               }
            } else if (status.has("sSTATUS")) {
               addMETrackEntry(CommonUtil.getProductId(), "ADD");
            }
         }

         params.put("CERTIFICATE_FILE", Base64.encodeBase64URLSafeString(licenseFileContents));
         params.put("SMARTCARD_CONFIG", smartcardConfig.toString());
         params.put("CERTIFICATE_NAME", certFileName);

         for (String prodId : productList) {
            RestAPI api = new RestAPI();

            try {
               api.execute(Long.parseLong(prodId), "ADD_SMARTCARD_CONFIG", params);
               status = api.getResponseJSON();
               if (getSmartCardErrorStatus(status)) {
                  setSmartCardErrorStatus(Long.parseLong(prodId), status, statusMessage);
                  break;
               }

               if (status.has("sSTATUS")) {
                  addMETrackEntry(Long.valueOf(prodId), "ADD");
               }
            } catch (Exception var13) {
               status.put("eSTATUS", new RestAPIErrorHandlerImpl().getErrorProperties("00000002").getProperty("STATUS_MESSAGE"));
            }

            setSmartCardErrorStatus(Long.parseLong(prodId), status, statusMessage);
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "error Occurred in applycertificate" + var14.getMessage());
      }

      return statusMessage;
   }

   public static JSONArray formatSmartCardList(JSONArray smartCardList, JSONObject dateTimeFormat) {
      SimpleDateFormat formatter = null;
      String timeZone = null;
      String timeFormat = null;
      TimeZone tz = null;
      boolean isTimeZone = false;
      String timeZoneName = null;

      try {
         if (dateTimeFormat.has("TIME_FORMAT")) {
            timeFormat = dateTimeFormat.optString("TIME_FORMAT", null);
            isTimeZone = timeFormat.indexOf(122) > 0;
            formatter = new SimpleDateFormat(timeFormat);
         } else {
            formatter = new SimpleDateFormat();
         }

         if (dateTimeFormat.has("TIME_ZONE_STRING")) {
            timeZone = dateTimeFormat.optString("TIME_ZONE_STRING", null);
            tz = TimeZone.getTimeZone(timeZone);
            formatter.setTimeZone(tz);
         }

         for (int i = 0; i < smartCardList.length(); i++) {
            String time = smartCardList.getJSONObject(i).optString("EXPIRES_ON_TIME", null);
            String formattedTime = formatter.format(new Date(Long.parseLong(time)));
            smartCardList.getJSONObject(i).put("EXPIRES_ON", formattedTime);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Error Occured" + var11.getMessage());
      }

      return smartCardList;
   }

   public static JSONObject getSmartCardTableData(Long prodId, JSONObject requestParames) throws Exception {
      Properties param = new Properties();
      JSONObject result = new JSONObject();

      try {
         RestAPI api = new RestAPI();

         try {
            param.put("PAGE", requestParames.has("PAGE") ? requestParames.getInt("PAGE") : 1);
            if (requestParames.has("SEARCH_CERTIFICATE") && !requestParames.optString("SEARCH_CERTIFICATE").isEmpty()) {
               param.put("SEARCH_CERTIFICATE", requestParames.optString("SEARCH_CERTIFICATE", null));
            }

            if (requestParames.has("SEARCH_LINKED_DOMAINS") && !requestParames.optString("SEARCH_LINKED_DOMAINS").isEmpty()) {
               param.put("SEARCH_LINKED_DOMAINS", requestParames.optString("SEARCH_LINKED_DOMAINS", null));
            }

            api.execute(prodId, "GET_SMARTCARD_TABLE_CONFIG", param);
            result = api.getResponseJSON();
            if (result == null || result.length() == 0) {
               throw new Exception("result from product" + CommonUtil.getProductDisplayName(prodId) + "is null");
            }
         } catch (Exception var6) {
            result.put("IS_RUNNING", false);
            result.put("eSTATUS", new RestAPIErrorHandlerImpl().getErrorProperties("00000002").getProperty("STATUS_MESSAGE"));
            logger.log(Level.SEVERE, "Error Occured On getting Table config  " + CommonUtil.getProductTagName(prodId));
         }
      } catch (Exception var7) {
         result.put("eSTATUS", "ads.ssl_tool.message.unexpected_error");
         logger.log(Level.SEVERE, "Error Occured On " + CommonUtil.getProductTagName());
      }

      return result;
   }

   public static JSONObject updateIntegratedProductSmartcard(Long prodId, JSONObject smartCardConfig) throws Exception {
      Properties param = new Properties();
      JSONObject result = new JSONObject();

      try {
         RestAPI api = new RestAPI();

         try {
            param.put("UDPATE_SMARTCARD_CONFIG", smartCardConfig);
            api.execute(prodId, "UPDATE_SMARTCARD", param);
            result = api.getResponseJSON();
         } catch (Exception var6) {
            result.put("eSTATUS", new RestAPIErrorHandlerImpl().getErrorProperties("00000002").getProperty("STATUS_MESSAGE"));
            logger.log(Level.SEVERE, "Error Occured On Updating SmartCard On " + CommonUtil.getProductName(String.valueOf(prodId)));
         }
      } catch (Exception var7) {
         result.put("eSTATUS", "ads.ssl_tool.message.unexpected_error");
         logger.log(Level.SEVERE, "Error Occured On " + CommonUtil.getProductTagName());
      }

      return result;
   }

   public static JSONObject deleteIntegratedProductSmartcard(Long prodId, Long smartCardId) throws Exception {
      Properties param = new Properties();
      JSONObject result = new JSONObject();

      try {
         RestAPI api = new RestAPI();

         try {
            param.put("SMARTCARD_ID", smartCardId);
            api.execute(prodId, "DELETE_SMARTCARD", param);
            result = api.getResponseJSON();
         } catch (Exception var6) {
            result.put("eSTATUS", new RestAPIErrorHandlerImpl().getErrorProperties("00000002").getProperty("STATUS_MESSAGE"));
            logger.log(Level.SEVERE, "Error Occured On Updating SmartCard On " + CommonUtil.getProductDisplayName(prodId));
         }
      } catch (Exception var7) {
         result.put("eSTATUS", "ads.ssl_tool.message.unexpected_error");
         logger.log(Level.SEVERE, "Error Occured On " + CommonUtil.getProductTagName());
      }

      return result;
   }

   public static JSONObject enableDisableIntegratedProductSmartCard(Long prodId, Long smartCardId, Boolean isEnabled) throws Exception {
      Properties param = new Properties();
      JSONObject result = new JSONObject();

      try {
         RestAPI api = new RestAPI();

         try {
            param.put("SMARTCARD_ID", smartCardId);
            param.put("IS_ENABLED", isEnabled);
            api.execute(prodId, "ENABLE_DISABLE_SMARTCARD", param);
            result = api.getResponseJSON();
         } catch (Exception var7) {
            result.put("eSTATUS", new RestAPIErrorHandlerImpl().getErrorProperties("00000002").getProperty("STATUS_MESSAGE"));
            logger.log(Level.SEVERE, "Error Occured On Updating SmartCard On " + CommonUtil.getProductName(String.valueOf(prodId)));
         }
      } catch (Exception var8) {
         result.put("eSTATUS", "ads.ssl_tool.message.unexpected_error");
         logger.log(Level.SEVERE, "Error Occured On " + CommonUtil.getProductTagName());
      }

      return result;
   }

   public static void getIntegratedProductsSmartCardConfig(JSONObject smartCardDetails, JSONObject dateFormat) throws JSONException {
      new JSONObject();
      JSONArray productDetails = new JSONArray();
      JSONArray smartCardProducts = new JSONArray();
      JSONObject detail = new JSONObject();
      detail.put("IS_ENABLED", false);
      detail.put("ID", CommonUtil.getProductTagName());
      detail.put("PRODUCT_ID", CommonUtil.getProductId());
      detail.put("DISPLAY_NAME", CommonUtil.getProductDisplayName());
      detail.put("IS_SSL_ENABLED", SSLHandler.isSSLEnabled());
      detail.put("IS_RUNNING", true);
      smartCardProducts.put(detail);
      if (CommonUtil.isParentProduct()) {
         ArrayList<Long> productList = getSmartCardProducts();
         if (productList.contains(CommonUtil.getProductId())) {
            productList.remove(CommonUtil.getProductId());
         }

         RestAPI api = new RestAPI();
         Properties params = new Properties();

         for (Long prodId : productList) {
            JSONObject details = new JSONObject();
            details.put("IS_ENABLED", false);
            details.put("ID", CommonUtil.getProductTagName(prodId));
            details.put("PRODUCT_ID", prodId);
            details.put("DISPLAY_NAME", CommonUtil.getProductDisplayName(prodId));

            try {
               api.execute(prodId, "GET_SMARTCARD_CONFIG", params);
               JSONObject result = api.getResponseJSON();
               if (result == null || result.length() <= 0) {
                  throw new Exception("result from product" + CommonUtil.getProductDisplayName(prodId) + "is null");
               }

               if (RestAPIUtil.isAuthorizationFailed(result)) {
                  throw new Exception("USER_NOT_AUTHORIZED");
               }

               productDetails.put(result);
               details.put("IS_SSL_ENABLED", result.has("IS_SSL_ENABLED") ? result.getBoolean("IS_SSL_ENABLED") : false);
               details.put("IS_RUNNING", true);
               smartCardProducts.put(details);
            } catch (Exception var13) {
               details.put("IS_SSL_ENABLED", false);
               details.put("IS_RUNNING", false);
               details.put("DESCRIPTION", "ads.admin.integration_settings.server_down");
               if (var13.getMessage().equals("USER_NOT_AUTHORIZED")) {
                  details.put("DESCRIPTION", "ads.restapi.error.user_not_authorized");
               }

               smartCardProducts.put(details);
               logger.log(Level.SEVERE, "Error Occured On fetching Data From " + CommonUtil.getProductTagName(prodId));
            }
         }
      }

      JSONArray smartCardList = formatSmartCardList(smartCardDetails.getJSONArray("SMARTCARD_LIST"), dateFormat);
      smartCardDetails.put("SMARTCARD_LIST", smartCardList);

      for (int j = 0; j < productDetails.length(); j++) {
         smartCardList = productDetails.getJSONObject(j).has("SMARTCARD_LIST")
            ? productDetails.getJSONObject(j).getJSONArray("SMARTCARD_LIST")
            : new JSONArray();
         smartCardList = formatSmartCardList(smartCardList, dateFormat);
         productDetails.getJSONObject(j).put("SMARTCARD_LIST", smartCardList);
      }

      smartCardDetails.put("SMARTCARD_PRODUCTS", smartCardProducts);
      smartCardDetails.put("INTEGRATED_PRODUCT_DETAILS", productDetails);
   }

   public static ArrayList<Long> getSmartCardProducts() {
      ArrayList<Long> supportedProducts = new ArrayList<>();

      try {
         new JSONObject();
         Long currentProductId = CommonUtil.getProductId();
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), currentProductId, 1);
         DataObject obj = CommonUtil.getPersistence().get(Arrays.asList("ADSProductDetails", "ADSProducts"), c);
         obj.sortRows("ADSProducts", new SortColumn[]{new SortColumn(new Column("ADSProducts", "PRIORITY_ID"), true)});
         if (obj.containsTable("ADSProductDetails")) {
            JSONObject featuredProducts = FeatureUtil.getFeatures("CENTRALIZED_SCA");
            Iterator it = obj.getRows("ADSProducts");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long productId = (Long)r.get("PRODUCT_ID");
               if (featuredProducts.has(String.valueOf(productId))
                  && featuredProducts.getJSONObject(String.valueOf(productId)).optBoolean("IS_ENABLED")
                  && RestAPIUtil.checkApiExists(productId, "UPDATE_SMARTCARD")) {
                  supportedProducts.add(productId);
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, " exception in getSmartCardProducts", (Throwable)var9);
      }

      return supportedProducts;
   }

   public static JSONObject enableIntegratedProductSmartCard(Long prodId, JSONObject data) {
      Properties param = new Properties();
      JSONObject result = new JSONObject();

      try {
         param.put("IS_ENABLED", data.optString("IS_ENABLED", null));
         RestAPI api = new RestAPI();

         try {
            api.execute(prodId, "ENABLE_DISABLE_SMARTCARD_CONFIG", param);
            result = api.getResponseJSON();
         } catch (Exception var6) {
         }
      } catch (Exception var7) {
      }

      return result;
   }

   public static void addMETrackEntry(Long productId, String type) {
      try {
         JSONObject auditData = FeatureUtil.getFeatureAudit(CommonUtil.getProductId(), "SMARTCARD_AUTHENTICATION");
         Long count = null;
         if (auditData.has(String.valueOf(productId))) {
            JSONObject auditValue = auditData.getJSONObject(String.valueOf(productId));
            if (auditValue.has(type)) {
               count = auditValue.getLong(type);
               auditValue.put(type, count + 1L);
            } else {
               auditValue.put(type, 1L);
            }

            auditData.put(String.valueOf(productId), auditValue);
         } else {
            JSONObject auditCount = new JSONObject();
            auditCount.put(type, 1L);
            auditData.put(String.valueOf(productId), auditCount);
         }

         FeatureUtil.addFeatureAudit(CommonUtil.getProductId(), "SMARTCARD_AUTHENTICATION", auditData);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "error in addMeTrack " + var5.getMessage());
      }
   }

   public static String getSmartCardAuditData() {
      String response = "";

      try {
         JSONObject smartCardAudit = FeatureUtil.getAllFeatureAudit("SMARTCARD_AUTHENTICATION");
         JSONObject featureAudit = new JSONObject();
         if (smartCardAudit.has(CommonUtil.getProductTagName())) {
            JSONObject audit = new JSONObject(smartCardAudit.optString(CommonUtil.getProductTagName(), new JSONObject().toString()));
            Iterator keys = audit.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               if (audit.get(key) instanceof JSONObject && CommonUtil.getProductTagName(Long.parseLong(key)) != null) {
                  if (key.equals(String.valueOf(CommonUtil.getProductId()))) {
                     audit.getJSONObject(key).put("IS_ENABLED", isSmartCardEnabled());
                  }

                  featureAudit.put(CommonUtil.getProductTagName(Long.parseLong(key)), audit.getJSONObject(key));
               }
            }

            if (featureAudit.has(CommonUtil.getProductTagName())) {
               featureAudit.getJSONObject(CommonUtil.getProductTagName()).put("IS_ENABLED", isSmartCardEnabled());
            } else {
               JSONObject auditValue = new JSONObject();
               auditValue.put("IS_ENABLED", isSmartCardEnabled());
               featureAudit.put(CommonUtil.getProductTagName(), auditValue);
            }
         }

         if (smartCardAudit.length() > 0) {
            response = featureAudit.toString();
         } else {
            response = "NA";
         }

         logger.log(Level.SEVERE, "SMARTCARD CONFIG AUDIT: " + featureAudit.toString());
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "", var6.getMessage());
      }

      return response;
   }

   public static void setSmartCardErrorStatus(Long prodId, JSONObject status, JSONObject statusMessage) {
      try {
         statusMessage.put(CommonUtil.getProductDisplayName(prodId), status);
      } catch (JSONException var4) {
         var4.printStackTrace();
      }
   }

   public static boolean getSmartCardErrorStatus(JSONObject status) {
      boolean flag = false;

      try {
         if (status.has("eSTATUS")) {
            ArrayList<String> errorMsgs = new ArrayList<>();
            errorMsgs.add("ads.admin.logon_settings.smartcard_settings.alert_root_certificate_import_failed");
            errorMsgs.add("ads.admin.logon_settings.smartcard_settings.alert_root_certificate_expired");
            flag = errorMsgs.contains(status.optString("eSTATUS", null));
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Error getSmartCardErrorStatus" + var3.getMessage());
      }

      return flag;
   }

   private static void checkFeatureStatus() {
      String smartCardStatus = CommonUtil.getProductParamValue("SMART_CARD_STATUS");
      if (smartCardStatus != null && smartCardStatus.equalsIgnoreCase("true")) {
         FeatureUtil.setProductFeatureStatus("SMARTCARD_AUTHENTICATION", true);
         CommonUtil.removeProductParam(CommonUtil.getProductId(), "SMART_CARD_STATUS");
      }
   }

   public static JSONObject isConfigAlreadyPresent(JSONObject smartCardConfig) {
      JSONObject returnStatus = new JSONObject();

      try {
         String certificateDirectory = System.getProperty("server.dir") + File.separator + certificateBackupLocation;
         String fileName = smartCardConfig.getString("CERTIFICATE_FILE_NAME");
         File file = FileUtils.getFile(new String[]{certificateDirectory, fileName});
         String fileSHA2 = CipherUtil.getSHA2Sum(file);
         String certName = smartCardConfig.getString("CERTIFICATE_NAME");
         String caName = smartCardConfig.getString("CA_DN");
         List<String> duplicateDomains = isConfigAlreadyPresent(certName, caName, fileSHA2, fileName, smartCardConfig);
         if (!duplicateDomains.isEmpty()) {
            returnStatus.put("eSTATUS", StringUtils.join(duplicateDomains, ','));
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Error checkIfDuplicateEntry: " + var9.getMessage());
      }

      return returnStatus;
   }

   public static JSONObject isConfigAlreadyPresent(X509Certificate x509Cert, String licenseFileSHA2Sum, String fileName, JSONObject smartCardConfig) {
      JSONObject returnStatus = new JSONObject();

      try {
         String caName = x509Cert.getSubjectDN().getName();
         LdapName ldapName = new LdapName(caName);
         String certName = ldapName.getRdn(ldapName.size() - 1).getValue().toString();
         List<String> duplicateDomains = isConfigAlreadyPresent(certName, caName, licenseFileSHA2Sum, fileName, smartCardConfig);
         if (!duplicateDomains.isEmpty()) {
            returnStatus.put("eSTATUS", StringUtils.join(duplicateDomains, ','));
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Error checkIfDuplicateEntry: " + var9.getMessage());
      }

      return returnStatus;
   }

   public static ArrayList isConfigAlreadyPresent(String certName, String caName, String licenseFileSHA2sum, String fileName, JSONObject smartCardConfig) throws Exception {
      String certificateDirectory = System.getProperty("server.dir") + File.separator + certificateBackupLocation;
      ArrayList<String> duplicateDomains = new ArrayList<>();
      if (new File(certificateDirectory).exists()) {
         Iterator it = FileUtils.iterateFiles(new File(certificateDirectory), null, false);

         while (it.hasNext()) {
            File file = (File)it.next();
            String fileSHA2 = CipherUtil.getSHA2Sum(file);
            if (fileSHA2.equalsIgnoreCase(licenseFileSHA2sum)) {
               JSONObject linkedDomains = (JSONObject)smartCardConfig.get("LINKED_DOMAINS");
               String ocspServerName = smartCardConfig.has("OCSP_SERVER_NAME") ? smartCardConfig.getString("OCSP_SERVER_NAME") : null;
               Integer ocspServerPort = smartCardConfig.has("OCSP_SERVER_PORT") ? smartCardConfig.getInt("OCSP_SERVER_PORT") : null;
               Criteria criteria = new Criteria(
                  Column.getColumn("ADSSmartCardDetails", "CRETIFICATE_MAPPING_ATTRIBUTE"), smartCardConfig.getString("CRETIFICATE_MAPPING_ATTRIBUTE"), 0
               );
               criteria = criteria.and(
                  new Criteria(Column.getColumn("ADSSmartCardDetails", "AD_MAPPING_ATTRIBUTE"), smartCardConfig.getString("AD_MAPPING_ATTRIBUTE"), 0)
               );
               criteria = criteria.and(new Criteria(Column.getColumn("ADSSmartCardDetails", "CERTIFICATE_FILE_NAME"), fileName, 0));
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

               Iterator itr = linkedDomains.keys();

               while (itr.hasNext()) {
                  List<String> domainName = new ArrayList<>();
                  domainName.add((String)itr.next());
                  Criteria currentCriteria = criteria.and(new Criteria(Column.getColumn("ADSSmartCardVsDomain", "DOMAIN_DNS_NAME"), domainName.toArray(), 8));
                  ArrayList<String> tableList = new ArrayList<>();
                  tableList.add("ADSSmartCardDetails");
                  tableList.add("ADSSmartCardVsDomain");
                  DataObject dobj = CommonUtil.getPersistence().get(tableList, currentCriteria);
                  if (dobj != null && !dobj.isEmpty() && dobj.containsTable("ADSSmartCardDetails") && dobj.containsTable("ADSSmartCardVsDomain")) {
                     duplicateDomains.add(domainName.get(0));
                  }
               }
            }
         }
      }

      return duplicateDomains;
   }

   public static void disableSmartCard() {
      try {
         if (enableDisableSmarCard(Boolean.FALSE)) {
            enableDisableSmartCardConfig(Boolean.FALSE);
         }
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "", (Throwable)var1);
      }
   }

   public static JSONArray getDomainList() {
      JSONArray domainList = new JSONArray();

      try {
         JSONArray domainDetails = ADSDomainHandler.getAllDomainDetails(UserHandler.getLoginId());

         for (int i = 0; i < domainDetails.length(); i++) {
            JSONObject domDetails = domainDetails.getJSONObject(i);
            JSONObject details = new JSONObject();
            details.put("IS_ENABLED", false);
            details.put("ID", domDetails.optString("DOMAIN_NAME", null));
            details.put("DOMAIN_DNS_NAME", domDetails.optString("DOMAIN_DNS_NAME", null));
            String displayName = domDetails.optString("DOMAIN_DISPLAY_NAME", domDetails.optString("DOMAIN_DNS_NAME", null));
            details.put("DISPLAY_NAME", displayName);
            domainList.put(details);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "", (Throwable)var6);
      }

      return domainList;
   }

   static {
      checkFeatureStatus();
      certificateBackupLocation = certificateBackupLocation != null ? certificateBackupLocation : "Backup";
   }
}
