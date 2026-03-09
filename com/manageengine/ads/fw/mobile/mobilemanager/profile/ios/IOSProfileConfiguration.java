package com.manageengine.ads.fw.mobile.mobilemanager.profile.ios;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.DeviceHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.MDMConstants;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.ssl.CertificateUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.File;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

public class IOSProfileConfiguration {
   private static Logger out = Logger.getLogger(IOSProfileConfiguration.class.getName());

   public static JSONObject getMDMConfigDetails(HttpServletRequest request) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         boolean isMDMConfigured = IOSProfileConfigHandler.isMPMConfigured();
         boolean isExternalMDMServer = IOSProfileConfigHandler.isExternalMDMServerConfigured();
         String organizationToken = IOSProfileConfigHandler.getOrganizationToken();
         boolean isExternalRegistered = organizationToken != null ? !organizationToken.equals("") : false;
         JSONObject externalMDMDetails = new JSONObject();
         if ((!isMDMConfigured || !isExternalMDMServer) && !isExternalRegistered) {
            JSONObject accessUrlProps = DeviceHandler.getMDMDSInstance().getAccessUrlProps();
            accessUrlProps.put("ADMIN_NAME", "").put("MAIL_DOMAIN", "");
            String contextPath = accessUrlProps.optString("CONTEXT");
            if (contextPath != null && !contextPath.equals("")) {
               String serverName = accessUrlProps.optString("SERVER_NAME", null);
               serverName = contextPath.startsWith("/") ? serverName + contextPath : serverName + "/" + contextPath;
               accessUrlProps.put("SERVER_NAME", serverName);
            }

            externalMDMDetails.put("CONFIG_DETAILS", accessUrlProps);
         } else {
            externalMDMDetails.put("CONFIG_DETAILS", IOSProfileConfigHandler.getMDMServerConfig());
         }

         externalMDMDetails.put("IS_EXTERNAL_REGISTERED", isExternalRegistered);
         externalMDMDetails.put("IS_EXTERNAL_MDM", IOSProfileConfigHandler.isExternalMDMServerConfigured());
         externalMDMDetails.put("USAGE_DETAILS", DeviceHandler.getExternalMDMUsageCount());
         responseObj.put("EXTERNAL_MDM_DETAILS", externalMDMDetails);
         responseObj.put("IS_MDM_CONFIGURED", isMDMConfigured);
         responseObj.put("IS_APNS_RENEWAL", IOSProfileConfigHandler.isAPNsRenewal());
         responseObj.put("IS_SECURE_CONN", request.isSecure());
         responseObj.put("IS_MAIL_CONFIGURED", MailHandler.isMailConfigured());
         if (request.getParameter("LOAD_USERS") != null) {
            Hashtable<String, Object> searchProps = DeviceHandler.getSearchParams(request);
            JSONObject returnResult = DeviceHandler.getAllUserDetails(searchProps, request);
            Credential cred = AuthUtil.getUserCredential();
            Long loginId = cred != null ? cred.getLoginId() : 1L;
            responseObj.put("USER_DETAILS", returnResult);
            responseObj.put("DOMAIN_DETAILS", DeviceHandler.getDomainDetails(loginId));
         }
      } catch (Exception var11) {
         out.log(Level.WARNING, "Exception in getMDMConfigDetails :" + var11.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var11.getStackTrace()));
      }

      return responseObj;
   }

   public static void configureAPNs(HttpServletRequest request, JSONObject responseObj) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         File csrFile = new File(MDMConstants.MDM_CERTS_DIR, "identity.csr");
         File keyFile = new File(MDMConstants.MDM_CERTS_DIR, "identity.key");
         File caFile = new File(MDMConstants.MDM_CERTS_DIR, "certnew.cer");
         File plistFile = new File(MDMConstants.MDM_CERTS_DIR, "VendorSignedCSR.plist");
         File pemFile = new File(MDMConstants.MDM_CERTS_DIR, "MDM_ Zoho Corporation_Certificate.pem");
         boolean isSecureConn = request.isSecure();
         boolean caCertStatus = true;
         String currentDbStep = IOSProfileConfigHandler.getStepfromDB();
         if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && !ClusterUtil.isFileUpdateAllowed()) {
            responseObj.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
            responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
            return;
         }

         if (isSecureConn && CertificateUtil.getCertificateChainLength() > 1) {
            if (!caFile.exists() || currentDbStep.equals("step0")) {
               if (CertificateUtil.getCertificateChainLength("https://" + request.getServerName() + ":" + request.getLocalPort()) <= 1) {
                  out.log(Level.INFO, "Product restart needed");
                  IOSProfileConfigHandler.putSteptoDB("step0");
                  responseObj.put("wSTATUS", rb.getString("ads.configuration.mdm.pushmanager_settings.server_restart"));
                  responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
                  return;
               }

               JSONObject caStatus = IOSProfileConfigHandler.writeCACertificate();
               if (caStatus.has("eSTATUS")) {
                  responseObj.put("eSTATUS", caStatus.optString("eSTATUS", null));
                  return;
               }

               currentDbStep = "step1";
               IOSProfileConfigHandler.putSteptoDB(currentDbStep);
            }

            if (!csrFile.exists() || currentDbStep.equals("step1")) {
               JSONObject sslSettings = CertificateUtil.getCertificateSubject();
               String hostName = (String)sslSettings.get("CN");
               if (hostName != null && hostName.contains("*")) {
                  IOSProfileConfigHandler.putSteptoDB("step1");
                  responseObj.put("CERT_PROPS", sslSettings);
                  responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
                  responseObj.put("wSTATUS", rb.getString("ads.configuration.mdm.pushmanager_settings.wildcard.tool_tip"));
                  return;
               }

               request.setAttribute("CERT_PROPS", sslSettings);
               generateCSR(request, responseObj);
            }
         }

         if (!isSecureConn) {
            IOSProfileConfigHandler.putSteptoDB("step0");
            if (IOSProfileConfigHandler.verifyServerXML()) {
               responseObj.put("wSTATUS", rb.getString("ads.configuration.mdm.pushmanager_settings.restart_server"));
            } else {
               responseObj.put("eSTATUS", rb.getString("ads.configuration.mdm.pushmanager_settings.no_ssl"));
            }
         } else if (CertificateUtil.getCertificateChainLength() <= 1) {
            IOSProfileConfigHandler.putSteptoDB("step0");
            responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
            responseObj.put("eSTATUS", rb.getString("ads.configuration.mdm.pushmanager_settings.self_signed_cert_error"));
         } else if (!caFile.exists()) {
            IOSProfileConfigHandler.putSteptoDB("step0");
            responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
         } else {
            boolean dbUniqueId = IOSProfileConfigHandler.checkDBForUniqueID();
            String step = new String();
            currentDbStep = IOSProfileConfigHandler.getStepfromDB();
            if (!caFile.exists() || csrFile.exists() && keyFile.exists() && dbUniqueId) {
               if (caFile.exists() && csrFile.exists() && keyFile.exists() && dbUniqueId) {
                  step = "step2";
               }
            } else {
               step = "step1";
               responseObj.put("CERT_PROPS", CertificateUtil.getCertificateSubject());
            }

            if (currentDbStep.equals("step3")) {
               autoSignCSR(request, responseObj);
               IOSProfileConfigHandler.setMailProps(responseObj);
               step = IOSProfileConfigHandler.getStepfromDB();
            } else if (plistFile.exists() || currentDbStep.equals("step4")) {
               step = "step4";
            }

            if (IOSProfileConfigHandler.isAPNsRenewal() && Arrays.asList("step2", "step3", "step4").contains(currentDbStep)) {
               responseObj.put("APNS_PROPS", IOSProfileConfigHandler.getAPNSInfo(request));
            }

            if (pemFile.exists() && currentDbStep.equals("step5")) {
               step = "step5";
               JSONObject apnsInfo = IOSProfileConfigHandler.getAPNSInfo(request);
               if (apnsInfo.length() == 0) {
                  Hashtable apnsDetails = IOSProfileConfigHandler.readAPNsCertInfo(CertificateUtil.readX509Certificate(pemFile));
                  apnsDetails.put("AppleEmail", "-");
                  IOSProfileConfigHandler.addAPNsInfo(apnsDetails);
               }

               apnsInfo = IOSProfileConfigHandler.getAPNSInfo(request);
               responseObj.put("APNS_PROPS", apnsInfo);
            }

            if (isSecureConn && (step.equals("step2") || step.equals("step4") || step.equals("step5")) && currentDbStep.equals("step0")) {
               request.setAttribute("CERT_PROPS", CertificateUtil.getCertificateSubject());
               generateCSR(request, responseObj);
               step = IOSProfileConfigHandler.getStepfromDB();
            }

            IOSProfileConfigHandler.putSteptoDB(step);
         }
      } catch (Exception var18) {
         out.log(Level.WARNING, "Exception in configureAPNs :" + var18.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var18.getStackTrace()));
         responseObj.put("eSTATUS", rb.getString("ads.common.text.unexpected_error"));
         return;
      } finally {
         responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
      }
   }

   public static void registerOrganization(HttpServletRequest request, JSONObject responseObj) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject mdmServerConfig = null;

      try {
         JSONObject orgDetails = new JSONObject(request.getParameter("ORGANIZATION_DETAILS"));
         String organizationToken = IOSProfileConfigHandler.getOrganizationToken();
         JSONObject status = null;
         if (organizationToken != null && !organizationToken.equals("")) {
            orgDetails.put("ORGANIZATION_TOKEN", organizationToken);
            status = IOSProfileConfigHandler.updateOrganization(orgDetails);
         } else {
            status = IOSProfileConfigHandler.registerOrganization(orgDetails);
         }

         String statusMessage = null;
         String statusType = null;
         if (status.has("error")) {
            statusType = "eSTATUS";
            statusMessage = rb.getString((String)status.get("error"));
         } else if (status.has("success")) {
            IOSProfileConfigHandler.setConfigurationType(MDMConstants.MPM_CONFIGURATION_TYPE.EXTERNAL_MPM);
            statusType = "sSTATUS";
            statusMessage = rb.getString((String)status.get("success"));
         }

         if (statusMessage != null && statusType != null) {
            responseObj.put(statusType, statusMessage);
         }
      } catch (Exception var9) {
         responseObj.put("eSTATUS", rb.getString("ads.configuration.mdm.pushmanager_settings.unexpected.error"));
         out.log(Level.WARNING, "Exception in registerOrganization :" + var9.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var9.getStackTrace()));
      }
   }

   public static void generateCSR(HttpServletRequest request, JSONObject responseObj) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         out.log(Level.INFO, "Creating CSR for APNs certificate");
         IOSProfileConfigHandler.putSteptoDB("step1");
         JSONObject sslSettings = (JSONObject)request.getAttribute("CERT_PROPS");
         if (sslSettings == null) {
            sslSettings = new JSONObject();
            sslSettings.put("CN", StrUtil.decodeURIComponent(request.getParameter("COMMON_NAME")));
            sslSettings.put("OU", StrUtil.decodeURIComponent(request.getParameter("OU")));
            sslSettings.put("O", StrUtil.decodeURIComponent(request.getParameter("ORGANIZATION")));
            sslSettings.put("L", StrUtil.decodeURIComponent(request.getParameter("CITY")));
            sslSettings.put("ST", StrUtil.decodeURIComponent(request.getParameter("STATE")));
            sslSettings.put("C", StrUtil.decodeURIComponent(request.getParameter("COUNTRY_CODE")));
         }

         JSONObject jStatus = IOSProfileConfigHandler.createCSR(sslSettings);
         Iterator<?> it = jStatus.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            if (key.equals("error")) {
               responseObj.put("eSTATUS", rb.getString(jStatus.optString(key, null)));
               return;
            }

            IOSProfileConfigHandler.putSteptoDB("step2");
            responseObj.put("sSTATUS", rb.getString(jStatus.optString(key, null)));
            if (IOSProfileConfigHandler.addServerSettings(
               sslSettings.optString("CN", null), Integer.toString(request.getLocalPort()), rb.getString("adssp.admin.general.connection.https").toLowerCase()
            )) {
               autoSignCSR(request, responseObj);
               return;
            }

            responseObj.put("eSTATUS", rb.getString("ads.configuration.mdm.pushmanager_settings.csr_generation.error"));
         }
      } catch (Exception var10) {
         out.log(Level.WARNING, "Exception in generateCSR :" + var10.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var10.getStackTrace()));
         responseObj.put("eSTATUS", rb.getString("ads.configuration.mdm.pushmanager_settings.csr_generation.error"));
      } finally {
         responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
      }
   }

   public static void autoSignCSR(HttpServletRequest request, JSONObject responseObj) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         if (!FeatureUtil.isFeatureConfigured("LOAD_BALANCING") || ClusterUtil.isFileUpdateAllowed()) {
            out.log(Level.INFO, "Auto Signing of CSR by MDM server");
            IOSProfileConfigHandler.convertToDer(MDMConstants.MDM_CERTS_DIR + "identity.csr", MDMConstants.MDM_CERTS_DIR + "customer.der");
            File derFile = new File(MDMConstants.MDM_CERTS_DIR, "customer.der");
            if (derFile.exists()) {
               byte[] csrBytes = IOSProfileConfigHandler.readFile(MDMConstants.MDM_CERTS_DIR + "customer.der");
               StringBuffer csr_bytes = new StringBuffer();

               for (int i = 0; i < csrBytes.length; i++) {
                  csr_bytes.append(AuthUtil.encryptString(Byte.toString(csrBytes[i])));
                  if (i != csrBytes.length - 1) {
                     csr_bytes.append(",");
                  }
               }

               String csr = URLEncoder.encode(AuthUtil.encryptString(Base64.encodeBase64String(csrBytes)));
               JSONObject csrParams = new JSONObject().put("CSR_BYTES", csr_bytes).put("CSR_CONTENT", csr);
               JSONObject jStatus = IOSProfileConfigHandler.autoSignCSR(csrParams);
               Iterator it = jStatus.keys();

               while (it.hasNext()) {
                  String key = (String)it.next();
                  if (key.equals("error")) {
                     IOSProfileConfigHandler.putSteptoDB("step3");
                     IOSProfileConfigHandler.setMailProps(responseObj);
                     responseObj.put("eSTATUS", rb.getString(jStatus.optString(key, null)));
                     return;
                  }

                  IOSProfileConfigHandler.putSteptoDB("step4");
                  if (IOSProfileConfigHandler.isAPNsRenewal()) {
                     responseObj.put("APNS_PROPS", IOSProfileConfigHandler.getAPNSInfo(request));
                  }

                  responseObj.put("sSTATUS", rb.getString(jStatus.optString(key, null)));
               }
            }

            return;
         }

         responseObj.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
         responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
      } catch (Exception var14) {
         out.log(Level.WARNING, "Exception in autoSignCSR :" + var14.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var14.getStackTrace()));
         responseObj.put("eSTATUS", rb.getString("ads.common.text.unexpected_error"));
         return;
      } finally {
         responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
      }
   }

   public static void sendCSRMail(HttpServletRequest request, JSONObject responseObj) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject mailProps = new JSONObject();

      try {
         String toMailId = IOSProfileConfigHandler.getToMailID();
         String fromMailId = request.getParameter("FROM_ID");
         String[] fromMailIds = fromMailId.split(",");
         out.log(Level.INFO, "Mail will be sent to " + toMailId);
         mailProps.put("TO_ADDRESSES", toMailId);
         mailProps.put("CC_ADDRESS", fromMailIds);
         mailProps.put("SUBJECT", "Encode the CSR for MDM");
         mailProps.put("MESSAGE", "Kindly encode the attached CSR and send us the plist file.");
         mailProps.put("ATTACHMENT_TYPE", "FILE");
         mailProps.put("DIRECTORY_PATH", MDMConstants.MDM_CERTS_DIR);
         mailProps.put("FILE_NAME", "identity.csr");
         mailProps.put("FROM_MAIL_ID", fromMailIds[0]);
         MailAction.sendMail(mailProps, rb);
         responseObj.put("sSTATUS", rb.getString("ads.configuration.server_settings.mail_settings.sent_success"));
         IOSProfileConfigHandler.putSteptoDB("step4");
         if (IOSProfileConfigHandler.isAPNsRenewal()) {
            responseObj.put("APNS_PROPS", IOSProfileConfigHandler.getAPNSInfo(request));
         }
      } catch (Exception var10) {
         out.log(Level.WARNING, "Exception in sendMail :" + var10.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var10.getStackTrace()));
         responseObj.put("eSTATUS", var10.getMessage());
      } finally {
         responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
      }
   }

   public static void generateApns(HttpServletRequest request, JSONObject responseObj) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         String currentDbStep = IOSProfileConfigHandler.getStepfromDB();
         if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && !ClusterUtil.isFileUpdateAllowed()) {
            responseObj.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
            responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
            return;
         }

         boolean isApnsRenew = IOSProfileConfigHandler.isAPNsRenewal();
         if (!"step4".equals(currentDbStep) || IOSProfileConfigHandler.isMPMConfigured() && IOSProfileConfigHandler.isInBuiltMDMServer() && !isApnsRenew) {
            throw new RuntimeException("ads.configuration.mdm.pushmanager_settings.file_upload.error_message");
         }

         File caFile = new File(MDMConstants.MDM_CERTS_DIR, "certnew.cer");
         if (!caFile.exists()) {
            responseObj.put("eSTATUS", rb.getString("ads.configuration.mdm.pushmanager_settings.no_https"));
            return;
         }

         out.log(Level.INFO, "APNs Push Certificate (.pem file) is uploading");
         if (!IOSProfileConfigHandler.uploadFile("MDM_ Zoho Corporation_Certificate.pem", request, "apnsCertFile")) {
            responseObj.put("eSTATUS", rb.getString("ads.configuration.mdm.pushmanager_settings.file_upload.error_message"));
            responseObj.put("CURRENT_STEP_MDM", currentDbStep);
            if (isApnsRenew) {
               responseObj.put("APNS_PROPS", IOSProfileConfigHandler.getAPNSInfo(request));
            }

            return;
         }

         if (isApnsRenew
            || IOSProfileConfigHandler.verifyCertificatePrivatekeyMatch(
               MDMConstants.MDM_CERTS_DIR + "identity.key", MDMConstants.MDM_CERTS_DIR + "MDM_ Zoho Corporation_Certificate.pem"
            )) {
            String appleEmailID = request.getParameter("APPLE_EMAIL");
            JSONObject jStatus = IOSProfileConfigHandler.createApns(
               appleEmailID, MDMConstants.MDM_CERTS_DIR + "identity.key", MDMConstants.MDM_CERTS_DIR + "MDM_ Zoho Corporation_Certificate.pem"
            );
            Iterator<?> it = jStatus.keys();

            while (it.hasNext()) {
               String key = (String)it.next();
               if (key.equals("error")) {
                  FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "MDM_ Zoho Corporation_Certificate.pem");
                  responseObj.put("eSTATUS", rb.getString(jStatus.optString(key, null)));
                  if (isApnsRenew) {
                     responseObj.put("APNS_PROPS", IOSProfileConfigHandler.getAPNSInfo(request));
                  }

                  return;
               }

               responseObj.put("sSTATUS", rb.getString(jStatus.optString(key, null)));
               IOSProfileConfigHandler.putSteptoDB("step5");
               if (isApnsRenew) {
                  IOSProfileConfigHandler.setAPNsRenewal(false);
               } else {
                  if (IOSProfileConfigHandler.isExternalMDMServerConfigured()) {
                     IOSProfileConfigHandler.resetExternalMDMData();
                  }

                  IOSProfileConfigHandler.setConfigurationType(MDMConstants.MPM_CONFIGURATION_TYPE.IN_BUILT_MPM);
               }

               responseObj.put("APNS_PROPS", IOSProfileConfigHandler.getAPNSInfo(request));
            }

            return;
         }

         FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "MDM_ Zoho Corporation_Certificate.pem");
         responseObj.put("eSTATUS", rb.getString("ads.configuration.mdm.pushmanager_settings.file_upload.no_certificate_match_private_key"));
         responseObj.put("CURRENT_STEP_MDM", currentDbStep);
      } catch (Exception var13) {
         out.log(Level.WARNING, "Exception in generateApns :" + var13.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var13.getStackTrace()));
         responseObj.put("eSTATUS", rb.getString("ads.configuration.mdm.pushmanager_settings.file_upload.error_message"));
         return;
      } finally {
         responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
      }
   }

   public static void renewAPNs(HttpServletRequest request, JSONObject responseObj) throws Exception {
      try {
         if (!IOSProfileConfigHandler.isMPMConfigured() || !IOSProfileConfigHandler.isInBuiltMDMServer() || IOSProfileConfigHandler.isAPNsRenewal()) {
            throw new RuntimeException("APNS Certificate renewal precheck failed");
         }

         out.log(Level.INFO, "MDM APNS Certificate renew process initiated");
         IOSProfileConfigHandler.setAPNsRenewal(true);
         Long currentTime = System.currentTimeMillis();
         File backupDir = new File(MDMConstants.MDM_CERTS_DIR + currentTime + "_renew");
         if (!backupDir.isDirectory()) {
            backupDir.mkdirs();
         }

         FileUtil.moveFile(MDMConstants.MDM_CERTS_DIR + "PushCert.p12", backupDir + File.separator + "PushCert.p12");
         FileUtil.moveFile(
            MDMConstants.MDM_CERTS_DIR + "MDM_ Zoho Corporation_Certificate.pem", backupDir + File.separator + "MDM_ Zoho Corporation_Certificate.pem"
         );
         File plistFile = new File(MDMConstants.MDM_CERTS_DIR, "VendorSignedCSR.plist");
         if (plistFile.exists()) {
            FileUtil.moveFile(MDMConstants.MDM_CERTS_DIR + "VendorSignedCSR.plist", backupDir + File.separator + "VendorSignedCSR.plist");
         }

         IOSProfileConfigHandler.putSteptoDB("step2");
         autoSignCSR(request, responseObj);
      } catch (Exception var8) {
         out.log(Level.WARNING, "Exception in renewAPNs :" + var8.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var8.getStackTrace()));
         responseObj.put("eSTATUS", I18N.getInstance().getBundle(request).getString("ads.common.text.unexpected_error"));
      } finally {
         responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
      }
   }

   public static void changeToStep(HttpServletRequest request, JSONObject responseObj) throws Exception {
      String toStep = request.getParameter("TO_STEP");

      try {
         out.log(Level.INFO, "Requested change to step " + toStep);
         if ("step1".equals(toStep) && !IOSProfileConfigHandler.isAPNsRenewal()) {
            FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "identity.csr");
            FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "identity.key");
            FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "VendorSignedCSR.plist");
            responseObj.put("CERT_PROPS", CertificateUtil.getCertificateSubject());
         } else if ("step2".equals(toStep)) {
            FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "customer.der");
            FileUtil.deleteFile(MDMConstants.MDM_CERTS_DIR + "VendorSignedCSR.plist");
         }
      } catch (Exception var7) {
         out.log(Level.WARNING, "Exception in changeToStep :" + var7.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var7.getStackTrace()));
         responseObj.put("eSTATUS", I18N.getInstance().getBundle(request).getString("ads.common.text.unexpected_error"));
      } finally {
         IOSProfileConfigHandler.putSteptoDB(toStep);
         responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
      }
   }

   public static void resetProgress(HttpServletRequest request, JSONObject responseObj) throws Exception {
      try {
         if (!IOSProfileConfigHandler.isMPMConfigured()
            || !IOSProfileConfigHandler.isInBuiltMDMServer()
            || !"step5".equals(IOSProfileConfigHandler.getStepfromDB())) {
            throw new RuntimeException("APNS Certificate Reset precheck failed");
         }

         out.log(Level.INFO, "MDM APNs configuration reset operation");
         Long currentTime = System.currentTimeMillis();
         File backupDir = new File(MDMConstants.MDM_CERTS_DIR + currentTime + "_reset");
         if (!backupDir.isDirectory()) {
            backupDir.mkdirs();
         }

         FileUtil.moveFile(MDMConstants.MDM_CERTS_DIR + "certnew.cer", backupDir + File.separator + "certnew.cer");
         FileUtil.moveFile(MDMConstants.MDM_CERTS_DIR + "identity.csr", backupDir + File.separator + "identity.csr");
         FileUtil.moveFile(MDMConstants.MDM_CERTS_DIR + "identity.key", backupDir + File.separator + "identity.key");
         FileUtil.moveFile(MDMConstants.MDM_CERTS_DIR + "VendorSignedCSR.plist", backupDir + File.separator + "VendorSignedCSR.plist");
         FileUtil.moveFile(MDMConstants.MDM_CERTS_DIR + "customer.der", backupDir + File.separator + "customer.der");
         FileUtil.moveFile(
            MDMConstants.MDM_CERTS_DIR + "MDM_ Zoho Corporation_Certificate.pem", backupDir + File.separator + "MDM_ Zoho Corporation_Certificate.pem"
         );
         FileUtil.moveFile(MDMConstants.MDM_CERTS_DIR + "PushCert.p12", backupDir + File.separator + "PushCert.p12");
         FileUtil.moveFile(MDMConstants.MDM_CERTS_DIR + "Enroll.mobileconfig", backupDir + File.separator + "Enroll.mobileconfig");
         FileUtil.moveFile(MDMConstants.MDM_CERTS_DIR + "EnrollUser.mobileconfig", backupDir + File.separator + "EnrollUser.mobileconfig");
         IOSProfileConfigHandler.putSteptoDB("step0");
         IOSProfileConfigHandler.resetApnsConfiguration();
         configureAPNs(request, responseObj);
      } catch (Exception var7) {
         out.log(Level.WARNING, "Exception in resetProgress :" + var7.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var7.getStackTrace()));
         responseObj.put("eSTATUS", I18N.getInstance().getBundle(request).getString("ads.common.text.unexpected_error"));
      } finally {
         responseObj.put("CURRENT_STEP_MDM", IOSProfileConfigHandler.getStepfromDB());
      }
   }
}
