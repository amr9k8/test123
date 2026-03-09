package com.manageengine.adssp.server.mfa.authenticators;

import com.manageengine.ads.fw.authentication.smartcard.SmartCardHandler;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.security.CipherUtil;
import com.manageengine.ads.fw.ssl.SSLHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.SmartCardConfigHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.Hashtable;
import java.util.Locale;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import javax.xml.bind.DatatypeConverter;
import org.json.JSONObject;

public class SmartCardAuthenticator implements MultiFactAuthenticatorInterface {
   static Logger logger = Logger.getLogger(SmartCardAuthenticator.class.getName());

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      this.getSmartCardConfig(requestObject, responseObject, policyId);
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      Long authId = requestObject.optLong("AUTHENTICATOR_ID");
      JSONObject result = this.addSmartCardConfig(requestObject, authId, policyId);
      if (result.has("eSTATUS")) {
         throw new Exception((String)result.get("eSTATUS"));
      } else {
         return true;
      }
   }

   @Override
   public void removeConfiguration(Long configId, Long authId) throws Exception {
      SmartCardConfigHandler.deleteSmartCardDetails(configId);
      DBUtil.delete("ADSSmartCardDetails", "SMARTCARD_ID", configId, 0);
      DBUtil.delete("SSPSmartCardVsPolicy", new String[]{"SMARTCARD_ID"}, new Long[]{configId}, new int[]{0}, new boolean[]{true});
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      return "TRUE";
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeID, JSONObject disEnrollData) throws Exception {
   }

   @Override
   public void doEnrollmentAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      Long captchaBitValueForSC = MFAUtil.getDefaultCaptchaBitValues().getLong("SMARTCARD_AUTHENTICATOR");
      Boolean isGina = session.getAttribute("IS_GINA") != null ? (Boolean)session.getAttribute("IS_GINA") : false;
      JSONObject signatureData = new JSONObject();
      if (isGina && !requestObject.optString("smartcardCertificate").isEmpty() && !requestObject.optString("signature").isEmpty()) {
         try {
            byte[] encodedCertBytes = Base64.getDecoder().decode(requestObject.optString("smartcardCertificate"));
            X509Certificate[] inputCertificate = new X509Certificate[]{
               (X509Certificate)CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(encodedCertBytes))
            };
            mfaProps.put("CLIENT_AUTH_CERT", inputCertificate);
            signatureData.put("signature", requestObject.optString("signature"));
            signatureData.put("X-Request-Date", requestObject.optString("X-Request-Date"));
         } catch (Exception var11) {
            logger.log(Level.SEVERE, "SmartCardAuthenticator::doAuthenticate() : " + var11.getMessage(), (Throwable)var11);
            responseObject.put("eSTATUS", "adssp.sca.login.failed.alert");
            MFAAudit.addMFAAccessAuthenticatorAudit(
               MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID, "adssp.domain_user.enrollment.smart_card.heading", 3, "adssp.sca.login.failed.alert"
            );
         }
      }

      if (mfaProps.opt("CLIENT_AUTH_CERT") != null && (!isGina || !signatureData.isEmpty())) {
         if (!isGina || (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForSC) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            Hashtable hash = this.authorizeUsingCertificates(
               enrollmentToken.getPolicyId(),
               enrollmentToken.getObjectGUID(),
               enrollmentToken.getLoginName(),
               enrollmentToken.getDomainName(),
               (X509Certificate[])mfaProps.opt("CLIENT_AUTH_CERT"),
               signatureData
            );
            if ((Boolean)hash.get("IS_AUTHORIZED")) {
               mfaProps.put("CURRENT_STATE", "");
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID, "adssp.domain_user.enrollment.smart_card.heading", 1, "adssp.common.text.success"
               );
               throw new ADSSPException("VERIFICATION_SUCCESS");
            }

            responseObject.put("eSTATUS", hash.get("ErrorMessage"));
            MFAAudit.addMFAAccessAuthenticatorAudit(
               MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID, "adssp.domain_user.enrollment.smart_card.heading", 6, hash.get("ErrorMessage").toString()
            );
            if (!isGina) {
               throw new ADSSPException("CHOOSE_VERIFY");
            }
         }
      } else {
         if (!isGina) {
            responseObject.put("eSTATUS", "adssp.sca.login.failed.alert");
            MFAAudit.addMFAAccessAuthenticatorAudit(
               MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID, "adssp.domain_user.enrollment.smart_card.heading", 3, "adssp.sca.login.failed.alert"
            );
            throw new ADSSPException("CHOOSE_VERIFY");
         }

         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
      }

      if (isGina) {
         responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForSC) == 0L);
      }
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      responseObject.put(
         "ENROLLED_TIME",
         EnrollmentHandler.getFormattedEnrolledTime(
            enrollmentToken.getLoginId(),
            (Locale)requestObject.get("LOCALE"),
            EnrollmentHandler.getEnrolledTime(enrollmentToken.getLoginId(), MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID)
         )
      );
   }

   public JSONObject addSmartCardConfig(JSONObject requestObject, Long authId, Long policyId) throws Exception {
      new JSONObject();
      File certFile = null;
      String certFileName = null;
      String licenseFileMD5Sum = null;
      byte[] licenseFileContents = null;

      try {
         new JSONObject();
         JSONObject certDetails = requestObject.optJSONObject("SMART_CARD_CERT");
         if (certDetails.has("CERTIFICATE_FILE")) {
            licenseFileContents = org.apache.commons.codec.binary.Base64.decodeBase64(certDetails.optString("CERTIFICATE_FILE", null).getBytes());
            certFileName = certDetails.optString("CERTIFICATE_NAME", null);
            licenseFileMD5Sum = CipherUtil.getSHA2Sum(new ByteArrayInputStream(licenseFileContents));
         } else {
            certFile = (File)certDetails.opt("FILE");
            certFileName = certDetails.optString("FILE_NAME");
            licenseFileContents = Files.readAllBytes(certFile.toPath());
            licenseFileMD5Sum = CipherUtil.getSHA2Sum(certFile);
         }

         String config = requestObject.optString("SMARTCARD_CONFIG", null);
         JSONObject e = new JSONObject(config);
         return SmartCardConfigHandler.addNewSmartCard(licenseFileContents, licenseFileMD5Sum, certFileName, e, policyId, authId);
      } catch (Exception var12) {
         throw new Exception("ads.admin.logon_settings.smartcard_settings.failed_to_add_smartcard");
      }
   }

   public String getSmartCardConfig(JSONObject requestObject, JSONObject responseObject, Long policyId) {
      try {
         JSONObject smartCardDetails = new JSONObject();
         boolean isSmartCardEnabled = SmartCardConfigHandler.isAnySmartCardConfigEnabled();
         smartCardDetails.put("IS_ENABLED", isSmartCardEnabled);
         smartCardDetails.put("IS_SSL_ENABLED", SSLHandler.isSSLEnabled());
         smartCardDetails.put("IS_CLUSTERING_ENABLED", ClusterUtil.isClusteringEnabled());
         smartCardDetails.put("SMARTCARD_LIST", SmartCardConfigHandler.getSmartCardDetails(policyId, true));
         smartCardDetails.put(
            "SMARTCARD_LIST_COUNT", smartCardDetails.optJSONArray("SMARTCARD_LIST") != null ? smartCardDetails.optJSONArray("SMARTCARD_LIST").length() : 0
         );
         responseObject.put("SMARTCARD_DETAILS", smartCardDetails);
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      return null;
   }

   private Hashtable<String, Object> authorizeUsingCertificates(
      Long policyID, String loggedUserObjectGUID, String loginName, String domainName, X509Certificate[] certArray, JSONObject signatureData
   ) {
      ArrayList<Hashtable> smartCardHashList = SmartCardConfigHandler.getEnabledSmartCardList(policyID);
      Properties userProps = getUserDetailsAndCertificate(loginName, domainName);
      Hashtable<String, Object> hash = new Hashtable<>();
      String errorMessage = "ads.login.smartcard_authentication_error.unable_to_authorize_using_smart_card_certificates";
      Boolean isCAMatched = Boolean.FALSE;

      for (Hashtable smartCardHash : smartCardHashList) {
         String caName = (String)smartCardHash.get("CA_DN");
         String ocspServerName = (String)smartCardHash.get("OCSP_SERVER_NAME");
         Integer ocspServerPort = (Integer)smartCardHash.get("OCSP_SERVER_PORT");
         if (!isCAMatched) {
            for (X509Certificate inputCertificate : certArray) {
               if (!caName.equals(inputCertificate.getIssuerDN().getName()) && !isCAMatched) {
                  errorMessage = "ads.login.smartcard_authentication_error.certificate_issuer_is_not_authorized";
                  break;
               }

               isCAMatched = Boolean.TRUE;
               if (!userProps.isEmpty() && loggedUserObjectGUID.equals(userProps.get("objectGUID"))) {
                  String userDN = (String)userProps.get("distinguishedName");
                  if (userDN != null && !userDN.equalsIgnoreCase("-")) {
                     Hashtable userHash;
                     if (signatureData.isEmpty()) {
                        userHash = authenticateSmartcardWithAD(userProps, inputCertificate, domainName);
                     } else {
                        userHash = authenticateSmartcardWithAD(userProps, inputCertificate, domainName, signatureData);
                     }

                     if (userHash.containsKey("IS_AUTHORIZED") && (Boolean)userHash.get("IS_AUTHORIZED")) {
                        if ("-".equals(ocspServerName) || ocspServerPort == null || ocspServerPort == 0) {
                           hash.put("IS_AUTHORIZED", Boolean.TRUE);
                           hash.put("LOGIN_NAME", loginName);
                           hash.put("DOMAIN_NAME", (String)userHash.get("DOMAIN_NAME"));
                           hash.put("DOMAIN_DNS_NAME", (String)userHash.get("DOMAIN_DNS_NAME"));
                           hash.put("DOMAIN_FLAT_NAME", (String)userHash.get("DOMAIN_FLAT_NAME"));
                           return hash;
                        }

                        try {
                           String ocspMessage = SmartCardHandler.ocspValidate(inputCertificate, ocspServerName, ocspServerPort);
                           if (ocspMessage.equals("SUCCESS")) {
                              hash.put("IS_AUTHORIZED", Boolean.TRUE);
                              hash.put("LOGIN_NAME", loginName);
                              hash.put("DOMAIN_NAME", (String)userHash.get("DOMAIN_NAME"));
                              hash.put("DOMAIN_DNS_NAME", (String)userHash.get("DOMAIN_DNS_NAME"));
                              hash.put("DOMAIN_FLAT_NAME", (String)userHash.get("DOMAIN_FLAT_NAME"));
                              return hash;
                           }

                           errorMessage = "ads.login.smartcard_authentication_error.certificate_is_in_revocation_list";
                        } catch (Exception var24) {
                           errorMessage = "ads.login.smartcard_authentication_error.unable_to_bind_with_ocsp_server";
                           logger.log(
                              Level.SEVERE,
                              "SmartCardAuthenticator :: authorizeUsingCertificates : Exception in OCSP Check : " + var24.getMessage(),
                              (Throwable)var24
                           );
                        }
                     } else if (userHash.containsKey("IS_AUTHORIZED") && !(Boolean)userHash.get("IS_AUTHORIZED")) {
                        errorMessage = (String)userHash.get("ErrorMessage");
                     } else {
                        errorMessage = "ads.login.smartcard_authentication_error.unable_to_authorize_using_smart_card_certificates";
                     }
                  } else {
                     errorMessage = "ads.login.smartcard_authentication_error.unable_to_authorize_using_smart_card_certificates";
                  }
               } else {
                  errorMessage = "ads.login.smartcard_authentication_error.user_certificate_does_not_matches";
               }
            }
         }
      }

      hash.put("IS_AUTHORIZED", Boolean.FALSE);
      hash.put("ErrorMessage", errorMessage);
      return hash;
   }

   public static Properties getUserDetailsAndCertificate(String mappingValue, String domainName) {
      Properties ret = new Properties();

      try {
         String[] props = new String[]{"distinguishedName", "userCertificate", "objectGUID"};
         ArrayList attributeList = new ArrayList();

         for (int i = 0; i < props.length; i++) {
            attributeList.add(props[i]);
         }

         String searchString = "(&(objectClass=user)(objectCategory=person)(samAccountName=" + StringUtil.ldapEscape(mappingValue) + "))";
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
      } catch (Exception var12) {
         logger.log(Level.INFO, "", (Throwable)var12);
      }

      return ret;
   }

   private static String getCertificateAttrValue(X509Certificate inputCertificate, String certAttribute) {
      String attValue = null;

      try {
         if (certAttribute.startsWith("SAN")) {
            attValue = SmartCardHandler.getSANValue(inputCertificate.getSubjectAlternativeNames(), certAttribute);
         } else if (certAttribute.equalsIgnoreCase("CommonName") || certAttribute.equalsIgnoreCase("Subject")) {
            String cert = inputCertificate.getSubjectX500Principal().toString();
            int index = cert.indexOf("CN=");
            if (index != -1) {
               cert = cert.substring(index);
               index = cert.indexOf(",");
               attValue = cert.substring(3, index);
            }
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
         var6.printStackTrace();
      }

      return attValue;
   }

   public static Hashtable<String, Object> authenticateSmartcardWithAD(Properties userProp, X509Certificate inputCertificate, String domainName) {
      Hashtable<String, Object> hash = new Hashtable<>();

      try {
         Boolean userHasCertificate = Boolean.FALSE;
         ArrayList certsList = (ArrayList)userProp.get("userCertificate");

         for (int counter = 0; counter < certsList.size(); counter++) {
            String certs = (String)certsList.get(counter);
            userHasCertificate = Boolean.TRUE;

            try {
               X509Certificate userADCert = (X509Certificate)CertificateFactory.getInstance("X.509")
                  .generateCertificate(new ByteArrayInputStream(SmartCardHandler.hexStringToByteArray(certs)));
               if (inputCertificate.equals(userADCert)) {
                  JSONObject domainJSON = ADSDomainHandler.getDomainDetails(domainName);
                  hash.put("IS_AUTHORIZED", Boolean.TRUE);
                  hash.put("DOMAIN_NAME", domainJSON.get("DOMAIN_NAME"));
                  hash.put("DOMAIN_DNS_NAME", domainJSON.get("DOMAIN_DNS_NAME"));
                  hash.put("DOMAIN_FLAT_NAME", domainJSON.get("DOMAIN_FLAT_NAME"));
                  hash.put("USER_AD_CERT", userADCert);
                  return hash;
               }

               hash.put("IS_AUTHORIZED", Boolean.FALSE);
               hash.put("ErrorMessage", "ads.login.smartcard_authentication_error.user_certificate_does_not_matches");
            } catch (Exception var10) {
               logger.log(Level.INFO, "SmartCardAuthenticator :: authenticateSmartcardWithAD : " + var10.getMessage(), (Throwable)var10);
               hash.put("IS_AUTHORIZED", Boolean.FALSE);
               hash.put("ErrorMessage", "ads.login.smartcard_authentication_error.unable_to_find_user_provided_user_certificate_in_AD");
            }
         }

         if (!userHasCertificate) {
            hash.put("IS_AUTHORIZED", Boolean.FALSE);
            hash.put("ErrorMessage", "ads.login.smartcard_authentication_error.unable_to_find_provided_user_certificate_in_AD");
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "SmartCardAuthenticator :: authenticateSmartcardWithAD : " + var11.getMessage(), (Throwable)var11);
      }

      return hash;
   }

   public static Hashtable<String, Object> authenticateSmartcardWithAD(
      Properties userProp, X509Certificate inputCertificate, String domainName, JSONObject signatureData
   ) {
      Hashtable<String, Object> hash = authenticateSmartcardWithAD(userProp, inputCertificate, domainName);
      if (hash.containsKey("IS_AUTHORIZED") && (Boolean)hash.get("IS_AUTHORIZED")) {
         try {
            X509Certificate userADCert = (X509Certificate)hash.get("USER_AD_CERT");
            if (signatureData.has("signature")) {
               String base64Cert = Base64.getEncoder().encodeToString(userADCert.getEncoded());
               String date = signatureData.optString("X-Request-Date");
               StringBuilder signatureRequestData = new StringBuilder();
               if (StringUtil.isEmpty(date)) {
                  logger.log(Level.WARNING, "SmartCardAuthenticator :: authenticateSmartcardWithAD : Invalid Date header");
                  throw new Exception("INVALID_AUTH_REQUEST_DATA");
               }

               SimpleDateFormat rfc2822DateFormat = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH);
               rfc2822DateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
               Date dateObj = rfc2822DateFormat.parse(date);
               if (new Date().getTime() - dateObj.getTime() >= 90000L) {
                  logger.log(
                     Level.WARNING,
                     "SmartCardAuthenticator :: authenticateSmartcardWithAD : Time varies more than 90 seconds: Invalid request or the time is not in sync between the client and ADSelfService Plus server"
                  );
                  throw new Exception("AUTH_FAILED");
               }

               signatureRequestData.append(base64Cert);
               signatureRequestData.append(date);
               Signature signature = Signature.getInstance("SHA256withRSA");
               signature.initVerify(userADCert.getPublicKey());
               signature.update(signatureRequestData.toString().getBytes());
               byte[] signatureBytes = DatatypeConverter.parseHexBinary(signatureData.optString("signature"));
               if (!signature.verify(signatureBytes)) {
                  logger.log(Level.WARNING, "Smart Card authentication failed due to Signature mismatch");
                  hash.put("IS_AUTHORIZED", Boolean.FALSE);
                  hash.put("ErrorMessage", "ads.login.smartcard_authentication_error.signature_mismatch");
               }
            } else {
               hash.put("IS_AUTHORIZED", Boolean.FALSE);
               hash.put("ErrorMessage", "ads.login.smartcard_authentication_error.signature_mismatch");
            }
         } catch (Exception var11) {
            logger.log(Level.SEVERE, "SmartCardAuthenticator :: authenticateSmartcardWithAD : " + var11.getMessage(), (Throwable)var11);
            hash.put("IS_AUTHORIZED", Boolean.FALSE);
            hash.put("ErrorMessage", "ads.login.smartcard_authentication_error.unable_to_find_user_provided_user_certificate_in_AD");
         }
      } else {
         logger.log(Level.INFO, "SmartCardAuthenticator :: authenticateSmartcardWithAD : Certificate verification failed");
      }

      return hash;
   }
}
