package com.manageengine.adssp.server.configuration.mfa.endpoint;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.StringUtil.SecureRandomDRBGType;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.agent.AgentTaskExecutor;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.ZipUtility;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipOutputStream;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.io.FileUtils;
import org.apache.commons.validator.routines.InetAddressValidator;
import org.json.JSONArray;
import org.json.JSONObject;

public class RadiusMFAHandler {
   private static Logger logger = Logger.getLogger(RadiusMFAHandler.class.getName());
   public static final String RADIUS_MFA_TABLE = "SSPRADIUSMFAVerificationsSettings";
   private static final String RADIUS_MFA_APP_PREFIX = "RADIUS_MFA_";
   private static final String[] CHALLENGE_BASED_AUTHS = new String[]{
      "Mobile Authenticator",
      "MSAuthenticator",
      "ZohoOneAuthenticator",
      "YUBIKEY_AUTHENTICATOR",
      "TOTP_AUTH",
      "CustomTOTPAuthenticator",
      "Mail Authentication",
      "VerifyCodeSMS"
   };
   private static final Long[] CHALLENGE_BASED_AUTHIDS = new Long[]{
      MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID,
      MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.TOTP_VERIFICATION_ID,
      MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.MAIL_VERIFICATION_ID,
      MFAConfigurationHandler.SMS_VERIFICATION_ID
   };
   private static final String[] ONEWAY_AUTHS = new String[]{"PUSH_NOTIFICATION_AUTH", "FINGER_PRINT_AUTH"};
   private static final Long[] ONEWAY_AUTHIDS = new Long[]{MFAConfigurationHandler.PN_VERIFICATION_ID, MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID};
   public static final String VPN_MFA_AUDIT_TYPE = "adssp.reports.audit_report.user_attempts.type_vpn_login_text";
   public static final String NPSEXTENSION_LOCATION = System.getProperty("user.dir")
      + File.separator
      + ".."
      + File.separator
      + "resources"
      + File.separator
      + "Dependencies"
      + File.separator
      + "NPSExtension";
   private static final String RADIUS_DATA_TYPE_TABLE = "SSPRADIUSAttributesDataTypes";
   private static final String RADIUS_STANDARD_ATTRIBUTES_TABLE = "SSPRADIUSStandardAttributes";
   public static final String RADIUS_MFA_RESPONSE_ATTRIBUTES_TABLE = "SSPRADIUSMFAResponseAttributes";
   public static final String RADIUS_RESPONSE_ATTRIBUTES = "RADIUS_RESPONSE_ATTRIBUTES";

   public static JSONObject getRadiusMfaModeProps(Long policyId, JSONObject requestObject) {
      JSONObject mfaModuleProps = new JSONObject();

      try {
         mfaModuleProps.put("MFA_MODULE_NAME", "LOGIN");
         mfaModuleProps.put("MFA_ENDPOINT_NAME", "VPN");
         JSONObject mfaProps = new JSONObject();
         JSONObject mfaPolicyProps = MFAUtil.getRequiredPCValues(
            policyId,
            new JSONArray()
               .put("VPN_MFA_NO_OF_FACTORS")
               .put("VPN_MFA_SESSION_TIMEOUT")
               .put("VPN_MFA_BYPASS_NOTENROLLED")
               .put("VPN_MFA_VERIFICATION_MODE")
               .put("HIDE_CAPTCHA")
               .put("SKIP_CHOOSE_RECIPIENT")
               .put("VPN_MFA_SESSION_EXPIRY")
               .put("VPN_MFA_SESSION_EXPIRY_TIME"),
            "SSPSecurity"
         );
         Boolean isSecureLinkMode = mfaPolicyProps.optInt("VPN_MFA_VERIFICATION_MODE", 1) == 2;
         mfaProps.put("MFA_NO_OF_FACTORS", mfaPolicyProps.optInt("VPN_MFA_NO_OF_FACTORS", 1));
         mfaProps.put("TOTAL_NO_OF_FACTORS", mfaPolicyProps.optInt("VPN_MFA_NO_OF_FACTORS", 1));
         mfaProps.put("IS_FROM_TFA", true);
         mfaProps.put("HIDE_CAPTCHA", Long.MAX_VALUE);
         mfaProps.put("IS_GINA", false);
         mfaProps.put("OPERATION", "TWOFACTOR");
         mfaProps.put(
            "SESSION_EXPIRY_TIME",
            isSecureLinkMode
               ? (mfaPolicyProps.optString("VPN_MFA_SESSION_EXPIRY").equals("1") ? mfaPolicyProps.optString("VPN_MFA_SESSION_EXPIRY_TIME") : "-1")
               : mfaPolicyProps.optInt("VPN_MFA_SESSION_TIMEOUT", 2)
         );
         mfaProps.put("BYPASS_NOTENROLLED", mfaPolicyProps.optBoolean("VPN_MFA_BYPASS_NOTENROLLED"));
         mfaProps.put("IS_SECURE_LINK_MODE_ENABLED", isSecureLinkMode);
         mfaProps.put("ERROR_API", isSecureLinkMode ? requestObject.getString("CONTEXT_PATH") + "/SecureLinkMFAResponse.cc" : "errorRedirect");
         mfaProps.put("REDIRECT_TO", isSecureLinkMode ? requestObject.getString("CONTEXT_PATH") + "/SecureLinkMFAResponse.cc" : "successRedirect");
         mfaProps.put("HIDE_CAPTCHA", isSecureLinkMode ? mfaPolicyProps.get("HIDE_CAPTCHA") : Long.MAX_VALUE);
         mfaModuleProps.put("MFA_PROPS", mfaProps);
         JSONObject mfaClientProps = new JSONObject();
         mfaClientProps.put("VC_MAIL_NOTIFICATION_ID", 30L);
         mfaClientProps.put("VC_SMS_NOTIFICATION_ID", 31L);
         mfaClientProps.put("OPERATION", "TWOFACTOR");
         mfaClientProps.put("SKIP_CHOOSE_RECIPIENT", isSecureLinkMode ? mfaPolicyProps.optBoolean("SKIP_CHOOSE_RECIPIENT") : true);
         mfaClientProps.put("MFA_ACCESS_MODULE_NAME", "LOGIN");
         mfaModuleProps.put("MFA_CLIENT_PROPS", mfaClientProps);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "RadiusMFAHandler :: getRadiusMfaModeProps : Exception - ", (Throwable)var7);
      }

      return mfaModuleProps;
   }

   public static JSONArray getRadiusMfaConfiguration(Long policyId, JSONObject requestObject, boolean checkNonSup, boolean getOnlyEnabled) {
      JSONArray radiusMfaDetails = new JSONArray();

      try {
         radiusMfaDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, checkNonSup, "LOGIN", "VPN", getOnlyEnabled);
         if (!getOnlyEnabled) {
            JSONArray authArray = new JSONArray();

            for (int i = 0; i < radiusMfaDetails.length(); i++) {
               JSONObject authDetail = radiusMfaDetails.getJSONObject(i);
               authDetail.put("IS_NATIVE_MODE_SUPPORTED", isRADIUSSupportedAuth(authDetail.getLong("AUTHENTICATOR_ID")));
               authDetail.put("IS_SECURE_LINK_SUPPORTED", MFAConfigurationHandler.MAIL_VERIFICATION_ID != authDetail.getLong("AUTHENTICATOR_ID"));
               authArray.put(authDetail);
            }

            return authArray;
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "RadiusMFAHandler :: getRadiusMfaConfiguration : Exception - ", (Throwable)var8);
      }

      return radiusMfaDetails;
   }

   public static boolean isRadiusMFAEnabledForAnyPolicy(Long excludePolicyId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPMFASettings", "IS_ENABLED"), true, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAConstants.MFAAccessModule.VPN_LOGIN_MODULE_ID, 0));
         if (excludePolicyId != null) {
            criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), excludePolicyId, 1));
         }

         DataObject dataObject = DBUtil.getPersistenceLite().get("SSPMFASettings", criteria);
         return !dataObject.isEmpty();
      } catch (Exception var3) {
         var3.printStackTrace();
         return false;
      }
   }

   public static boolean isRADIUSSupportedAuth(Long authId) throws Exception {
      return isOneWayAuth(authId) || isChallengeBasedAuth(authId);
   }

   public static boolean isOneWayAuth(Long authId) throws Exception {
      return authId != null && Arrays.asList(ONEWAY_AUTHIDS).contains(authId);
   }

   public static boolean isChallengeBasedAuth(String authName) throws Exception {
      return authName != null && Arrays.asList(CHALLENGE_BASED_AUTHS).contains(authName);
   }

   public static boolean isChallengeBasedAuth(Long authId) throws Exception {
      return authId != null && Arrays.asList(CHALLENGE_BASED_AUTHIDS).contains(authId);
   }

   public static String getSecretKey(String radiusApp, boolean generateIfNotExists) {
      try {
         if (!StringUtil.isEmpty(radiusApp)) {
            String tableName = "SSPProtectedAppAPIs";
            Criteria criteria = new Criteria(Column.getColumn("SSPProtectedAppAPIs", "APP_NAME"), radiusApp, 0);
            DataObject dataObject = DBUtil.getDataObject("SSPProtectedAppAPIs", criteria);
            if (dataObject.isEmpty() && generateIfNotExists) {
               logger.log(Level.SEVERE, "RadiusMFAHandler :: getSecretKey : Generating new API secret key for " + radiusApp);
               String secretKey = StrUtil.generateUniqueCode(
                  40, "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789", SecureRandomDRBGType.CTR_DRBG
               );
               Row row = new Row("SSPProtectedAppAPIs");
               row.set("APP_NAME", radiusApp);
               row.set("SECRET_KEY", secretKey);
               dataObject.addRow(row);
               DBUtil.getPersistenceLite().add(dataObject);
               dataObject = DBUtil.getDataObject("SSPProtectedAppAPIs", criteria);
            }

            if (!dataObject.isEmpty()) {
               Row row = dataObject.getFirstRow("SSPProtectedAppAPIs");
               return (String)row.get("SECRET_KEY");
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "RadiusMFAHandler :: getSecretKey : Exception - ", (Throwable)var7);
      }

      return null;
   }

   public static String getRadiusMFAAppName(String radiusApp) {
      return "RADIUS_MFA_" + radiusApp;
   }

   public static String getUserAttemptAuditType(String radiusApp) {
      return "adssp.reports.audit_report.user_attempts.type_vpn_login_text";
   }

   public static String getAuditAccessMode(String radiusApp) {
      return "RadiusApp_VPN";
   }

   public static void downloadNPSExtension(HttpServletResponse response) throws Exception {
      BufferedReader reader = null;
      FileWriter writer = null;
      ByteArrayOutputStream baos = null;
      ZipOutputStream zipos = null;

      try {
         JSONObject accessURLProps = AccessURLHandler.getAccessURLProperties();
         String secretKey = getSecretKey(getRadiusMFAAppName("VPN"), true);
         Boolean restrictBadCert = (Boolean)AgentSchedulerHandler.getCustomPropValue("RESTRICT_BAD_CERT");
         restrictBadCert = restrictBadCert != null ? restrictBadCert : true;
         Boolean bypassConnErr = (Boolean)AgentSchedulerHandler.getCustomPropValue("VPN_MFA_BYPASS_CONNECTIONERROR");
         bypassConnErr = bypassConnErr != null ? bypassConnErr : false;
         String version = AgentTaskExecutor.getAgentVersion("npsextension");
         Map<String, String> npsExtProps = new HashMap<>();
         npsExtProps.put("%ServerName%", accessURLProps.optString("SERVER_NAME", null));
         npsExtProps.put("%ServerPortNo%", accessURLProps.optString("PORT_NO", null));
         npsExtProps.put("%ServerContextPath%", accessURLProps.optString("CONTEXT", ""));
         npsExtProps.put("%SecretKey%", secretKey);
         npsExtProps.put("%MfaStatus%", String.valueOf(isRadiusMFAEnabledForAnyPolicy(null)));
         npsExtProps.put("%RadiusApp%", "VPN");
         npsExtProps.put("%ServerSSLValidation%", restrictBadCert.toString());
         npsExtProps.put("%BypassMFAOnConnectionError%", bypassConnErr.toString());
         npsExtProps.put("%ExtensionVersion%", version);
         File tempDir = new File(FileUtil.WEBAPP_HOME + File.separator + "temp");
         if (!tempDir.exists()) {
            tempDir.mkdirs();
         }

         File tempNpsDir = new File(tempDir.getAbsolutePath() + File.separator + "NpsExtension");
         if (tempNpsDir.exists()) {
            tempNpsDir.delete();
         }

         tempNpsDir.mkdirs();
         File npsExtLibrary = new File(
            System.getProperty("user.dir")
               + File.separator
               + ".."
               + File.separator
               + "lib"
               + File.separator
               + "native"
               + File.separator
               + "AdsspNpsExtension.dll"
         );
         File npsExtSetupScript = new File(NPSEXTENSION_LOCATION + File.separator + "setupNpsExtension.ps1");
         File npsExtTempSetupScript = new File(tempNpsDir.getAbsolutePath() + File.separator + "setupNpsExtension.ps1");
         FileUtils.copyFile(npsExtSetupScript, npsExtTempSetupScript);
         reader = new BufferedReader(new FileReader(npsExtTempSetupScript));
         String line = reader.readLine();

         StringBuilder scriptConterBuilder;
         for (scriptConterBuilder = new StringBuilder(""); line != null; line = reader.readLine()) {
            scriptConterBuilder.append(line);
            scriptConterBuilder.append(System.lineSeparator());
         }

         reader.close();
         String scriptContent = scriptConterBuilder.toString();

         for (Entry<String, String> prop : npsExtProps.entrySet()) {
            String key = prop.getKey();
            String value = prop.getValue();
            scriptContent = scriptContent.replaceAll(key, value == null ? "" : value);
         }

         writer = new FileWriter(npsExtTempSetupScript);
         writer.write(scriptContent);
         writer.flush();
         writer.close();
         baos = new ByteArrayOutputStream();
         zipos = new ZipOutputStream(baos);
         ZipUtility.compressFiles("AdsspNpsExtension", zipos, new File[]{npsExtLibrary, npsExtTempSetupScript});
         zipos.close();
         byte[] zipBytes = baos.toByteArray();
         response.setHeader("Content-Disposition", "attachment; filename=\"AdsspNpsExtension.zip\"");
         response.setContentType("application/zip");
         response.setContentLength(zipBytes.length);
         response.getOutputStream().write(zipBytes);
         response.flushBuffer();
      } catch (Exception var26) {
         logger.log(Level.SEVERE, "RadiusMFAHandler :: downloadNPSExtension : Exception - ", (Throwable)var26);
      } finally {
         CommonUtil.closeResources(reader, writer, zipos, baos);
      }
   }

   public static JSONObject getRadiusResponseAttributes(Long policyId) throws Exception {
      JSONObject radiusMFAResponseAttributes = new JSONObject();

      try {
         JSONArray responseAttributesArray = new JSONArray();
         String vendorId = null;
         SelectQuery selectQuery = new SelectQueryImpl(new Table("SSPRADIUSMFAResponseAttributes"));
         Criteria criteria = new Criteria(Column.getColumn("SSPRADIUSMFAResponseAttributes", "POLICY_ID"), policyId, 0);
         selectQuery.setCriteria(criteria);
         selectQuery.addSelectColumn(Column.getColumn("SSPRADIUSMFAResponseAttributes", "*"));
         selectQuery.addSelectColumn(Column.getColumn("SSPRADIUSStandardAttributes", "*"));
         selectQuery.addSelectColumn(Column.getColumn("SSPRADIUSAttributesDataTypes", "*"));
         Join join = new Join(
            "SSPRADIUSMFAResponseAttributes", "SSPRADIUSStandardAttributes", new String[]{"STANDARD_ATTRIBUTE_ID"}, new String[]{"ATTRIBUTE_ID"}, 1
         );
         Join join1 = new Join("SSPRADIUSMFAResponseAttributes", "SSPRADIUSAttributesDataTypes", new String[]{"DATA_TYPE_ID"}, new String[]{"DATA_TYPE_ID"}, 1);
         selectQuery.addJoin(join);
         selectQuery.addJoin(join1);
         DataObject dataObject = DBUtil.getPersistenceLite().get(selectQuery);
         if (dataObject != null && !dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("SSPRADIUSMFAResponseAttributes");

            while (iterator.hasNext()) {
               JSONObject responseAttributes = new JSONObject();
               Row row = (Row)iterator.next();
               Criteria criteria1 = new Criteria(Column.getColumn("SSPRADIUSStandardAttributes", "ATTRIBUTE_ID"), row.get("STANDARD_ATTRIBUTE_ID"), 0);
               Criteria criteria2 = new Criteria(Column.getColumn("SSPRADIUSAttributesDataTypes", "DATA_TYPE_ID"), row.get("DATA_TYPE_ID"), 0);
               responseAttributes.put("DATA_TYPE", dataObject.getRow("SSPRADIUSAttributesDataTypes", criteria2).get("DATA_TYPE_NAME"));
               responseAttributes.put("ATTRIBUTE_VALUE", row.get("ATTRIBUTE_VALUE"));
               responseAttributes.put("IS_VENDOR_SPECIFIC_ATTRIBUTE", row.get("IS_VENDOR_SPECIFIC_ATTRIBUTE"));
               if (Boolean.parseBoolean(row.get("IS_VENDOR_SPECIFIC_ATTRIBUTE").toString())) {
                  vendorId = row.get("VENDOR_ID").toString();
                  responseAttributes.put("ATTRIBUTE_NUMBER", row.get("VENDOR_ASSIGNED_ATTRIBUTE_NUMBER"));
               } else {
                  responseAttributes.put("ATTRIBUTE_NUMBER", dataObject.getRow("SSPRADIUSStandardAttributes", criteria1).get("ATTRIBUTE_NUMBER"));
               }

               responseAttributesArray.put(responseAttributes);
            }
         }

         radiusMFAResponseAttributes.put("VENDOR_ID", vendorId);
         radiusMFAResponseAttributes.put("RADIUS_RESPONSE_ATTRIBUTES", responseAttributesArray);
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "RadiusMFAHandler :: getRadiusMFAResponseAttributes : Exception - ", (Throwable)var14);
      }

      return radiusMFAResponseAttributes;
   }

   private static JSONObject getRadiusStandardAttributesMeta() {
      JSONObject radiusStandardAttributes = new JSONObject();

      try {
         DataObject dataObject = DBUtil.getDataObject("SSPRADIUSStandardAttributes", null, PersistenceFactory.SSPPersistenceBean.Cached);
         Iterator iterator = dataObject.getRows("SSPRADIUSStandardAttributes");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            radiusStandardAttributes.put(row.get("ATTRIBUTE_NUMBER").toString(), row.get("ATTRIBUTE_ID"));
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "RadiusMFAHandler :: getRadiusStandardAttributesMeta : Exception - ", (Throwable)var4);
      }

      return radiusStandardAttributes;
   }

   private static JSONObject getRadiusDataTypesMeta() {
      JSONObject radiusDataTypes = new JSONObject();

      try {
         DataObject dataObject = DBUtil.getDataObject("SSPRADIUSAttributesDataTypes", null, PersistenceFactory.SSPPersistenceBean.Cached);
         Iterator iterator = dataObject.getRows("SSPRADIUSAttributesDataTypes");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            radiusDataTypes.put(row.get("DATA_TYPE_NAME").toString(), row.get("DATA_TYPE_ID"));
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "RadiusMFAHandler :: getRadiusDataTypesMeta : Exception - ", (Throwable)var4);
      }

      return radiusDataTypes;
   }

   public static void setRadiusMfaResponseAttributes(Long policyId, JSONObject radiusAttributeData) throws Exception {
      JSONArray radiusMFAResponseAttributes = new JSONArray();
      ArrayList<Integer> standardAttributeList = new ArrayList<>();
      ArrayList<Integer> vsAttributeList = new ArrayList<>();
      JSONObject radiusStandardAttributes = getRadiusStandardAttributesMeta();
      JSONObject radiusDataTypes = getRadiusDataTypesMeta();
      JSONArray responseAttributesArray = radiusAttributeData.optJSONArray("RADIUS_RESPONSE_ATTRIBUTES");
      long vendorId = radiusAttributeData.optLong("VENDOR_ID");
      if (responseAttributesArray != null) {
         if (responseAttributesArray.length() > 20) {
            throw new Exception("Maximum Attribute array size is greater than 20");
         }

         for (Object responseAttribute : responseAttributesArray) {
            JSONObject responseAttributes = (JSONObject)responseAttribute;
            if (responseAttributes.optBoolean("IS_VENDOR_SPECIFIC_ATTRIBUTE")) {
               if (vsAttributeList.contains(responseAttributes.optInt("ATTRIBUTE_NUMBER"))) {
                  throw new Exception("Attributes already exists");
               }

               if (vendorId <= 0L || !radiusAttributeData.has("VENDOR_ID")) {
                  throw new Exception("Not a valid vendor id");
               }

               vsAttributeList.add(responseAttributes.optInt("ATTRIBUTE_NUMBER"));
               responseAttributes.put("ATTRIBUTE_ID", radiusStandardAttributes.optInt("26"));
            } else {
               if (!radiusStandardAttributes.has(responseAttributes.optString("ATTRIBUTE_NUMBER")) || responseAttributes.optInt("ATTRIBUTE_NUMBER") == 26) {
                  throw new Exception("Not a RADIUS supported attribute number");
               }

               if (standardAttributeList.contains(responseAttributes.optInt("ATTRIBUTE_NUMBER"))) {
                  throw new Exception("Attributes already exists");
               }

               standardAttributeList.add(responseAttributes.optInt("ATTRIBUTE_NUMBER"));
               responseAttributes.put("ATTRIBUTE_ID", radiusStandardAttributes.optInt(responseAttributes.optString("ATTRIBUTE_NUMBER")));
            }

            String var13 = responseAttributes.optString("DATA_TYPE");
            switch (var13) {
               case "string":
                  if (responseAttributes.optString("ATTRIBUTE_VALUE").isEmpty()) {
                     throw new Exception("Invalid attribute value");
                  }
                  break;
               case "integer":
               case "enumeration":
                  if (responseAttributes.optLong("ATTRIBUTE_VALUE") <= 0L
                     || responseAttributes.optString("ATTRIBUTE_VALUE").length() > 10
                     || responseAttributes.optLong("ATTRIBUTE_VALUE") > 4294967295L) {
                     throw new Exception("Invalid attribute value");
                  }
                  break;
               case "ipv4address":
                  InetAddressValidator inetAddressValidatorx = InetAddressValidator.getInstance();
                  if (!inetAddressValidatorx.isValidInet4Address(responseAttributes.optString("ATTRIBUTE_VALUE"))) {
                     throw new Exception("Invalid attribute value");
                  }
                  break;
               case "ipv6address":
                  InetAddressValidator inetAddressValidator = InetAddressValidator.getInstance();
                  if (!inetAddressValidator.isValidInet6Address(responseAttributes.optString("ATTRIBUTE_VALUE"))) {
                     throw new Exception("Invalid attribute value");
                  }
                  break;
               default:
                  throw new Exception("Not a RADIUS supported data type");
            }

            responseAttributes.put("DATA_TYPE_ID", radiusDataTypes.optLong(responseAttributes.optString("DATA_TYPE")));
            radiusMFAResponseAttributes.put(responseAttributes);
         }

         setRadiusMFAResponseAttributes(policyId, vendorId, radiusMFAResponseAttributes);
      }
   }

   private static void setRadiusMFAResponseAttributes(Long policyId, Long vendorId, JSONArray radiusMFAResponseAttributes) throws Exception {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPRADIUSMFAResponseAttributes", "POLICY_ID"), policyId, 0);
         DBUtil.getPersistence().delete(criteria);
         DataObject dataObject = DBUtil.getPersistence().constructDataObject();

         for (Object responseAttribute : radiusMFAResponseAttributes) {
            JSONObject responseAttributes = (JSONObject)responseAttribute;
            Row row = new Row("SSPRADIUSMFAResponseAttributes");
            row.set("POLICY_ID", policyId);
            row.set("STANDARD_ATTRIBUTE_ID", responseAttributes.optLong("ATTRIBUTE_ID"));
            row.set("DATA_TYPE_ID", responseAttributes.optLong("DATA_TYPE_ID"));
            if (responseAttributes.optBoolean("IS_VENDOR_SPECIFIC_ATTRIBUTE")) {
               row.set("IS_VENDOR_SPECIFIC_ATTRIBUTE", true);
               row.set("VENDOR_ID", vendorId);
               row.set("VENDOR_ASSIGNED_ATTRIBUTE_NUMBER", responseAttributes.optLong("ATTRIBUTE_NUMBER"));
            }

            row.set("ATTRIBUTE_VALUE", responseAttributes.optString("ATTRIBUTE_VALUE"));
            dataObject.addRow(row);
         }

         DBUtil.getPersistence().update(dataObject);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "RadiusMFAHandler :: setRadiusMFAResponseAttributes : Exception  - ", (Throwable)var9);
      }
   }

   public static JSONArray getResponseAttributesForMFA(Long policyId) throws Exception {
      JSONArray radiusMFAResponseAttributes = new JSONArray();

      try {
         JSONArray colNames = new JSONArray().put("IS_RADIUS_RESPONSE_ATTRIBUTES_CONFIGURED");
         JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
         if (colValues.optBoolean("IS_RADIUS_RESPONSE_ATTRIBUTES_CONFIGURED")) {
            SelectQuery selectQuery = new SelectQueryImpl(new Table("SSPRADIUSMFAResponseAttributes"));
            Criteria criteria = new Criteria(Column.getColumn("SSPRADIUSMFAResponseAttributes", "POLICY_ID"), policyId, 0);
            selectQuery.setCriteria(criteria);
            selectQuery.addSelectColumn(Column.getColumn("SSPRADIUSMFAResponseAttributes", "*"));
            selectQuery.addSelectColumn(Column.getColumn("SSPRADIUSStandardAttributes", "*"));
            selectQuery.addSelectColumn(Column.getColumn("SSPRADIUSAttributesDataTypes", "*"));
            Join join = new Join(
               "SSPRADIUSMFAResponseAttributes", "SSPRADIUSStandardAttributes", new String[]{"STANDARD_ATTRIBUTE_ID"}, new String[]{"ATTRIBUTE_ID"}, 1
            );
            Join join1 = new Join(
               "SSPRADIUSMFAResponseAttributes", "SSPRADIUSAttributesDataTypes", new String[]{"DATA_TYPE_ID"}, new String[]{"DATA_TYPE_ID"}, 2
            );
            selectQuery.addJoin(join);
            selectQuery.addJoin(join1);
            DataObject dataObject = DBUtil.getPersistenceLite().get(selectQuery);
            if (dataObject != null && !dataObject.isEmpty()) {
               Iterator iterator = dataObject.getRows("SSPRADIUSMFAResponseAttributes");

               while (iterator.hasNext()) {
                  JSONObject responseAttributes = new JSONObject();
                  Row row = (Row)iterator.next();
                  Criteria criteria1 = new Criteria(Column.getColumn("SSPRADIUSStandardAttributes", "ATTRIBUTE_ID"), row.get("STANDARD_ATTRIBUTE_ID"), 0);
                  responseAttributes.put("attribute_id", dataObject.getRow("SSPRADIUSStandardAttributes", criteria1).get("ATTRIBUTE_NUMBER"));
                  Criteria criteria2 = new Criteria(Column.getColumn("SSPRADIUSAttributesDataTypes", "DATA_TYPE_ID"), row.get("DATA_TYPE_ID"), 0);
                  responseAttributes.put("data_type", dataObject.getRow("SSPRADIUSAttributesDataTypes", criteria2).get("DATA_TYPE_NAME"));
                  responseAttributes.put("attribute_value", row.get("ATTRIBUTE_VALUE"));
                  if (Boolean.parseBoolean(row.get("IS_VENDOR_SPECIFIC_ATTRIBUTE").toString())) {
                     responseAttributes.put("vendor_id", row.get("VENDOR_ID").toString());
                     responseAttributes.put("vendor_assigned_attribute_number", row.get("VENDOR_ASSIGNED_ATTRIBUTE_NUMBER"));
                  }

                  radiusMFAResponseAttributes.put(responseAttributes);
               }
            } else {
               logger.log(Level.SEVERE, "RadiusMFAHandler :: getNPSResponseAttributes : Exception - Unable to retrieve configured radius attributes");
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "RadiusMFAHandler :: getNPSResponseAttributes : Exception - ", (Throwable)var14);
      }

      return radiusMFAResponseAttributes;
   }
}
