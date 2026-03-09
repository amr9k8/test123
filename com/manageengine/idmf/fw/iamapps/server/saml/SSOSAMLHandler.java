package com.manageengine.idmf.fw.iamapps.server.saml;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.iam.xss.IAMEncoder;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.service.util.ProductUniqueSeqGenerator;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.directory.IDMDirectoryUtils;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAttributeHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppAttributeInterface;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import java.io.StringWriter;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Security;
import java.security.cert.CertificateExpiredException;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.IntStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.codec.binary.Base64;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMWriter;
import org.bouncycastle.x509.X509V3CertificateGenerator;
import org.json.JSONArray;
import org.json.JSONObject;
import org.opensaml.DefaultBootstrap;

public class SSOSAMLHandler extends SSOSAMLConstants {
   private static final Logger LOGGER = Logger.getLogger("IDMLogger");

   public static JSONObject getIDPConfigDetails(String appName, String shaMethod, Boolean isFingerPrintFormatted, String configIdentifier) {
      JSONObject data = new JSONObject();

      try {
         JSONObject samlCertProps = new JSONObject();
         boolean storeSAMLCertDetails = false;
         if (configIdentifier != null) {
            getSAMLCertProps(configIdentifier, samlCertProps);
            JSONObject samlConfigProps = getSamlConfigProps("CONFIG_IDENTIFIER", configIdentifier);
            JSONUtil.mergeJSON(samlConfigProps == null ? new JSONObject() : samlConfigProps, samlCertProps, false);
         } else if (configIdentifier == null || samlCertProps.length() == 0) {
            fillSAMLCertificateProps(samlCertProps);
            storeSAMLCertDetails = true;
         }

         fillIDPDetails(data, appName, samlCertProps, shaMethod);
         if (!isFingerPrintFormatted) {
            data.put("CERTIFICATE_FINGERPRINT", data.optString("CERTIFICATE_FINGERPRINT", null).replaceAll(":", ""));
         }

         if (storeSAMLCertDetails) {
            storeSAMLCertDetails(samlCertProps);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var8);
      }

      return data;
   }

   public static JSONObject getSAMLConfigDetails(Long configId, String appName) {
      JSONObject idpDetails = new JSONObject();
      JSONObject samlConfigProps = getSamlConfigProps(configId);
      if (samlConfigProps != null) {
         fillIDPDetails(idpDetails, appName, samlConfigProps, "SHA1");
      }

      return idpDetails;
   }

   public static void fillIDPDetails(JSONObject data, String appName, JSONObject samlProps, String sha_Method) {
      try {
         if (!samlProps.has("CONFIG_IDENTIFIER")) {
            samlProps.put("CONFIG_IDENTIFIER", ProductUniqueSeqGenerator.generateUniqueIdentifier());
         }

         JSONObject idpUrls = getIDPDetailsURL(appName, samlProps.optString("CONFIG_IDENTIFIER", null));
         data.put("CONFIG_IDENTIFIER", samlProps.optString("CONFIG_IDENTIFIER", null));
         data.put("IDP_LOGIN_URL", idpUrls.optString("IDP_LOGIN_URL", null));
         data.put("IDP_LOGOUT_URL", idpUrls.optString("IDP_LOGOUT_URL", null));
         data.put("IDP_ENTITY_ID", idpUrls.optString("IDP_ENTITY_ID", null));
         String shaMethod = samlProps.optString("SHA_METHOD", sha_Method);
         data.put("SHA_METHOD", shaMethod);
         String shaFPType = shaMethod.equalsIgnoreCase("SHA1") ? "SAML_SHA_FINGERPRINT" : "SAML_SHA_FINGERPRINT_256";
         data.put("CERTIFICATE_FINGERPRINT", samlProps.optString(shaFPType, null));
         String certType = shaMethod.equalsIgnoreCase("SHA1") ? "SAML_RSA_CERTIFICATE" : "SAML_RSA_CERTIFICATE_256";
         String certificate = samlProps.optString(certType);
         data.put("CERTIFICATE", certificate);
         data.put("NAMEID_FORMAT", samlProps.optString("NAMEID_FORMAT", null));
         fillCertificateDetails(certificate, data);
         data.put("METADATA", SSOSAMLMetaDataUtil.getIdPMetadata(data));
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred while filling IDP details :: " + var9.getMessage(), (Throwable)var9);
      }
   }

   public static JSONObject getIDPDetailsURL(String appName, String configIdentifier) {
      JSONObject idpUrls = new JSONObject();

      try {
         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         String accessURL = idmApplicationsImpl.getProductAccessURL();
         accessURL = accessURL.toLowerCase();
         if (appName.contains("custom_saml")) {
            appName = "custom_saml_app";
         }

         idpUrls.put("IDP_LOGIN_URL", accessURL + idmApplicationsImpl.getSamlURLPath(appName, configIdentifier, "login"));
         idpUrls.put("IDP_LOGOUT_URL", accessURL + idmApplicationsImpl.getSamlURLPath(appName, configIdentifier, "logout"));
         idpUrls.put("IDP_ENTITY_ID", accessURL + idmApplicationsImpl.getSamlURLPath(appName, configIdentifier, "login"));
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var5);
      }

      return idpUrls;
   }

   public static Long storeSAMLCertDetails(JSONObject samlCertProps) {
      try {
         deleteStoredSAMLCertDetails();
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row row = new Row("IDMFSamlCertDetails");
         Iterator it = samlCertProps.keys();

         while (it.hasNext()) {
            String idpProp = (String)it.next();
            row.set(idpProp, samlCertProps.optString(idpProp, null));
         }

         row.set("ADDED_TIME", System.currentTimeMillis());
         obj.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(obj);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error in storing idp details", var5.getMessage());
      }

      return -1L;
   }

   public static void fillSAMLDefaultProps(Long appId, JSONObject formData) {
      try {
         JSONObject samlProps = getSamlProps(appId);

         for (String defaultReplaceableProp : SSOSAMLConstants.SAML_DEFAULT_REPLACEABLE_PROPS) {
            if (!formData.has(defaultReplaceableProp) && !samlProps.isNull("DEFAULT_" + defaultReplaceableProp)) {
               if (defaultReplaceableProp.equals("ACS_URL")) {
                  String defaultValue = samlProps.optString("DEFAULT_" + defaultReplaceableProp, null);
                  if (!StringUtil.isNullOrEmpty(defaultValue)) {
                     JSONArray jsonArray = new JSONArray();
                     int order = 0;

                     for (String acsValue : defaultValue.split(",")) {
                        acsValue = replaceIdentifiersForSAML(acsValue, formData);
                        jsonArray.put(new JSONObject().put("URL", acsValue).put("INDEX", order).put("IS_DEFAULT", order == 0).put("ORDER", ++order));
                     }

                     formData.put(defaultReplaceableProp, jsonArray);
                  }
               } else {
                  formData.put(defaultReplaceableProp, replaceIdentifiersForSAML(samlProps.optString("DEFAULT_" + defaultReplaceableProp, null), formData));
               }

               formData.put(defaultReplaceableProp + "_FIELD_FOR", 1);
            }
         }

         if (!formData.has("APP_CONFIG_ID") || getSamlConfigProps(formData.optLong("APP_CONFIG_ID", -1L)) == null) {
            formData.put("SIGNED_SAML_RESPONSE", samlProps.getBoolean("SIGNED_SAML_RESPONSE"));
            formData.put("IS_IDP_INITIATED_FLOW", samlProps.getBoolean("IS_IDP_INITIATED_FLOW"));
            formData.put("SHA_METHOD", samlProps.optString("SHA_METHOD", null));
            formData.put("CN_METHOD", samlProps.optString("CN_METHOD", "http://www.w3.org/2001/10/xml-exc-c14n#WithComments"));
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occurred while filling SAML default properties :: " + var14.getMessage(), (Throwable)var14);
      }
   }

   public static void fillSAMLCertificateProps(JSONObject samlCertificateProps) {
      try {
         LOGGER.log(Level.INFO, "Checking for SAML SSO Certificates, if not it will be generated...");
         String[] certDetails = new String[]{
            "1024",
            "SHA1withRSA",
            "SAML_PRIVATE_KEY",
            "SAML_PUBLIC_KEY",
            "SAML_RSA_CERTIFICATE",
            "SAML_SHA_FINGERPRINT",
            "2048",
            "SHA256withRSA",
            "SAML_PRIVATE_KEY_256",
            "SAML_PUBLIC_KEY_256",
            "SAML_RSA_CERTIFICATE_256",
            "SAML_SHA_FINGERPRINT_256"
         };

         for (int i = 0; i < 2; i++) {
            Security.addProvider(new BouncyCastleProvider());
            KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
            keyGen.initialize(Integer.parseInt(certDetails[i * 6]));
            KeyPair key = keyGen.generateKeyPair();
            RSAPrivateKey privateKey = (RSAPrivateKey)key.getPrivate();
            RSAPublicKey publicKey = (RSAPublicKey)key.getPublic();
            byte[] privKey = privateKey.getEncoded();
            samlCertificateProps.put(certDetails[i * 6 + 2], new String(Base64.encodeBase64(privKey)));
            byte[] pubKey = publicKey.getEncoded();
            samlCertificateProps.put(certDetails[i * 6 + 3], new String(Base64.encodeBase64(pubKey)));
            X509V3CertificateGenerator x509Cert = SSOSAMLUtil.getX509Cert(
               publicKey, certDetails[i * 6 + 1], samlCertificateProps.optJSONObject("CERTIFICATE_PARAMS")
            );
            X509Certificate[] cert = new X509Certificate[]{x509Cert.generate(privateKey, "BC")};
            StringWriter writer = new StringWriter();
            PEMWriter pemWriter = new PEMWriter(writer);
            pemWriter.writeObject(cert[0]);
            pemWriter.flush();
            pemWriter.close();
            samlCertificateProps.put(certDetails[i * 6 + 4], writer.toString());
            samlCertificateProps.put(certDetails[i * 6 + 5], SSOSAMLUtil.getSAMLFingerPrint(cert[0], i == 0 ? "SHA1" : "SHA256"));
            String certData = certDetails[i * 6 + 1];
            LOGGER.log(Level.INFO, "SAMLPrivate key, Public key and Public certificates have been generated successfully for {0}", certData);
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Error occurred at generateSAMLCertificates :: " + var14.getMessage(), (Throwable)var14);
      }
   }

   public static JSONObject getSamlProps(Long appId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFSamlProps", "APP_ID"), appId, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFSamlProps", crit);
         if (dataObj.containsTable("IDMFSamlProps")) {
            Row samlPropsRow = dataObj.getFirstRow("IDMFSamlProps");
            return DBUtil.getRowAsJSON(samlPropsRow);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var4);
      }

      return null;
   }

   public static JSONObject getSamlConfigProps(String columnName, Object key) {
      try {
         Criteria appConfigIdCriteria = new Criteria(Column.getColumn("IDMFSamlConfigProps", columnName), key, 0);
         Criteria joinCriteria = new Criteria(Column.getColumn("IDMFSamlConfigProps", columnName), Column.getColumn("IDMFSAMLCallbackURLs", columnName), 0);
         Criteria acsTypeCriteria = new Criteria(Column.getColumn("IDMFSAMLCallbackURLs", "TYPE"), "ASSERTION_CONSUMER_SERVICE", 0);
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("IDMFSamlConfigProps"));
         Join joinQuery = new Join("IDMFSamlConfigProps", "IDMFSAMLCallbackURLs", joinCriteria.and(acsTypeCriteria), 1);
         selectQuery.addJoin(joinQuery);
         selectQuery.setCriteria(appConfigIdCriteria);
         selectQuery.addSelectColumn(Column.getColumn("IDMFSAMLCallbackURLs", "URL"));
         selectQuery.addSelectColumn(Column.getColumn("IDMFSAMLCallbackURLs", "INDEX"));
         selectQuery.addSelectColumn(Column.getColumn("IDMFSAMLCallbackURLs", "URL_ID"));
         selectQuery.addSelectColumn(Column.getColumn("IDMFSAMLCallbackURLs", "IS_DEFAULT"));
         selectQuery.addSelectColumn(Column.getColumn("IDMFSamlConfigProps", "*"));
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
         if (!dataObj.isEmpty()) {
            JSONObject samlConfigProps = JSONUtil.rowToJSON(dataObj.getFirstRow("IDMFSamlConfigProps"));
            int order = 0;
            if (!JSONUtil.isNullOrEmpty(samlConfigProps)) {
               if (dataObj.containsTable("IDMFSAMLCallbackURLs")) {
                  JSONArray callbackUris = new JSONArray();
                  Iterator<Row> rows = dataObj.getRows("IDMFSAMLCallbackURLs");

                  while (rows.hasNext()) {
                     Row row = rows.next();
                     JSONObject urlObject = new JSONObject();
                     urlObject.put("URL", row.get("URL"));
                     urlObject.put("INDEX", row.get("INDEX"));
                     urlObject.put("ORDER", ++order);
                     urlObject.put("IS_DEFAULT", row.get("IS_DEFAULT"));
                     callbackUris.put(urlObject);
                  }

                  samlConfigProps.put("ACS_URL", callbackUris);
               }

               return samlConfigProps;
            }
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "An error occurred while retrieving SamlConfigProps from the database: {0}", new Object[]{var14.getMessage(), var14});
      }

      return null;
   }

   public static JSONObject getSamlConfigProps(Long appConfigID) {
      return getSamlConfigProps("APP_CONFIG_ID", appConfigID);
   }

   public static Boolean isSSOModuleEnabled(String appName, String configIdentifier) {
      try {
         Criteria appsCriteria = new Criteria(Column.getColumn("IDMFApplications", "APP_NAME"), appName, 0);
         appsCriteria = appsCriteria.and(new Criteria(Column.getColumn("IDMFAppConfig", "IS_ENABLED"), true, 0));
         appsCriteria = appsCriteria.and(new Criteria(Column.getColumn("IDMFAppConfigParams", "PARAM_NAME"), "MODULES", 0));
         appsCriteria = appsCriteria.and(new Criteria(Column.getColumn("IDMFSamlConfigProps", "CONFIG_IDENTIFIER"), configIdentifier, 0));
         List<String> appsTableList = new ArrayList<>();
         appsTableList.add("IDMFApplications");
         appsTableList.add("IDMFAppConfig");
         appsTableList.add("IDMFAppConfigParams");
         appsTableList.add("IDMFSamlConfigProps");
         DataObject appsDO = CommonUtil.getPersistence(new boolean[0]).get(appsTableList, appsCriteria);
         if (appsDO.containsTable("IDMFAppConfigParams")) {
            Iterator<Row> appsRowIterator = appsDO.getRows("IDMFAppConfigParams");

            while (appsRowIterator.hasNext()) {
               Long suppModuleBit = Long.parseLong((String)appsRowIterator.next().get("PARAM_VALUE"));
               if ((suppModuleBit & IDMAppHandler.SAML_SSO_MODULE_FLAG) == IDMAppHandler.SAML_SSO_MODULE_FLAG) {
                  return true;
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error occurred while checking SSO module is enabled or not :: " + var7.getMessage(), (Throwable)var7);
      }

      return false;
   }

   public static Boolean isSSOModuleEnabledForSamlApp(String configIdentifier) {
      try {
         Criteria appsCriteria = new Criteria(Column.getColumn("IDMFAppConfig", "IS_ENABLED"), true, 0);
         appsCriteria = appsCriteria.and(new Criteria(Column.getColumn("IDMFAppConfigParams", "PARAM_NAME"), "MODULES", 0));
         appsCriteria = appsCriteria.and(new Criteria(Column.getColumn("IDMFSamlConfigProps", "CONFIG_IDENTIFIER"), configIdentifier, 0));
         List<String> appsTableList = new ArrayList<>();
         appsTableList.add("IDMFAppConfig");
         appsTableList.add("IDMFAppConfigParams");
         appsTableList.add("IDMFSamlConfigProps");
         DataObject appsDO = CommonUtil.getPersistence(new boolean[0]).get(appsTableList, appsCriteria);
         if (appsDO.containsTable("IDMFAppConfigParams")) {
            Iterator<Row> appsRowIterator = appsDO.getRows("IDMFAppConfigParams");

            while (appsRowIterator.hasNext()) {
               Long suppModuleBit = Long.parseLong((String)appsRowIterator.next().get("PARAM_VALUE"));
               if ((suppModuleBit & IDMAppHandler.SAML_SSO_MODULE_FLAG) == IDMAppHandler.SAML_SSO_MODULE_FLAG) {
                  return true;
               }
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occurred while checking SSO module is enabled or not for an application :: " + var6.getMessage(), (Throwable)var6);
      }

      return false;
   }

   public static Boolean isSSOConfiguredForApp(Long configId, Boolean checkEnabledApps) {
      try {
         Criteria appsCriteria = new Criteria(Column.getColumn("IDMFAppConfigParams", "PARAM_NAME"), "MODULES", 0);
         if (checkEnabledApps) {
            appsCriteria = appsCriteria.and(new Criteria(Column.getColumn("IDMFAppConfig", "IS_ENABLED"), true, 0));
         }

         if (configId != null) {
            appsCriteria = appsCriteria.and(new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), configId, 0));
         }

         List<String> appsTableList = new ArrayList<>();
         appsTableList.add("IDMFAppConfig");
         appsTableList.add("IDMFAppConfigParams");
         DataObject appsDO = CommonUtil.getPersistence(new boolean[0]).get(appsTableList, appsCriteria);
         if (appsDO.containsTable("IDMFAppConfigParams")) {
            Iterator<Row> appsRowIterator = appsDO.getRows("IDMFAppConfigParams");

            while (appsRowIterator.hasNext()) {
               Long suppModuleBit = Long.parseLong((String)appsRowIterator.next().get("PARAM_VALUE"));
               if ((suppModuleBit & IDMAppHandler.SAML_SSO_MODULE_FLAG) == IDMAppHandler.SAML_SSO_MODULE_FLAG) {
                  return true;
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error occurred while checking SSO is configured or not for an application :: " + var7.getMessage(), (Throwable)var7);
      }

      return false;
   }

   public static Long getAppConfigIdForSSOApp(String configIdentifier) {
      try {
         Criteria samlConfigCriteria = new Criteria(Column.getColumn("IDMFSamlConfigProps", "CONFIG_IDENTIFIER"), configIdentifier, 0);
         DataObject samlConfigDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFSamlConfigProps", samlConfigCriteria);
         if (!samlConfigDO.isEmpty()) {
            Row samlConfigRow = samlConfigDO.getFirstRow("IDMFSamlConfigProps");
            Long appConfigId = (Long)samlConfigRow.get("APP_CONFIG_ID");
            if (isSSOConfiguredForApp(appConfigId, false)) {
               return appConfigId;
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while fetching app config id from config identifier.", (Throwable)var5);
      }

      return null;
   }

   public static boolean isIDPInitiateSSO(Long appConfigId) {
      try {
         JSONObject samlAppProps = getSamlConfigProps(appConfigId);
         return samlAppProps.getBoolean("IS_IDP_INITIATED_FLOW");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var2);
         return false;
      }
   }

   public static JSONObject getSAMLIssuerProps(HttpServletRequest request, Long appConfigId) {
      JSONObject issuerProps = new JSONObject();
      String assertionConsumerServiceUrl = null;
      String audienceRestriction = null;

      try {
         DefaultBootstrap.bootstrap();
         JSONObject samlProps = getSamlConfigProps(appConfigId);
         assertionConsumerServiceUrl = getDefaultAssertionObject(samlProps.optJSONArray("ACS_URL")).optString("URL", "");
         assertionConsumerServiceUrl = assertionConsumerServiceUrl.replaceAll(",", "");
         request.setAttribute("SERVICE_URL", assertionConsumerServiceUrl);
         audienceRestriction = samlProps.optString("ENTITY_ID", null);
         issuerProps.put("Audience", audienceRestriction);
         issuerProps.put("AssertionConsumerServiceURL", assertionConsumerServiceUrl);
         LOGGER.log(Level.INFO, "Audience_restriction : {0} Consumer_service : {1}", new String[]{audienceRestriction, assertionConsumerServiceUrl});
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var6);
      }

      return issuerProps;
   }

   public static void setSAMLResponse(
      HttpServletRequest request,
      HttpServletResponse response,
      JSONObject samlProps,
      String appName,
      Long appConfigId,
      String relayState,
      JSONObject userLoginDetails,
      String configIdentifier
   ) throws Exception {
      String userName = userLoginDetails.has("USERNAME") ? userLoginDetails.optString("USERNAME", null) : "";
      Long loginId = userLoginDetails.getLong("LOGIN_ID");
      Long dirTypeId = userLoginDetails.getLong("DIRECTORY_TYPE_ID");
      String mappedUserName = IDMEntityMappedAppsHandler.getMappedUserName(appConfigId, loginId, dirTypeId, userName, true);
      JSONArray userAttribDetails = getUserAttribDetails(appConfigId, loginId, dirTypeId, userName);
      if (userAttribDetails != null && userAttribDetails.length() > 0) {
         samlProps.put("USER_ATTRIB_DETAILS", userAttribDetails);
      }

      samlProps.put("EMAIL_ID", mappedUserName);
      samlProps.put("ProviderName", appName);
      IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
      String accessURL = idmApplicationsImpl.getProductAccessURL();
      accessURL = accessURL + idmApplicationsImpl.getSamlURLPath(appName, configIdentifier, "login");
      samlProps.put("SAML_RESPONSE_ISSUER", accessURL);
      JSONObject samlConfigProps = getSamlConfigProps(appConfigId);
      String shaMethod = samlConfigProps.optString("SHA_METHOD", null);
      if (shaMethod.equalsIgnoreCase("SHA1")) {
         samlProps.put("PUBLIC_KEY", samlConfigProps.optString("SAML_PUBLIC_KEY", null));
         samlProps.put("PRIVATE_KEY", samlConfigProps.optString("SAML_PRIVATE_KEY", null));
         samlProps.put("CERTIFICATE", samlConfigProps.optString("SAML_RSA_CERTIFICATE", null));
      } else if (shaMethod.equalsIgnoreCase("SHA256")) {
         samlProps.put("PUBLIC_KEY", samlConfigProps.optString("SAML_PUBLIC_KEY_256", null));
         samlProps.put("PRIVATE_KEY", samlConfigProps.optString("SAML_PRIVATE_KEY_256", null));
         samlProps.put("CERTIFICATE", samlConfigProps.optString("SAML_RSA_CERTIFICATE_256", null));
      }

      samlProps.put("SHA_METHOD", shaMethod);
      samlProps.put("SIGNED_SAML_RESPONSE", samlConfigProps.getBoolean("SIGNED_SAML_RESPONSE"));
      String cnMethod = samlConfigProps.optString("CN_METHOD", "http://www.w3.org/2001/10/xml-exc-c14n#WithComments");
      samlProps.put("CN_METHOD", cnMethod);
      samlProps.put(
         "NAMEID_FORMAT",
         SSOSAMLMetaDataUtil.NameId.valueOf(samlConfigProps.optString("NAMEID_FORMAT", SSOSAMLMetaDataUtil.NameId.EMAIL_ADDRESS.name())).getStringConstant()
      );
      JSONObject resultResponse = getSAMLResponse(samlProps);
      request.setAttribute("RELAY_STATE", relayState);
      request.setAttribute("SAML_RESPONSE", resultResponse.optString("SAML_RESPONSE", null));
      request.setAttribute("SERVICE_URL", resultResponse.optString("SERVICE_URL", null));
      response.setContentType("text/html");
      response.setHeader("Expires", "Sat, 6 May 1995 12:00:00 GMT");
      response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
      response.addHeader("Cache-Control", "post-check=0, pre-check=0");
      response.setHeader("Pragma", "no-cache");
   }

   public static JSONObject getSAMLResponse(JSONObject samlProps) throws CertificateExpiredException, Exception {
      JSONObject resultResponse = null;

      try {
         String samlResponse = SSOSAMLResponseBuilder.getSAMLResponse(samlProps);
         if (samlResponse == null) {
            throw new CertificateExpiredException("Expired certificate");
         }

         resultResponse = new JSONObject();
         resultResponse.put("ProviderName", samlProps.optString("ProviderName"));
         resultResponse.put("SAML_RESPONSE", samlResponse);
         resultResponse.put("SERVICE_URL", samlProps.optString("AssertionConsumerServiceURL", null));
      } catch (CertificateExpiredException var3) {
         throw new CertificateExpiredException("Expired Certificate");
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var4);
      }

      return resultResponse;
   }

   public static JSONArray getUserAttribDetails(Long appConfigId, Long loginId, Long dirTypeId, String logonName) throws Exception {
      try {
         JSONArray userAttribArray = new JSONArray();
         ArrayList<String> reqAttribList = new ArrayList<>();
         JSONObject reqSAMLAttributeList = getReqSAMLResponseAttributes(appConfigId, dirTypeId);
         if (reqSAMLAttributeList == null) {
            reqSAMLAttributeList = getDefaultSAMLResponseAttributes(dirTypeId);
         }

         if (reqSAMLAttributeList != null) {
            Iterator attrIterator = reqSAMLAttributeList.keys();

            while (attrIterator.hasNext()) {
               reqAttribList.add(reqSAMLAttributeList.optString((String)attrIterator.next(), null));
            }
         }

         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         String directoryTagName = IDMAppHandler.getDirectoryTagName(dirTypeId);
         JSONObject userAttrData = directoryTagName.equalsIgnoreCase("ActiveDirectory")
            ? idmApplicationsImpl.getMappedADUserDetails(loginId, logonName, reqAttribList)
            : IDMDirectoryUtils.getDirectoryMappedUserDetails(dirTypeId, loginId, logonName, reqAttribList);
         Iterator itr1 = reqSAMLAttributeList.keys();

         while (itr1.hasNext()) {
            String attrName = (String)itr1.next();
            Object attribValue = userAttrData.opt((String)reqSAMLAttributeList.get(attrName));
            if (attribValue != null) {
               JSONObject userAttribDetails = new JSONObject();
               userAttribDetails.put("ATTRIB_NAME", attrName);
               userAttribDetails.put("ATTRIB_VALUE", attribValue);
               userAttribArray.put(userAttribDetails);
            }
         }

         return userAttribArray;
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Error in getting AD Attribute Values");
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var14);
         if (var14.getMessage().equalsIgnoreCase("idmf.iamapps.sso.saml.error.attribute_value_limit_exceeded")) {
            throw var14;
         } else {
            return null;
         }
      }
   }

   public static String replaceIdentifiersForSAML(String val, JSONObject formData) {
      String[] identifiersList = new String[]{"DOMAIN_NAME", "SAML_IDENTIFIER_1", "SAML_IDENTIFIER_2"};

      try {
         for (int i = 0; i < identifiersList.length; i++) {
            String replaceText = "%" + identifiersList[i] + "%";
            if (val.contains(replaceText)) {
               val = val.replaceAll(replaceText, formData.optString(identifiersList[i], ""));
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var5);
      }

      return val;
   }

   public static void fillCertificateDetails(String certificate, JSONObject data) {
      try {
         X509Certificate cert = SSOSAMLUtil.get509Cert(certificate);
         Date sysDate = new Date();
         Date certNotAfter = cert.getNotAfter();
         data.put("IS_CERTIFICATE_EXPIRED", sysDate.compareTo(certNotAfter) > 0);
         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         data.put("CERTIFICATE_EXPIRY_DATE", idmApplicationsImpl.getCustomizedDate(certNotAfter.getTime()));
         data.put("CERTIFICATE_EXPIRY_DATE_UNFORMATTED", certNotAfter.getTime());
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting certificate expiry date : {0}", var6.getMessage());
      }
   }

   public static void getSAMLCertProps(String configIdentifier, JSONObject configParams) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         SelectQuery samlConfigQuery = new SelectQueryImpl(Table.getTable("IDMFSamlConfigProps"));
         List<Column> samlConfigColumns = new ArrayList<>();
         samlConfigColumns.add(Column.getColumn("IDMFSamlConfigProps", "APP_CONFIG_ID"));
         samlConfigColumns.add(Column.getColumn("IDMFSamlConfigProps", "CONFIG_IDENTIFIER"));
         samlConfigColumns.add(Column.getColumn("IDMFSamlConfigProps", "SAML_PRIVATE_KEY"));
         samlConfigColumns.add(Column.getColumn("IDMFSamlConfigProps", "SAML_PRIVATE_KEY_256"));
         samlConfigColumns.add(Column.getColumn("IDMFSamlConfigProps", "SAML_PUBLIC_KEY"));
         samlConfigColumns.add(Column.getColumn("IDMFSamlConfigProps", "SAML_PUBLIC_KEY_256"));
         samlConfigColumns.add(Column.getColumn("IDMFSamlConfigProps", "SAML_RSA_CERTIFICATE"));
         samlConfigColumns.add(Column.getColumn("IDMFSamlConfigProps", "SAML_RSA_CERTIFICATE_256"));
         samlConfigColumns.add(Column.getColumn("IDMFSamlConfigProps", "SAML_SHA_FINGERPRINT"));
         samlConfigColumns.add(Column.getColumn("IDMFSamlConfigProps", "SAML_SHA_FINGERPRINT_256"));
         samlConfigColumns.add(Column.getColumn("IDMFSamlConfigProps", "APP_CONFIG_ID"));
         samlConfigColumns.add(Column.getColumn("IDMFSamlConfigProps", "APP_CONFIG_ID"));
         samlConfigQuery.addSelectColumns(samlConfigColumns);
         samlConfigQuery.setCriteria(new Criteria(Column.getColumn("IDMFSamlConfigProps", "CONFIG_IDENTIFIER"), configIdentifier, 0));
         DataObject samlConfigDO = persistence.get(samlConfigQuery);
         if (samlConfigDO.containsTable("IDMFSamlConfigProps")) {
            JSONObject samlCertProps = DBUtil.getRowAsJSON(samlConfigDO.getFirstRow("IDMFSamlConfigProps"));
            Iterator certProps = samlCertProps.keys();

            while (certProps.hasNext()) {
               String certProp = (String)certProps.next();
               if (!certProp.equalsIgnoreCase("APP_CONFIG_ID")) {
                  configParams.put(certProp, String.valueOf(samlCertProps.get(certProp)));
               }
            }
         } else {
            Criteria samlCertCriteria = new Criteria(Column.getColumn("IDMFSamlCertDetails", "CONFIG_IDENTIFIER"), configIdentifier, 0);
            DataObject samlCertDO = persistence.get("IDMFSamlCertDetails", samlCertCriteria);
            if (samlCertDO.containsTable("IDMFSamlCertDetails")) {
               JSONObject samlCertProps = DBUtil.getRowAsJSON(samlCertDO.getFirstRow("IDMFSamlCertDetails"));
               Iterator certProps = samlCertProps.keys();

               while (certProps.hasNext()) {
                  String certProp = (String)certProps.next();
                  configParams.put(certProp, String.valueOf(samlCertProps.get(certProp)));
               }
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occurred while fetching SAML Cert Details using ConfigIdentifier :: " + var11.getMessage(), (Throwable)var11);
      }
   }

   public static void deleteStoredSAMLCertDetails() {
      try {
         Criteria certCriteria = new Criteria(Column.getColumn("IDMFSamlCertDetails", "ADDED_TIME"), getCleanUptimeStamp(30), 7);
         CommonUtil.getPersistence(new boolean[0]).delete(certCriteria);
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception occurred while deleting stored SAML certificate details :: " + var1.getMessage(), (Throwable)var1);
      }
   }

   public static Long getCleanUptimeStamp(int cleanUpLimit) {
      Calendar calendar = Calendar.getInstance();
      calendar.add(12, -cleanUpLimit);
      return calendar.getTimeInMillis();
   }

   public static void deleteRequestData(String samlReqID) {
      try {
         Criteria deleteCrit = new Criteria(Column.getColumn("IDMFSAMLRequestDataBuffer", "SAML_REQ_ID"), samlReqID, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(deleteCrit);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while deleting request data :: " + var2.getMessage(), (Throwable)var2);
      }
   }

   public static void deleteStoredSAMLReqBufferDetails() {
      try {
         Criteria reqBufferCriteria = new Criteria(Column.getColumn("IDMFSAMLRequestDataBuffer", "ADDED_TIME"), getCleanUptimeStamp(360), 7);
         CommonUtil.getPersistence(new boolean[0]).delete(reqBufferCriteria);
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception occurred while deleting stored request buffer details :: " + var1.getMessage(), (Throwable)var1);
      }
   }

   public static String storeRequestData(JSONObject samlReqData) {
      return storeRequestData(samlReqData.toString());
   }

   public static String storeRequestData(String samlReqData) {
      try {
         String requestID = ProductUniqueSeqGenerator.generateUniqueIdentifier();
         DataObject reqBufferDO = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row reqBufferRow = new Row("IDMFSAMLRequestDataBuffer");
         reqBufferRow.set("SAML_REQUEST_DATA", samlReqData);
         reqBufferRow.set("ADDED_TIME", System.currentTimeMillis());
         reqBufferRow.set("SAML_REQ_ID", requestID);
         reqBufferDO.addRow(reqBufferRow);
         CommonUtil.getPersistence(new boolean[0]).add(reqBufferDO);
         return requestID;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while storing request buffer details :: " + var4.getMessage(), (Throwable)var4);
         return null;
      }
   }

   public static String storeRequestData(String samlReqID, String samlRequestDataKey, String samlRequestDataValue) {
      try {
         JSONObject samlReqDataParam = new JSONObject();
         samlReqDataParam.put(samlRequestDataKey, samlRequestDataValue);
         return storeRequestData(samlReqID, new JSONObject(samlReqDataParam.toString()));
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var4);
         return null;
      }
   }

   public static String storeRequestData(String samlReqID, JSONObject updateRequestData) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFSAMLRequestDataBuffer", "SAML_REQ_ID"), samlReqID, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFSAMLRequestDataBuffer", crit);
         boolean needToAdd = true;
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("IDMFSAMLRequestDataBuffer");
            String samlRequestDataString = (String)row.get("SAML_REQUEST_DATA");
            if (samlRequestDataString != null) {
               JSONObject samlRequestData = new JSONObject(samlRequestDataString);
               Iterator iterateKeys = updateRequestData.keys();

               while (iterateKeys.hasNext()) {
                  String dataKey = (String)iterateKeys.next();
                  samlRequestData.put(dataKey, updateRequestData.get(dataKey));
               }

               row.set("SAML_REQUEST_DATA", samlRequestData.toString());
               dataObj.updateRow(row);
               CommonUtil.getPersistence(new boolean[0]).update(dataObj);
               needToAdd = false;
            }
         }

         if (needToAdd) {
            return storeRequestData(updateRequestData);
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var10);
      }

      return samlReqID;
   }

   public static JSONObject getSAMLReqData(String requestID) {
      JSONObject samlRequestData = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFSAMLRequestDataBuffer", "SAML_REQ_ID"), requestID, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("IDMFSAMLRequestDataBuffer", crit);
         if (!obj.isEmpty()) {
            Row row = obj.getFirstRow("IDMFSAMLRequestDataBuffer");
            String samlRequestDataString = (String)row.get("SAML_REQUEST_DATA");
            if (samlRequestDataString != null) {
               samlRequestData = new JSONObject(samlRequestDataString);
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var6);
      }

      return samlRequestData;
   }

   public static JSONObject renewCertificate(String appName, String appConfigId) {
      JSONObject renewedCertificateDetails = new JSONObject();

      try {
         Criteria appConfigIdMatchedCrit = new Criteria(Column.getColumn("IDMFSamlConfigProps", "APP_CONFIG_ID"), Long.valueOf(appConfigId), 0);
         Row samlConfigPropRow = (Row)com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable("IDMFSamlConfigProps", "APP_CONFIG_ID", appConfigId);
         String shaMethod = (String)samlConfigPropRow.get("SHA_METHOD");
         JSONObject samlCertDetails = new JSONObject();
         fillSAMLCertificateProps(samlCertDetails);
         com.manageengine.ads.fw.common.db.DBUtil.updateRow("IDMFSamlConfigProps", appConfigIdMatchedCrit, samlCertDetails);
         String shaFingerprintType = shaMethod.equalsIgnoreCase("SHA1") ? "SAML_SHA_FINGERPRINT" : "SAML_SHA_FINGERPRINT_256";
         String samlCertificate = samlCertDetails.optString(shaMethod.equals("SHA1") ? "SAML_RSA_CERTIFICATE" : "SAML_RSA_CERTIFICATE_256", null);
         String samlShaFingerPrint = samlCertDetails.optString(shaFingerprintType, null);
         String configIdentifier = (String)com.manageengine.ads.fw.common.db.DBUtil.getColumnValue(
            "IDMFSamlConfigProps", "CONFIG_IDENTIFIER", appConfigIdMatchedCrit
         );
         JSONObject metaDetails = getIDPDetailsURL(appName, configIdentifier);
         metaDetails.put("CERTIFICATE", samlCertificate);
         String samlMetadata = SSOSAMLMetaDataUtil.getIdPMetadata(metaDetails);
         Row samlPropRow = (Row)com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable("IDMFSamlProps", "APP_ID", IDMAppHandler.getAppId(appName));
         Boolean isFingerPrintFormatted = (Boolean)samlPropRow.get("IS_FORMATTED_FINGERPRINT");
         renewedCertificateDetails.put("CERTIFICATE_FINGERPRINT", isFingerPrintFormatted ? samlShaFingerPrint : samlShaFingerPrint.replaceAll(":", ""));
         renewedCertificateDetails.put("METADATA", samlMetadata);
         renewedCertificateDetails.put("CERTIFICATE", samlCertificate);
         renewedCertificateDetails.put("IDP_LOGIN_URL", metaDetails.optString("IDP_LOGIN_URL", null));
         renewedCertificateDetails.put("IDP_LOGOUT_URL", metaDetails.optString("IDP_LOGOUT_URL", null));
         renewedCertificateDetails.put("IDP_ENTITY_ID", metaDetails.optString("IDP_ENTITY_ID", null));
         fillCertificateDetails(samlCertificate, renewedCertificateDetails);
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception occurred while renewing the SAML certificate :: " + var15.getMessage(), (Throwable)var15);
      }

      return renewedCertificateDetails;
   }

   public static void setSAMLResponseAttribute(Long configId, Long dirId, JSONArray selAttributes) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);

         for (int i = 0; i < selAttributes.length(); i++) {
            JSONObject selAttrData = selAttributes.getJSONObject(i);
            Row attrMappingRow = new Row("IDMFSAMLResponseAttributeMapping");
            attrMappingRow.set("APP_CONFIG_ID", configId);
            attrMappingRow.set("DIRECTORY_TYPE_ID", dirId);
            attrMappingRow.set("APP_ATTRIBUTE_NAME", selAttrData.optString("APP_ATTRIBUTE_NAME", null));
            attrMappingRow.set("ATTRIBUTE_ID", IDMAttributeHandler.getAttributeID(dirId, selAttrData.optString("ATTRIBUTE_NAME", null)));
            attrMappingRow.set("PRIORITY", selAttrData.optLong("PRIORITY", 1L));
            DataObject dataobject = persistence.constructDataObject();
            dataobject.addRow(attrMappingRow);
            persistence.add(dataobject);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while setting default source attribute details :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static void setReqSAMLResponseAttribute(Long configId, JSONObject reqResponseAttributes) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         DataObject attrMappingDO = persistence.constructDataObject();
         JSONArray directoryTypes = IDMAppHandler.getDirectoryTypes();

         for (int i = 0; i < directoryTypes.length(); i++) {
            Long priority = 1L;
            JSONObject dirType = directoryTypes.getJSONObject(i);
            JSONArray attribList = reqResponseAttributes.getJSONArray(dirType.optString("TAG_NAME", null));

            for (int j = 0; j < attribList.length(); j++) {
               JSONObject appAttributeList = attribList.getJSONObject(j);
               Row attrMappingRow = new Row("IDMFSAMLResponseAttributeMapping");
               attrMappingRow.set("APP_CONFIG_ID", configId);
               attrMappingRow.set("DIRECTORY_TYPE_ID", dirType.getLong("DIRECTORY_TYPE_ID"));
               attrMappingRow.set("APP_ATTRIBUTE_NAME", appAttributeList.optString("APP_ATTRIBUTE_NAME", null));
               attrMappingRow.set(
                  "ATTRIBUTE_ID", IDMAttributeHandler.getAttributeID(dirType.getLong("DIRECTORY_TYPE_ID"), appAttributeList.optString("ATTRIBUTE_NAME", null))
               );
               attrMappingRow.set("PRIORITY", appAttributeList.optLong("PRIORITY", priority));
               attrMappingDO.addRow(attrMappingRow);
               priority = priority + 1L;
            }
         }

         persistence.add(attrMappingDO);
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception while setting default source attribute details :: " + var14.getMessage(), (Throwable)var14);
      }
   }

   public static JSONObject getReqSAMLResponseAttributes(Long appConfigId, Long dirTypeId) {
      try {
         Criteria attrMappingCriteria = new Criteria(Column.getColumn("IDMFSAMLResponseAttributeMapping", "APP_CONFIG_ID"), appConfigId, 0);
         attrMappingCriteria = attrMappingCriteria.and(new Criteria(Column.getColumn("IDMFSAMLResponseAttributeMapping", "DIRECTORY_TYPE_ID"), dirTypeId, 0));
         DataObject attrMappingDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFSAMLResponseAttributeMapping", attrMappingCriteria);
         if (attrMappingDO.containsTable("IDMFSAMLResponseAttributeMapping")) {
            JSONObject reqAttribList = new JSONObject();
            Iterator attrMappingItr = attrMappingDO.getRows("IDMFSAMLResponseAttributeMapping");

            while (attrMappingItr.hasNext()) {
               Row attrMappingRow = (Row)attrMappingItr.next();
               Long attribId = (Long)attrMappingRow.get("ATTRIBUTE_ID");
               JSONObject attributeProps = IDMAttributeHandler.getAttributeProps(dirTypeId, attribId);
               reqAttribList.put((String)attrMappingRow.get("APP_ATTRIBUTE_NAME"), attributeProps.optString("ATTRIBUTE_NAME", null));
            }

            return reqAttribList;
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception while getting request SAML response attributes :: " + var9.getMessage(), (Throwable)var9);
      }

      return null;
   }

   public static JSONArray getSAMLResponseAttributeForDir(Long appConfigId, Long dirId, Long appId) {
      JSONArray samlResponseAttributesList = new JSONArray();

      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         Criteria attrMappingCriteria = new Criteria(Column.getColumn("IDMFSAMLResponseAttributeMapping", "APP_CONFIG_ID"), appConfigId, 0);
         attrMappingCriteria = attrMappingCriteria.and(new Criteria(Column.getColumn("IDMFSAMLResponseAttributeMapping", "DIRECTORY_TYPE_ID"), dirId, 0));
         DataObject attrMappingDO = persistence.get("IDMFSAMLResponseAttributeMapping", attrMappingCriteria);
         if (attrMappingDO.containsTable("IDMFSAMLResponseAttributeMapping")) {
            Iterator attrMappingItr = attrMappingDO.getRows("IDMFSAMLResponseAttributeMapping");

            while (attrMappingItr.hasNext()) {
               Row attrMappingRow = (Row)attrMappingItr.next();
               JSONObject attribData = new JSONObject();
               attribData.put(
                  "ATTRIBUTE_NAME", IDMAttributeHandler.getAttributeProps(dirId, (Long)attrMappingRow.get("ATTRIBUTE_ID")).optString("ATTRIBUTE_NAME", null)
               );
               attribData.put("APP_ATTRIBUTE_NAME", attrMappingRow.get("APP_ATTRIBUTE_NAME").toString());
               attribData.put("PRIORITY", attrMappingRow.get("PRIORITY"));
               samlResponseAttributesList.put(attribData);
            }
         } else if (appId != -1L && appConfigId == -1L) {
            DataObject samlPropsDO = persistence.get("IDMFSamlProps", new Criteria(Column.getColumn("IDMFSamlProps", "APP_ID"), appId, 0));
            if (samlPropsDO.containsTable("IDMFSamlProps")) {
               Row samlPropRow = samlPropsDO.getFirstRow("IDMFSamlProps");
               if (samlPropRow.get("ATTRIB_REQ_SAML_RESPONSE") != null && !samlPropRow.get("ATTRIB_REQ_SAML_RESPONSE").toString().equals("")) {
                  JSONObject respList = new JSONObject(samlPropRow.get("ATTRIB_REQ_SAML_RESPONSE").toString());
                  DataObject dirTypeDO = persistence.get(
                     "IDMFDirectoryTypes", new Criteria(Column.getColumn("IDMFDirectoryTypes", "DIRECTORY_TYPE_ID"), dirId, 0)
                  );
                  if (dirTypeDO.containsTable("IDMFDirectoryTypes")) {
                     int priority = 1;
                     Row dirTypeRow = dirTypeDO.getFirstRow("IDMFDirectoryTypes");
                     JSONArray attribList = respList.getJSONArray(dirTypeRow.get("TAG_NAME").toString());

                     for (int i = 0; i < attribList.length(); i++) {
                        JSONObject appAttributeList = attribList.getJSONObject(i);
                        JSONObject attribData = new JSONObject();
                        attribData.put("ATTRIBUTE_NAME", appAttributeList.optString("ATTRIBUTE_NAME", null));
                        attribData.put("APP_ATTRIBUTE_NAME", appAttributeList.optString("APP_ATTRIBUTE_NAME", null));
                        attribData.put("PRIORITY", priority);
                        samlResponseAttributesList.put(attribData);
                        priority++;
                     }
                  }
               }
            }
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting directory's SAML response attributes :: " + var17.getMessage(), (Throwable)var17);
      }

      return samlResponseAttributesList;
   }

   public static JSONObject getDefaultSAMLResponseAttributes(Long dirTypeId) {
      try {
         IDMAppAttributeInterface directoryAttributeHandler = IDMAttributeHandler.getAttributeHandlerImpl(dirTypeId);
         return directoryAttributeHandler.getDefReqSAMLRespAttributes();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var2);
         return null;
      }
   }

   public static boolean isAttributeMappedInSamlResponseAttrib(String directoryTagName, String attributeName) {
      boolean isMapped = false;

      try {
         Long dirTypeId = IDMAttributeHandler.getDirectoryTypeID(directoryTagName);
         Long attrId = IDMAttributeHandler.getAttributeID(dirTypeId, attributeName);
         if (attrId != null) {
            Criteria crit = new Criteria(Column.getColumn("IDMFSAMLResponseAttributeMapping", "DIRECTORY_TYPE_ID"), dirTypeId, 0);
            crit = crit.and(new Criteria(Column.getColumn("IDMFSAMLResponseAttributeMapping", "ATTRIBUTE_ID"), attrId, 0));
            DataObject obj = CommonUtil.getPersistenceLite().get("IDMFSAMLResponseAttributeMapping", crit);
            if (!obj.isEmpty()) {
               isMapped = true;
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.WARNING, "Exception in isAttributeMapped :: ", (Throwable)var7);
      }

      return isMapped;
   }

   public static void flushMappedSamlResponseAttribDetails(Long appConfigId, Long dirId) {
      Criteria c = null;

      try {
         c = new Criteria(Column.getColumn("IDMFSAMLResponseAttributeMapping", "APP_CONFIG_ID"), appConfigId, 0);
         c = c.and(new Criteria(Column.getColumn("IDMFSAMLResponseAttributeMapping", "DIRECTORY_TYPE_ID"), dirId, 0));
         CommonUtil.getPersistence(new boolean[0]).delete(c);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var4);
      }
   }

   public static JSONArray getSAMLSSOCertExpiringApps() {
      JSONArray expiringApplicationList = new JSONArray();

      try {
         SelectQuery appConfigQuery = new SelectQueryImpl(Table.getTable("IDMFAppConfig"));
         appConfigQuery.addSelectColumn(Column.getColumn("IDMFAppConfig", "*"));
         DataObject appConfigDO = CommonUtil.getPersistenceLite().get(appConfigQuery);
         if (!appConfigDO.isEmpty()) {
            Iterator appConfigItr = appConfigDO.getRows("IDMFAppConfig");
            JSONObject modules = IDMAppHandler.getModulesBit();
            Long samlSSOBit = modules.getLong("SAML_SSO");

            while (appConfigItr.hasNext()) {
               Row row = (Row)appConfigItr.next();
               long configuredModule = (Long)row.get("MODULES");
               if ((configuredModule & samlSSOBit) == samlSSOBit) {
                  long appConfigId = (Long)row.get("APP_CONFIG_ID");
                  String applicationName = (String)row.get("APPLICATION_NAME");
                  applicationName = IAMEncoder.encodeHTML(applicationName);
                  JSONObject certificateDetails = new JSONObject();
                  SelectQuery paramQuery = new SelectQueryImpl(Table.getTable("IDMFSamlConfigProps"));
                  paramQuery.addSelectColumn(Column.getColumn("IDMFSamlConfigProps", "*"));
                  paramQuery.setCriteria(new Criteria(Column.getColumn("IDMFSamlConfigProps", "APP_CONFIG_ID"), appConfigId, 0));
                  DataObject paramsDO = CommonUtil.getPersistenceLite().get(paramQuery);
                  if (!paramsDO.isEmpty()) {
                     Row samlConfigRow = paramsDO.getFirstRow("IDMFSamlConfigProps");
                     String shaMethod = (String)samlConfigRow.get("SHA_METHOD");
                     String certType = shaMethod.equalsIgnoreCase("SHA_1") ? "SAML_RSA_CERTIFICATE" : "SAML_RSA_CERTIFICATE_256";
                     String certificate = (String)samlConfigRow.get(certType);
                     fillCertificateDetails(certificate, certificateDetails);
                     LocalDate expiryDate = Instant.ofEpochMilli(certificateDetails.getLong("CERTIFICATE_EXPIRY_DATE_UNFORMATTED"))
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate();
                     LocalDate currentDate = LocalDate.now();
                     long daysUntilExpiry = ChronoUnit.DAYS.between(currentDate, expiryDate);
                     if (daysUntilExpiry == 7L || daysUntilExpiry == 3L || daysUntilExpiry == 0L) {
                        JSONObject applicationObj = new JSONObject();
                        applicationObj.put("APPLICATION_NAME", applicationName);
                        applicationObj.put("EXPIRY_DATE", certificateDetails.getString("CERTIFICATE_EXPIRY_DATE"));
                        expiringApplicationList.put(applicationObj);
                     }
                  }
               }
            }
         }
      } catch (Exception var24) {
         LOGGER.log(Level.SEVERE, "Exception in getSAMLSSOCertExpiringApps :: " + var24.getMessage());
      }

      return expiringApplicationList;
   }

   public static void addAssertionConsumerServiceURL(Long appConfigId, JSONArray uriArray) {
      try {
         clearAcsUrls(appConfigId);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

         for (int i = 0; i < uriArray.length(); i++) {
            JSONObject uri = uriArray.optJSONObject(i);
            if (!JSONUtil.isNullOrEmpty(uri) && !StringUtil.isNullOrEmpty(uri.getString("URL"))) {
               Row row = new Row("IDMFSAMLCallbackURLs");
               row.set("APP_CONFIG_ID", appConfigId);
               row.set("INDEX", uri.getInt("INDEX"));
               row.set("URL", uri.get("URL"));
               row.set("IS_DEFAULT", uri.optBoolean("IS_DEFAULT", false));
               dataObject.addRow(row);
            }
         }

         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occurred at addAssertionConsumerServiceURL: ", (Throwable)var6);
      }
   }

   public static void clearAcsUrls(Long appConfigId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFSAMLCallbackURLs", "APP_CONFIG_ID"), appConfigId, 0);
         criteria.and(new Criteria(Column.getColumn("IDMFSAMLCallbackURLs", "TYPE"), "ASSERTION_CONSUMER_SERVICE", 0));
         CommonUtil.getPersistence(new boolean[0]).delete(criteria);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Error Occurred at clearAcsUrls :: ", (Throwable)var2);
      }
   }

   public static JSONObject getAssertionConsumerServiceURL(Long appConfigId) {
      JSONObject assertionUris = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFSAMLCallbackURLs", "APP_CONFIG_ID"), appConfigId, 0);
         criteria.and(new Criteria(Column.getColumn("IDMFSAMLCallbackURLs", "TYPE"), "ASSERTION_CONSUMER_SERVICE", 0));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFSAMLCallbackURLs", criteria);
         if (!dataObject.isEmpty()) {
            JSONArray callbackUris = new JSONArray();
            Iterator<Row> rows = dataObject.getRows("IDMFSAMLCallbackURLs");
            int order = 0;

            while (rows.hasNext()) {
               Row row = rows.next();
               JSONObject urlObject = new JSONObject();
               urlObject.put("URL", row.get("URL"));
               urlObject.put("INDEX", row.get("INDEX"));
               urlObject.put("ORDER", ++order);
               callbackUris.put(urlObject);
            }

            assertionUris.put("ACS_URL", callbackUris);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Error occurred at getAssertionConsumerServiceURL: ", (Throwable)var9);
      }

      return assertionUris;
   }

   public static JSONObject getDefaultAssertionObject(JSONArray samlAssertionConfigProps) {
      return JSONUtil.isNullOrEmpty(samlAssertionConfigProps)
         ? null
         : IntStream.range(0, samlAssertionConfigProps.length())
            .<JSONObject>mapToObj(samlAssertionConfigProps::optJSONObject)
            .filter(Objects::nonNull)
            .filter(obj -> {
               return obj.optBoolean("IS_DEFAULT", false);
            })
            .findFirst()
            .orElse(null);
   }

   public static String validateAssertionConsumerServiceURL(
      Long appConfigId, String samlRequestAssertionConsumerServiceURL, Integer samlRequestAssertionConsumerServiceIndex
   ) throws SecurityException, DataAccessException {
      JSONObject samlAssertionConfigProps = getAssertionConsumerServiceURL(appConfigId);
      JSONArray assertionConsumerServiceURLs = samlAssertionConfigProps.optJSONArray("ACS_URL");
      boolean isACSValidationEnforced = IDMAPIFactory.getIdmApplicationsImpl().isACSValidationEnforcedForApp(appConfigId);
      if (!isACSValidationEnforced) {
         LOGGER.log(Level.WARNING, "ACS Validation is not enforced. Validation will proceed but no action will be taken.");
      }

      String validationResult = null;
      if (assertionConsumerServiceURLs == null) {
         LOGGER.log(Level.INFO, "SAML Request ACS URL is not configured for Application ID: {0}.Skipping validation", appConfigId);
         return samlRequestAssertionConsumerServiceURL;
      } else {
         Criteria criteria = new Criteria(Column.getColumn("IDMFSAMLCallbackURLs", "APP_CONFIG_ID"), appConfigId, 0);
         if (!StringUtil.isNullOrEmpty(samlRequestAssertionConsumerServiceURL)) {
            criteria = criteria.and(new Criteria(Column.getColumn("IDMFSAMLCallbackURLs", "URL"), samlRequestAssertionConsumerServiceURL, 0));
         } else if (samlRequestAssertionConsumerServiceIndex != null) {
            criteria = criteria.and(new Criteria(Column.getColumn("IDMFSAMLCallbackURLs", "INDEX"), samlRequestAssertionConsumerServiceIndex, 0));
         } else {
            LOGGER.log(Level.INFO, "SAML Request neither ACS_URL nor INDEX is provided in Authentication Request");
            criteria = new Criteria(Column.getColumn("IDMFSAMLCallbackURLs", "APP_CONFIG_ID"), appConfigId, 0)
               .and(new Criteria(Column.getColumn("IDMFSAMLCallbackURLs", "IS_DEFAULT"), true, 0));
         }

         criteria.and(new Criteria(Column.getColumn("IDMFSAMLCallbackURLs", "TYPE"), "ASSERTION_CONSUMER_SERVICE", 0));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFSAMLCallbackURLs", criteria);
         if (!dataObject.isEmpty()) {
            return (String)dataObject.getFirstRow("IDMFSAMLCallbackURLs").get("URL");
         } else {
            LOGGER.log(
               Level.INFO,
               "SAML Request ACS URL mismatch for Application ID: {0}. Provided URL: {1}",
               new Object[]{appConfigId, samlRequestAssertionConsumerServiceURL}
            );
            validationResult = "idmf.iamapps.sso.saml.error.sso_invalid_acsurl";
            if (isACSValidationEnforced && !StringUtil.isNullOrEmpty(validationResult)) {
               throw new SecurityException(validationResult);
            } else {
               return samlRequestAssertionConsumerServiceURL;
            }
         }
      }
   }
}
