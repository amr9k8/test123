package com.manageengine.ads.fw.mobile.mobilemanager.profile.ios;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.CreatorV2API;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.DeviceHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.IOSOperations;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.MDMConstants;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.ssl.CertificateUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Security;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.x500.X500Principal;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.codec.binary.Base64;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.pkcs.PKCS10CertificationRequest;
import org.bouncycastle.pkcs.PKCS10CertificationRequestBuilder;
import org.bouncycastle.pkcs.jcajce.JcaPKCS10CertificationRequestBuilder;
import org.bouncycastle.util.Store;
import org.jgroups.Address;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import sun.security.x509.X500Name;

public class IOSProfileConfigHandler {
   private static Logger out = Logger.getLogger(IOSProfileConfigHandler.class.getName());

   public static boolean checkSSL(Element root, String st) {
      NodeList nodelist = root.getElementsByTagName(st);

      for (int i = 0; i < nodelist.getLength(); i++) {
         Node node = nodelist.item(i);
         if (node.getNodeType() == 1) {
            Element element = (Element)nodelist.item(i);
            if (element.hasAttribute("SSLEnabled")) {
               String sslVal = element.getAttribute("SSLEnabled");
               if (sslVal.equals("true")) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public static boolean verifyServerXML() {
      boolean result = false;

      try {
         File serverXML = new File("..\\conf\\server.xml");
         Document doc = IOSOperations.parseXmlFile(new FileInputStream(serverXML));
         Element root = doc.getDocumentElement();
         result = checkSSL(root, "Connector");
         out.log(Level.INFO, "verifyServerXML SSL result - " + result);
         return result;
      } catch (Exception var4) {
         out.log(Level.WARNING, Arrays.toString((Object[])var4.getStackTrace()));
         return result;
      }
   }

   public static void setMPMProperties(JSONObject mpmProperties) throws Exception {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMProperties");
            Iterator it = mpmProperties.keys();

            while (it.hasNext()) {
               String key = (String)it.next();
               String val = (String)mpmProperties.get(key);
               row.set(key, val);
            }

            dataObject.updateRow(row);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
         throw var6;
      }
   }

   public static Boolean checkDBForUniqueID() throws Exception {
      try {
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         Iterator<?> it = dObj.getRows("ADSMPMProperties", (Criteria)null);
         return it.hasNext() ? ((Row)it.next()).get("CSR_UNIQUE_ID") != null : false;
      } catch (Exception var2) {
         out.log(Level.WARNING, Arrays.toString((Object[])var2.getStackTrace()));
         return false;
      }
   }

   public static String addUniqueIDtoDB() throws Exception {
      try {
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         Iterator<?> it = dObj.getRows("ADSMPMProperties", (Criteria)null);
         if (!it.hasNext()) {
            String uuid = UUID.randomUUID().toString();
            Row r = new Row("ADSMPMProperties");
            r.set("CSR_UNIQUE_ID", uuid);
            dObj.addRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(dObj);
         }

         return "Success";
      } catch (Exception var4) {
         out.log(Level.WARNING, Arrays.toString((Object[])var4.getStackTrace()));
         return "error";
      }
   }

   public static Boolean addServerSettings(String dnsName, String port, String protocol) throws Exception {
      Boolean status = false;

      try {
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         Iterator<?> it = dObj.getRows("ADSMPMProperties", (Criteria)null);
         if (it.hasNext()) {
            out.log(Level.INFO, "UNIQUEID table was already populated");
            Row r = dObj.getFirstRow("ADSMPMProperties");
            r.set("DNS_NAME", dnsName);
            r.set("PORT", port);
            r.set("PROTOCOL", protocol);
            dObj.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(dObj);
            status = true;
         }

         CommonUtil.getPersistence(new boolean[0]).update(dObj);
         return status;
      } catch (Exception var7) {
         out.log(Level.WARNING, Arrays.toString((Object[])var7.getStackTrace()));
         throw var7;
      }
   }

   public static String getUniqueID() throws Exception {
      try {
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         Iterator<?> it = dObj.getRows("ADSMPMProperties", (Criteria)null);
         if (it.hasNext()) {
            Row r = (Row)it.next();
            return r.get("CSR_UNIQUE_ID").toString();
         } else {
            return null;
         }
      } catch (Exception var4) {
         out.log(Level.WARNING, Arrays.toString((Object[])var4.getStackTrace()));
         return null;
      }
   }

   public static Boolean putSteptoDB(String step) throws Exception {
      try {
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         Iterator<?> it = dObj.getRows("ADSMPMProperties", (Criteria)null);
         if (!it.hasNext()) {
            Row r = new Row("ADSMPMProperties");
            r.set("STEP", step);
            dObj.addRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(dObj);
         } else {
            Row r = dObj.getFirstRow("ADSMPMProperties");
            r.set("STEP", step);
            if (r.get("CSR_UNIQUE_ID") == null) {
               String uuid = UUID.randomUUID().toString();
               r.set("CSR_UNIQUE_ID", uuid);
            }

            dObj.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(dObj);
         }

         return true;
      } catch (Exception var5) {
         out.log(Level.WARNING, Arrays.toString((Object[])var5.getStackTrace()));
         return false;
      }
   }

   public static String getStepfromDB() throws Exception {
      try {
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         Iterator<?> it = dObj.getRows("ADSMPMProperties", (Criteria)null);
         if (it.hasNext()) {
            Row r = (Row)it.next();
            return r.get("STEP").toString();
         } else {
            return null;
         }
      } catch (Exception var4) {
         out.log(Level.WARNING, Arrays.toString((Object[])var4.getStackTrace()));
         throw var4;
      }
   }

   public static String getServerName() throws Exception {
      String hostname = "";

      try {
         InetAddress inetAddress = InetAddress.getLocalHost();
         return inetAddress.getHostName();
      } catch (Exception var2) {
         out.log(Level.WARNING, Arrays.toString((Object[])var2.getStackTrace()));
         throw var2;
      }
   }

   public static JSONObject createCSR(JSONObject sslSettings) throws Exception {
      JSONObject jStatus = new JSONObject();
      if (!checkDBForUniqueID()) {
         if (addUniqueIDtoDB().equals("error")) {
            jStatus.put("error", "ads.configuration.mdm.pushmanager_settings.csr_generation.error_in_DB");
         } else {
            out.log(Level.INFO, "New password for MPM has been created");
         }
      }

      X500Name x500Name = new X500Name(
         sslSettings.optString("CN", null),
         sslSettings.optString("OU", ""),
         sslSettings.optString("O", ""),
         sslSettings.optString("L", ""),
         sslSettings.optString("ST", ""),
         sslSettings.optString("C", "")
      );
      X500Principal subject = new X500Principal(x500Name.getName());
      KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
      keyGen.initialize(2048);
      KeyPair keyPair = keyGen.generateKeyPair();
      PrivateKey privateKey = keyPair.getPrivate();
      PublicKey publicKey = keyPair.getPublic();
      ContentSigner contentSigner = new JcaContentSignerBuilder("SHA1withRSA").build(privateKey);
      PKCS10CertificationRequestBuilder builder = new JcaPKCS10CertificationRequestBuilder(subject, publicKey);
      PKCS10CertificationRequest csr = builder.build(contentSigner);
      JcaPEMWriter pemWriter = new JcaPEMWriter(new FileWriter(new File(MDMConstants.MDM_CERTS_DIR, "identity.csr")));
      pemWriter.writeObject(csr);
      pemWriter.close();
      encodePrivateKey(privateKey, MDMConstants.MDM_CERTS_DIR + "identity.key");
      jStatus.put("success", "ads.configuration.mdm.pushmanager_settings.csr_generation.success");
      return jStatus;
   }

   public static void encodePrivateKey(PrivateKey privateKey, String destPath) throws Exception {
      out.log(Level.INFO, "Encoding private key - identity.key");
      PKCS8EncodedKeySpec pkcs8EncodedKeySpec = new PKCS8EncodedKeySpec(privateKey.getEncoded());
      FileOutputStream fos = null;

      try {
         fos = new FileOutputStream(new File(destPath));
         fos.write(pkcs8EncodedKeySpec.getEncoded());
         fos.close();
      } catch (FileNotFoundException var13) {
         throw var13;
      } catch (IOException var14) {
         throw var14;
      } finally {
         try {
            if (fos != null) {
               fos.close();
            }
         } catch (Exception var12) {
            var12.printStackTrace();
         }
      }
   }

   public static JSONObject createApns(String appleEmailID, String privateKeyPath, String pemFilePath) throws Exception {
      JSONObject jstatus = new JSONObject();

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMProperties");
            String password = (String)row.get("CSR_UNIQUE_ID");
            PrivateKey privateKey = CertificateUtil.readPrivateKey(new File(privateKeyPath));
            X509Certificate x509Cert = CertificateUtil.readX509Certificate(new File(pemFilePath));
            ArrayList<X509Certificate> certList = new ArrayList<>();
            certList.add(x509Cert);
            Long expiryTime = x509Cert.getNotAfter().getTime();
            if (System.currentTimeMillis() > expiryTime) {
               out.log(Level.INFO, "Uploaded expired APNs certificate");
               jstatus.put("error", "ads.configuration.mdm.pushmanager_settings.apns_certificate.expired");
               FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "MDM_ Zoho Corporation_Certificate.pem");
               FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "PushCert.p12");
               return jstatus;
            }

            FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "PushCert.p12");
            CertificateUtil.createPKCS12File(
               x509Cert, certList, privateKey, password, MDMConstants.MDM_CERTS_DIR_REL_PATH + "PushCert.p12", MDMConstants.MDM_CERTIFICATE_DIR
            );
            Hashtable apnsInfo = readAPNsCertInfo(x509Cert);
            String userID = (String)apnsInfo.get("UserID");
            String commonName = (String)apnsInfo.get("CN");
            if (userID != null && commonName != null && !userID.equals("") && !commonName.equals("")) {
               JSONObject apnsDetails = getAPNSInfo(null);
               if (apnsDetails != null && apnsDetails.length() != 0) {
                  boolean isAPNsRenewal = (Boolean)apnsDetails.get("IS_RENEWAL");
                  if (isAPNsRenewal) {
                     String certificateUID = (String)apnsDetails.get("CERTIFICATE_UID");
                     if (!userID.equals(certificateUID)) {
                        jstatus.put("error", "ads.configuration.mdm.pushmanager_settings.file_upload.error_message.certificate.mismatch");
                        FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "MDM_ Zoho Corporation_Certificate.pem");
                        FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "PushCert.p12");
                        return jstatus;
                     }
                  }
               }

               apnsInfo.put("AppleEmail", appleEmailID);
               if (addAPNsInfo(apnsInfo) && template(userID).equals("success")) {
                  jstatus.put("success", "ads.configuration.mdm.pushmanager_settings.file_upload.success_message_final");
               } else {
                  jstatus.put("error", "ads.configuration.mdm.pushmanager_settings.file_upload.error_message.no_template");
               }
            } else {
               jstatus.put("error", "ads.configuration.mdm.pushmanager_settings.file_upload.error_message.file_subj_error");
            }
         }

         if (jstatus.has("success")) {
            updateCertsInCluster(null);
         }
      } catch (Exception var17) {
         out.log(Level.WARNING, " Expection while Creating APNs Certificate :: ", (Throwable)var17);
         jstatus.put("error", "ads.configuration.mdm.pushmanager_settings.file_upload.error_message");
         FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "MDM_ Zoho Corporation_Certificate.pem");
         FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "PushCert.p12");
      }

      return jstatus;
   }

   public static Hashtable readAPNsCertInfo(X509Certificate apnsCert) throws Exception {
      Hashtable apnsInfo = new Hashtable();
      JSONObject apnsCN = CertificateUtil.getCertificateSubject(apnsCert);
      apnsInfo.put("UserID", (String)apnsCN.get("UID"));
      apnsInfo.put("CN", (String)apnsCN.get("CN"));
      apnsInfo.put("CreationDate", apnsCert.getNotBefore().getTime());
      apnsInfo.put("ExpiryDate", apnsCert.getNotAfter().getTime());
      return apnsInfo;
   }

   public static boolean addAPNsInfo(Hashtable apnsInfo) {
      boolean status = false;

      try {
         out.log(Level.INFO, "Adding APNs certificate Info into DB");
         String certUID = (String)apnsInfo.get("UserID");
         String commonName = (String)apnsInfo.get("CN");
         Long creationDate = (Long)apnsInfo.get("CreationDate");
         Long expiryDate = (Long)apnsInfo.get("ExpiryDate");
         String appleEmail = (String)apnsInfo.get("AppleEmail");
         Criteria cri = new Criteria(new Column("ADSMPMAPNsDetails", "CERTIFICATE_UID"), certUID, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMAPNsDetails", cri);
         if (dataObject.isEmpty()) {
            Row row = new Row("ADSMPMAPNsDetails");
            row.set("COMMON_NAME", commonName);
            row.set("CERTIFICATE_UID", certUID);
            row.set("CREATION_DATE", creationDate);
            row.set("EXPIRY_DATE", expiryDate);
            row.set("APPLE_EMAIL", appleEmail);
            dataObject.addRow(row);
            DeleteQuery deleteQuery = new DeleteQueryImpl("ADSMPMAPNsDetails");
            CommonUtil.getPersistenceLite().delete(deleteQuery);
            CommonUtil.getPersistence(new boolean[0]).add(dataObject);
         } else {
            Iterator it = dataObject.getRows("ADSMPMAPNsDetails");
            Row row = (Row)it.next();
            Row updateRow = new Row("ADSMPMAPNsDetails");
            updateRow.set("COMMON_NAME", commonName);
            updateRow.set("CERTIFICATE_UID", row.get("CERTIFICATE_UID"));
            updateRow.set("CREATION_DATE", creationDate);
            updateRow.set("EXPIRY_DATE", expiryDate);
            updateRow.set("APPLE_EMAIL", appleEmail);
            if (isAPNsRenewal()) {
               updateRow.set("IS_RENEWAL", true);
            }

            dataObject.updateRow(updateRow);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         }

         status = true;
      } catch (Exception var12) {
         status = false;
         var12.printStackTrace();
      }

      return status;
   }

   public static String template(String topic) throws Exception {
      out.log(Level.INFO, "Generating Profile file - Enroll.mobileconfig");
      String message = "success";
      BufferedReader br = null;
      BufferedWriter bw = null;
      String line = null;
      String port = null;
      String serverName = null;
      String org = "ZOHO";
      String certpass = null;
      DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
      Iterator<?> it = dObj.getRows("ADSMPMProperties", (Criteria)null);
      if (it.hasNext()) {
         Row r = (Row)it.next();
         certpass = r.get("CSR_UNIQUE_ID").toString();
         port = r.get("PORT").toString();
         serverName = r.get("DNS_NAME").toString();
      }

      String contextPath = getContextPath();
      String S_URL = "https://" + serverName + ":" + port + contextPath + "/MPMFetchTask?USER_NAME";
      String C_URL = "https://" + serverName + ":" + port + contextPath + "/MPMcheckin?USER_NAME";
      String appCatalog_URL = "https://" + serverName + ":" + port + "/m/mAppCatalog?USER_NAME";
      String companyName = "ManageEngine MDM Config";

      try {
         InputStream in = IOSProfileConfigHandler.class
            .getResourceAsStream("/com/manageengine/ads/fw/mobile/mobilemanager/profile/ios/ProfileTemplate.mobileconfig");
         br = new BufferedReader(new InputStreamReader(in));
         String enrollpath = MDMConstants.MDM_CERTS_DIR + "Enroll.mobileconfig";
         UUID uuid1 = UUID.randomUUID();
         UUID uuid2 = UUID.randomUUID();
         UUID uuid3 = UUID.randomUUID();
         UUID uuid4 = UUID.randomUUID();
         InputStream fis = new FileInputStream(new File(MDMConstants.MDM_CERTS_DIR, "PushCert.p12"));
         byte[] csrBytes = new byte[fis.available()];
         fis.read(csrBytes);
         fis.close();
         String csr = Base64.encodeBase64String(csrBytes);
         fis = new FileInputStream(new File(MDMConstants.MDM_CERTS_DIR, "certnew.cer"));
         csrBytes = new byte[fis.available()];
         fis.read(csrBytes);
         fis.close();
         String server_cert = Base64.encodeBase64String(csrBytes);
         bw = new BufferedWriter(new FileWriter(enrollpath));

         while ((line = br.readLine()) != null) {
            if (line.contains("UUID1")) {
               line = line.replace("UUID1", uuid1.toString());
            }

            if (line.contains("UUID2")) {
               line = line.replace("UUID2", uuid2.toString());
            }

            if (line.contains("UUID3")) {
               line = line.replace("UUID3", uuid3.toString());
            }

            if (line.contains("UUID4")) {
               line = line.replace("UUID4", uuid4.toString());
            }

            if (line.contains("SERVER_CHECKIN")) {
               line = line.replace("SERVER_CHECKIN", C_URL);
            }

            if (line.contains("SERVER_SERVER")) {
               line = line.replace("SERVER_SERVER", S_URL);
            }

            if (line.contains("APP_URL")) {
               line = line.replace("APP_URL", appCatalog_URL);
            }

            if (line.contains("TOPIC_A")) {
               line = line.replace("TOPIC_A", topic);
            }

            if (line.contains("ORG_A")) {
               line = line.replace("ORG_A", org);
            }

            if (line.contains("CERT_PASS")) {
               line = line.replace("CERT_PASS", certpass);
            }

            if (line.contains("CERT_A")) {
               line = line.replace("CERT_A", csr);
            }

            if (line.contains("CERT_SERVER")) {
               line = line.replace("CERT_SERVER", server_cert);
            }

            if (line.contains("NAME_A")) {
               line = line.replace("NAME_A", companyName);
            }

            bw.write(line + "\n");
         }

         br.close();
         bw.close();
      } catch (Exception var26) {
         message = "error";
         out.log(Level.WARNING, Arrays.toString((Object[])var26.getStackTrace()));
      }

      return message;
   }

   public static JSONObject getAPNSInfo(HttpServletRequest request) throws Exception {
      JSONObject apnsDetails = new JSONObject();

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMAPNsDetails", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMAPNsDetails");
            apnsDetails.put("COMMON_NAME", row.get("COMMON_NAME"));
            apnsDetails.put("CERTIFICATE_UID", row.get("CERTIFICATE_UID"));
            apnsDetails.put("APPLE_EMAIL", row.get("APPLE_EMAIL"));
            apnsDetails.put("IS_RENEWAL", row.get("IS_RENEWAL"));
            apnsDetails.put("CREATION_DATE", row.get("CREATION_DATE"));
            apnsDetails.put("EXPIRY_DATE", row.get("EXPIRY_DATE"));
            if (request != null) {
               String creationDate = DeviceHandler.getTimeinCustomFormat((Long)row.get("CREATION_DATE"), request);
               String expireDate = DeviceHandler.getTimeinCustomFormat((Long)row.get("EXPIRY_DATE"), request);
               apnsDetails.put("CREATION_DATE", creationDate);
               apnsDetails.put("EXPIRY_DATE", expireDate);
            }
         }

         return apnsDetails;
      } catch (Exception var6) {
         var6.printStackTrace();
         throw var6;
      }
   }

   public static String escapeSpecialChar(String str) {
      if (str == null) {
         return null;
      } else {
         String[] chars = new String[]{"\"", ",", ";"};
         String ret = str;

         for (String s : chars) {
            if (ret.contains(s)) {
               ret = ret.replaceAll(s, "\\\\" + s);
            }
         }

         return ret;
      }
   }

   public static void convertToDer(String inPath, String outPath) throws Exception {
      out.log(Level.INFO, "Converting " + inPath + " to DER encoded format");
      BufferedReader in = new BufferedReader(new FileReader(inPath));
      String line = null;
      StringBuilder sb = new StringBuilder();

      while ((line = in.readLine()) != null) {
         if (!line.contains("BEGIN") && !line.contains("END")) {
            sb.append(line);
            sb.append("\n");
         }
      }

      byte[] derContent = Base64.decodeBase64(sb.toString());
      FileOutputStream fos = null;

      try {
         fos = new FileOutputStream(outPath);
         fos.write(derContent);
         fos.close();
      } catch (FileNotFoundException var16) {
         throw var16;
      } catch (IOException var17) {
         throw var17;
      } finally {
         try {
            if (fos != null) {
               fos.close();
            }
         } catch (Exception var15) {
            var15.printStackTrace();
         }
      }
   }

   public static String getToMailID() {
      try {
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!dObj.isEmpty()) {
            return dObj.getFirstRow("ADSMPMProperties").get("TO_MAIL").toString();
         }
      } catch (Exception var1) {
         out.log(Level.WARNING, Arrays.toString((Object[])var1.getStackTrace()));
      }

      return null;
   }

   public static JSONObject getMDMServerConfig() {
      JSONObject mdmConfig = null;

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMProperties");
            String orgToken = (String)row.get("ORGANIZATION_TOKEN");
            if (orgToken != null && !orgToken.equals("")) {
               mdmConfig = new JSONObject();
               mdmConfig.put("ORGANIZATION_TOKEN", (String)row.get("ORGANIZATION_TOKEN"));
               mdmConfig.put("ADMIN_NAME", (String)row.get("ADMIN_NAME"));
               mdmConfig.put("MAIL_DOMAIN", (String)row.get("MAIL_DOMAIN"));
               mdmConfig.put("PROTOCOL", (String)row.get("PROTOCOL"));
               mdmConfig.put("SERVER_NAME", (String)row.get("DNS_NAME"));
               mdmConfig.put("PORT_NO", (String)row.get("PORT"));
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return mdmConfig;
   }

   public static boolean addOrgDetails(String orgDetails) {
      boolean result = false;

      try {
         out.log(Level.INFO, "Adding organization details to DB");
         JSONObject orgRegistration = new JSONObject(orgDetails);
         String status = orgRegistration.optString("status");
         if (status != null && status.equalsIgnoreCase("SUCCESS")) {
            String orgToken = (String)orgRegistration.get("ORGANIZATION_TOKEN");
            String orgName = (String)orgRegistration.get("ADMIN_NAME");
            String orgMail = (String)orgRegistration.get("ADMIN_MAIL");
            String protocol = (String)orgRegistration.get("SERVER_PROTOCOL");
            String port = (String)orgRegistration.get("SERVER_PORT");
            String serverName = (String)orgRegistration.get("SERVER_NAME");
            Long maxProfilesCount = Long.parseLong(orgRegistration.opt("MAX_PROFILE_COUNT").toString());
            Long usedProfilesCount = Long.parseLong(orgRegistration.opt("USED_PROFILE_COUNT").toString());
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
            if (!dataObject.isEmpty()) {
               Row row = dataObject.getFirstRow("ADSMPMProperties");
               row.set("PROTOCOL", protocol);
               row.set("PORT", port);
               row.set("DNS_NAME", serverName);
               row.set("ORGANIZATION_TOKEN", orgToken);
               row.set("ADMIN_NAME", orgName);
               row.set("MAIL_DOMAIN", orgMail);
               row.set("PROFILES_INSTALLED", usedProfilesCount);
               row.set("MAX_PROFILE_COUNT", maxProfilesCount);
               dataObject.updateRow(row);
               CommonUtil.getPersistence(new boolean[0]).update(dataObject);
               result = true;
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return result;
   }

   public static String getOrganizationToken() {
      String organizationToken = null;

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMProperties");
            organizationToken = (String)row.get("ORGANIZATION_TOKEN");
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return organizationToken;
   }

   public static JSONObject autoSignCSR(JSONObject csrDetails) {
      JSONObject jStatus = new JSONObject();
      boolean showDefaultError = true;

      try {
         out.log(Level.INFO, "Auto signing of CSR is initiated");
         CreatorV2API creatorV2API = new CreatorV2API("MPM_AUTO_CSR_SIGN");
         JSONObject creatorParams = new JSONObject().put("MPMServerData", csrDetails.toString());
         JSONObject response = creatorV2API.addRecord("ADSMPMAutoCSRSign", creatorParams);
         int responseCode = response.getInt("RESPONSE_CODE");
         if (responseCode == 200) {
            String responseStr = (String)response.get("RESPONSE_STR");
            JSONObject creatorResponse = new JSONObject(responseStr);
            String respCode = creatorResponse.optString("code", null);
            if (respCode != null && respCode.equals("3000")) {
               Long recordId = new Long((String)creatorResponse.getJSONObject("data").get("ID"));
               response = creatorV2API.viewRecords("ADSMPMAutoCSRSign_Report", "ID=" + recordId);
               responseCode = response.getInt("RESPONSE_CODE");
               if (responseCode == 200) {
                  responseStr = (String)response.get("RESPONSE_STR");
                  creatorResponse = new JSONObject(responseStr);
                  String mpmServerResStr = creatorResponse.getJSONArray("data").getJSONObject(0).optString("MPMServerResponse", null);
                  JSONObject mpmServerResponse = new JSONObject(mpmServerResStr);
                  String status = (String)mpmServerResponse.opt("status");
                  if (status != null && status.equalsIgnoreCase("success") && mpmServerResponse.has("PLIST_ENCODED")) {
                     out.log(Level.INFO, "Auto CSR Signing Success...");
                     String plistContent = AuthUtil.decryptString((String)mpmServerResponse.get("PLIST_ENCODED"));
                     FileWriter fw = new FileWriter(new File(MDMConstants.MDM_CERTS_DIR, "VendorSignedCSR.plist"));
                     fw.write(plistContent);
                     fw.flush();
                     fw.close();
                     showDefaultError = false;
                     jStatus.put("success", "ads.configuration.mdm.pushmanager_settings.auto_csr_sign.success");
                  } else {
                     out.log(Level.WARNING, "Auto CSR Signing failed...");
                  }
               } else {
                  out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
               }
            } else {
               out.log(Level.WARNING, "Creator form Response Code - " + respCode);
            }
         } else {
            out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
         }

         if (jStatus.has("success") && FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && ClusterUtil.isClusteringActive()) {
            updateCertsInCluster(null);
         }
      } catch (Exception var24) {
         var24.printStackTrace();
      } finally {
         if (showDefaultError) {
            try {
               out.log(Level.INFO, "Error in Auto Signing of CSR by the MDM server");
               jStatus.put("error", "ads.configuration.mdm.pushmanager_settings.auto_csr_sign.error");
            } catch (Exception var23) {
               var23.printStackTrace();
            }
         }
      }

      return jStatus;
   }

   public static void setAPNsRenewal(boolean isRenewal) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMAPNsDetails", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMAPNsDetails");
            row.set("IS_RENEWAL", isRenewal);
            dataObject.updateRow(row);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static boolean isAPNsRenewal() {
      boolean isRenewal = false;

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMAPNsDetails", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMAPNsDetails");
            isRenewal = (Boolean)row.get("IS_RENEWAL");
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return isRenewal;
   }

   public static JSONObject registerOrganization(JSONObject orgDetails) {
      JSONObject status = new JSONObject();
      boolean showDefaultError = true;

      try {
         CreatorV2API creatorV2API = new CreatorV2API("MPM_ORG_REG");
         JSONObject parameters = new JSONObject();
         parameters.put("MailDomain", (String)orgDetails.get("MAIL_DOMAIN"));
         parameters.put("AdminName", (String)orgDetails.get("ADMIN_NAME"));
         parameters.put("ServerProtocol", (String)orgDetails.get("SERVER_PROTOCOL"));
         parameters.put("ServerName", (String)orgDetails.get("SERVER_NAME"));
         parameters.put("ServerPort", (String)orgDetails.get("SERVER_PORT"));
         JSONObject response = creatorV2API.addRecord("ADSMPMOrganizationReg", parameters);
         int responseCode = response.getInt("RESPONSE_CODE");
         if (responseCode == 200) {
            String responseStr = (String)response.get("RESPONSE_STR");
            JSONObject creatorResponse = new JSONObject(responseStr);
            String respCode = creatorResponse.optString("code", null);
            if (respCode != null && respCode.equals("3000")) {
               Long recordId = new Long((String)creatorResponse.getJSONObject("data").get("ID"));
               response = creatorV2API.viewRecords("ADSMPMOrganizationReg_Report", "ID=" + recordId);
               responseCode = response.getInt("RESPONSE_CODE");
               if (responseCode == 200) {
                  responseStr = (String)response.get("RESPONSE_STR");
                  creatorResponse = new JSONObject(responseStr);
                  String mpmServerResStr = creatorResponse.getJSONArray("data").getJSONObject(0).optString("MPMServerResponse", null);
                  if (addOrgDetails(mpmServerResStr)) {
                     showDefaultError = false;
                     status.put("success", "ads.configuration.mdm.pushmanager_settings.mdm_server.registered");
                  } else {
                     out.log(Level.INFO, "Error while adding org details");
                     showDefaultError = true;
                  }
               } else {
                  out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
               }
            } else if (respCode != null && respCode.equals("3002")) {
               out.log(Level.INFO, "Mail domain already configured");
               showDefaultError = false;
               status.put("error", "ads.configuration.mdm.pushmanager_settings.mdm_server.email_registered");
            } else {
               out.log(Level.WARNING, "Creator form Response Code - " + respCode);
            }
         } else {
            out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
         }
      } catch (Exception var20) {
         var20.printStackTrace();
      } finally {
         try {
            if (showDefaultError) {
               status.put("error", "ads.configuration.mdm.pushmanager_settings.mdm_server.unregistered");
            }
         } catch (Exception var19) {
            var19.printStackTrace();
         }
      }

      return status;
   }

   public static JSONObject updateOrganization(JSONObject orgDetails) {
      JSONObject status = new JSONObject();
      boolean showDefaultError = true;

      try {
         CreatorV2API creatorV2API = new CreatorV2API("MPM_ORG_REG");
         JSONObject parameters = new JSONObject();
         parameters.put("AdminName", (String)orgDetails.get("ADMIN_NAME"));
         parameters.put("ServerProtocol", (String)orgDetails.get("SERVER_PROTOCOL"));
         parameters.put("ServerName", (String)orgDetails.get("SERVER_NAME"));
         parameters.put("ServerPort", (String)orgDetails.get("SERVER_PORT"));
         parameters.put("OrganizationToken", (String)orgDetails.get("ORGANIZATION_TOKEN"));
         parameters.put("isActive", "true");
         String criteria = "MailDomain==\"" + (String)orgDetails.get("MAIL_DOMAIN") + "\" && ";
         criteria = criteria + "OrganizationToken==\"" + (String)orgDetails.get("ORGANIZATION_TOKEN") + "\"";
         JSONObject response = creatorV2API.updateRecord("ADSMPMOrganizationReg_Report", parameters, criteria);
         int responseCode = response.getInt("RESPONSE_CODE");
         if (responseCode == 200) {
            String responseStr = (String)response.get("RESPONSE_STR");
            JSONObject creatorResponse = new JSONObject(responseStr);
            String respCode = creatorResponse.optString("code", null);
            if (respCode != null && respCode.equals("3000")) {
               response = creatorV2API.viewRecords("ADSMPMOrganizationReg_Report", criteria);
               responseCode = response.getInt("RESPONSE_CODE");
               if (responseCode == 200) {
                  responseStr = (String)response.get("RESPONSE_STR");
                  creatorResponse = new JSONObject(responseStr);
                  String mpmServerResStr = creatorResponse.getJSONArray("data").getJSONObject(0).optString("MPMServerResponse", null);
                  if (addOrgDetails(mpmServerResStr)) {
                     showDefaultError = false;
                     status.put("success", "ads.configuration.mdm.pushmanager_settings.mdm_server.update_success");
                  } else {
                     out.log(Level.WARNING, "Error in adding server details - addOrgDetails");
                     showDefaultError = true;
                  }
               } else {
                  out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
               }
            } else {
               showDefaultError = true;
               out.log(Level.WARNING, "Creator form Response Code - " + respCode);
            }
         } else {
            out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
         }
      } catch (Exception var20) {
         var20.printStackTrace();
      } finally {
         try {
            if (showDefaultError) {
               out.log(Level.INFO, "Error while updating org details");
               status.put("error", "ads.configuration.mdm.pushmanager_settings.mdm_server.update_failure");
            }
         } catch (Exception var19) {
            var19.printStackTrace();
         }
      }

      return status;
   }

   public static void removeOrganization(String orgToken) {
      new JSONObject();
      boolean showDefaultError = true;

      try {
         CreatorV2API creatorV2API = new CreatorV2API("MPM_ORG_REG");
         JSONObject parameters = new JSONObject();
         parameters.put("isActive", "false");
         String criteria = "OrganizationToken==\"" + orgToken + "\"";
         JSONObject response = creatorV2API.updateRecord("ADSMPMOrganizationReg_Report", parameters, criteria);
         int responseCode = response.getInt("RESPONSE_CODE");
         if (responseCode == 200) {
            String responseStr = (String)response.get("RESPONSE_STR");
            JSONObject creatorResponse = new JSONObject(responseStr);
            String respCode = creatorResponse.optString("code", null);
            if (respCode != null && respCode.equals("3000")) {
               out.log(Level.INFO, "Organization removed successfully");
            } else {
               out.log(Level.WARNING, "Creator form Response code - " + respCode);
            }
         } else {
            out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   public static void setConfigurationType(MDMConstants.MPM_CONFIGURATION_TYPE configType) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMProperties");
            row.set("CONFIGURATION_TYPE", configType.toString());
            dataObject.updateRow(row);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static MDMConstants.MPM_CONFIGURATION_TYPE getConfigurationType() {
      MDMConstants.MPM_CONFIGURATION_TYPE configType = null;

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMProperties");
            String config = (String)row.get("CONFIGURATION_TYPE");
            if (config != null && !config.equals("")) {
               configType = MDMConstants.MPM_CONFIGURATION_TYPE.valueOf(config);
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return configType;
   }

   public static void resetApnsConfiguration() {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMProperties");
            row.set("CONFIGURATION_TYPE", null);
            dataObject.updateRow(row);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         }

         DeleteQuery deleteQuery = new DeleteQueryImpl("ADSMPMAPNsDetails");
         CommonUtil.getPersistenceLite().delete(deleteQuery);
         deleteQuery = new DeleteQueryImpl("ADSMPMNotifiedUsers");
         CommonUtil.getPersistenceLite().delete(deleteQuery);
         deleteQuery = new DeleteQueryImpl("ADSMPMEnrolledDevices");
         CommonUtil.getPersistenceLite().delete(deleteQuery);
         deleteQuery = new DeleteQueryImpl("ADSMPMDeviceVsApp");
         CommonUtil.getPersistenceLite().delete(deleteQuery);
         DeviceHandler.getMDMDSInstance().disableMDMSchedulers();
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static boolean isMPMConfigured() {
      return getConfigurationType() != null;
   }

   public static boolean isExternalMDMServerConfigured() {
      return getConfigurationType() == MDMConstants.MPM_CONFIGURATION_TYPE.EXTERNAL_MPM;
   }

   public static boolean isInBuiltMDMServer() {
      return getConfigurationType() == MDMConstants.MPM_CONFIGURATION_TYPE.IN_BUILT_MPM;
   }

   public static String getMDMSuffix() {
      String suffix = "";
      if (isExternalMDMServerConfigured()) {
         suffix = "ExternalMDM";
      }

      return suffix;
   }

   public static byte[] readFile(String filePath) {
      byte[] fileBytes = null;

      try {
         InputStream fis = new FileInputStream(filePath);
         fileBytes = new byte[fis.available()];
         fis.read(fileBytes);
         fis.close();
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return fileBytes;
   }

   public static void resetExternalMDMData() {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("ADSMPMNotifiedUsers");
         CommonUtil.getPersistenceLite().delete(deleteQuery);
         deleteQuery = new DeleteQueryImpl("ADSMPMEnrolledDevices");
         CommonUtil.getPersistenceLite().delete(deleteQuery);
         deleteQuery = new DeleteQueryImpl("ADSMPMDeviceVsApp");
         CommonUtil.getPersistenceLite().delete(deleteQuery);
         removeOrganization(getOrganizationToken());
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }

   public static String getHostName() {
      String hostName = null;

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMProperties");
            hostName = (String)row.get("DNS_NAME");
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return hostName;
   }

   public static JSONObject writeCACertificate() {
      JSONObject status = new JSONObject();

      try {
         out.log(Level.INFO, "Writing CA certificate to certnew.cer");
         File path = new File(MDMConstants.MDM_CERTS_DIR);
         File file = new File(MDMConstants.MDM_CERTS_DIR, "certnew.cer");
         X509Certificate rootCertificate = CertificateUtil.getCACertificate();
         if (rootCertificate == null) {
            out.log(Level.INFO, "No Root Certificate");
            status.put("eSTATUS", "No Root Certificate");
            return status;
         }

         if (!path.isDirectory()) {
            path.mkdirs();
         }

         file.createNewFile();
         FileOutputStream fos = null;

         try {
            fos = new FileOutputStream(file.getAbsoluteFile());
            fos.write(rootCertificate.getEncoded());
            fos.close();
         } catch (FileNotFoundException var15) {
            throw var15;
         } catch (IOException var16) {
            throw var16;
         } finally {
            try {
               if (fos != null) {
                  fos.close();
               }
            } catch (Exception var14) {
               var14.printStackTrace();
            }
         }

         status.put("sSTATUS", "success");
         if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && ClusterUtil.isClusteringActive()) {
            updateCertsInCluster(null);
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      return status;
   }

   public static boolean isAPNsExpired() {
      boolean isPushCertExpired = false;

      try {
         if (!isExternalMDMServerConfigured()) {
            DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMAPNsDetails", (Criteria)null);
            if (!dObj.isEmpty()) {
               Row r = dObj.getFirstRow("ADSMPMAPNsDetails");
               Long expireTime = (Long)r.get("EXPIRY_DATE");
               Long currentTime = System.currentTimeMillis();
               if (currentTime > expireTime) {
                  isPushCertExpired = true;
               }
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return isPushCertExpired;
   }

   public static boolean verifyCertificatePrivatekeyMatch(String privateKeyPath, String certPath) {
      boolean isCertMatchesPrivatekey = false;

      try {
         PrivateKey privateKey = CertificateUtil.readPrivateKey(new File(privateKeyPath));
         PublicKey publicKey = CertificateUtil.readX509Certificate(new File(certPath)).getPublicKey();
         isCertMatchesPrivatekey = CertificateUtil.verifyKeyPair(privateKey, publicKey);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      out.log(Level.INFO, "isCertMatchesPrivatekey: " + isCertMatchesPrivatekey);
      return isCertMatchesPrivatekey;
   }

   public static byte[] signMobileConfig(byte[] mobileConfig) {
      try {
         Certificate serverCertificate = CertificateUtil.getPrimaryCertificate();
         List<Certificate> certChain = Arrays.asList(CertificateUtil.getCertificateChain());
         Store certificateChain = new JcaCertStore(certChain);
         PrivateKey inKey = CertificateUtil.getPrivateKey();
         ContentSigner sha1Signer = new JcaContentSignerBuilder("SHA1withRSA").setProvider("BC").build(inKey);
         CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
         JcaDigestCalculatorProviderBuilder digestProviderBuilder = new JcaDigestCalculatorProviderBuilder().setProvider("BC");
         JcaSignerInfoGeneratorBuilder generatotBuilder = new JcaSignerInfoGeneratorBuilder(digestProviderBuilder.build());
         generator.addSignerInfoGenerator(generatotBuilder.build(sha1Signer, new X509CertificateHolder(serverCertificate.getEncoded())));
         generator.addCertificates(certificateChain);
         CMSProcessableByteArray bytes = new CMSProcessableByteArray(mobileConfig);
         CMSSignedData signedData = generator.generate(bytes, true);
         mobileConfig = signedData.getEncoded();
         out.log(Level.INFO, "signMobileConfig - Success");
      } catch (Exception var11) {
         var11.printStackTrace();
         out.log(Level.INFO, "signMobileConfig - Failed  - returning Unsigned Profile");
      }

      return mobileConfig;
   }

   public static String getContextPath() throws Exception {
      String contextPath = CommonUtil.getContextPath();
      if (contextPath != null && !contextPath.equals("")) {
         contextPath = contextPath.startsWith("/") ? contextPath : "/" + contextPath;
      }

      return contextPath;
   }

   public static void updateCertsInCluster(List<Address> addresses) {
      FileInputStream fis = null;

      try {
         HashMap<String, byte[]> files = new HashMap<>();
         File certDir = new File(MDMConstants.MDM_CERTS_DIR);
         File[] certs = certDir.listFiles();

         for (int i = 0; i < certs.length; i++) {
            if (!certs[i].isDirectory()) {
               fis = new FileInputStream(certs[i]);
               byte[] bytes = new byte[fis.available()];
               int len = fis.read(bytes);
               if (len > 0) {
                  files.put(MDMConstants.MDM_CERTS_DIR_REL_PATH.replaceFirst("..", "") + certs[i].getName(), bytes);
               }
            }
         }

         HashMap<String, Object> data = new HashMap<>();
         data.put("OPERATION", "UPDATE_FILES");
         data.put("FILES", files);
         ClusterManager.getInstance().sendMessage(data, addresses, -1L);
      } catch (Exception var11) {
         out.log(Level.INFO, "Error in updateCertsInCluster", var11.getMessage());
      } finally {
         CommonUtil.closeSilently(new AutoCloseable[]{fis});
      }
   }

   public static boolean uploadFile(String fileName, HttpServletRequest request, String requestFileName) {
      try {
         JSONObject fileResponse = FileUtil.getFileFromRequest(request, requestFileName);
         File formFile = (File)fileResponse.get("FILE");
         File saveDir = new File(MDMConstants.MDM_CERTS_DIR);
         if (!saveDir.exists()) {
            saveDir.mkdirs();
         }

         storeFile(fileName, formFile);
         return true;
      } catch (Exception var6) {
         var6.printStackTrace();
         return false;
      }
   }

   public static String storeFile(String fileName, File formFile) throws Exception {
      FileOutputStream fout = null;
      File saveFile = null;

      String var7;
      try {
         InputStream fileInput = new FileInputStream(formFile);
         byte[] file = new byte[fileInput.available()];
         fileInput.read(file);
         File saveDir = new File(MDMConstants.MDM_CERTS_DIR);
         if (!saveDir.exists()) {
            saveDir.mkdirs();
         }

         saveFile = new File(MDMConstants.MDM_CERTS_DIR + File.separator + fileName);
         fout = new FileOutputStream(saveFile);
         fout.write(file);
         fout.close();
         var7 = saveFile.getAbsolutePath();
      } catch (FileNotFoundException var17) {
         throw var17;
      } catch (IOException var18) {
         throw var18;
      } finally {
         try {
            if (fout != null) {
               fout.close();
            }
         } catch (Exception var16) {
            var16.printStackTrace();
         }
      }

      return var7;
   }

   public static void setMailProps(JSONObject response) throws Exception {
      JSONObject mailSettings = MailHandler.getMailSettings();
      JSONObject mailProps = new JSONObject();
      if (mailSettings.has("SERVER_NAME")) {
         mailProps.put("ADMIN_MAIL_ID", mailSettings.optString("ADMIN_MAIL_ID", null));
         mailProps.put("IS_MAIL_CONFIGURED", true);
      } else {
         mailProps.put("IS_MAIL_CONFIGURED", false);
      }

      response.put("MAIL_PROPS", mailProps);
   }

   static {
      Security.addProvider(new BouncyCastleProvider());
   }
}
