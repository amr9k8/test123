package com.manageengine.adssp.server.mfa.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.adssp.server.util.file.ImageUtil;
import java.io.File;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Base32;
import org.json.JSONArray;
import org.json.JSONObject;

public class TOTPUtil {
   private static Logger logger = Logger.getLogger(TOTPUtil.class.getName());
   public static final Long[] DIGITS_POWER = new Long[]{1L, 10L, 100L, 1000L, 10000L, 100000L, 1000000L, 10000000L, 100000000L};
   public static final String LOGO_LOCATION = FileUtil.WEBAPP_HOME
      + File.separator
      + "images"
      + File.separator
      + "logos"
      + File.separator
      + "totp"
      + File.separator;
   public static final String LOGO_RELATIVE_PATH = "images" + File.separator + "logos" + File.separator + "totp" + File.separator;
   public static final int DEFAULT_TOTP_AUTH_VARIANCE = 4;
   public static final int MAX_ALLOWED_VARIANCE = 4;
   public static final int MAX_TOTP_EXPIRY_TIME = 60;
   public static final int MIN_ALLOWED_VARIANCE = 1;
   public static final String TOTP_USER_PREFIX_SUFIX = "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]";
   public static final String TOTP_USER_PREFIX_SUFIX_LABEL = "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]";
   public static final String TOTP_USER_INFIX = "[\"%\\\\%\",\"%@%\",\"%%\"]";
   public static final String TOTP_USER_INFIX_LABEL = "[\"\\\\\",\"@\",\"EMPTY\"]";

   public static JSONObject getKey(String loginName, String domainName, JSONObject configDetails, ADSSPResourceBundle rb) {
      JSONObject jObject = new JSONObject();

      try {
         String issuer = rb.getString("adssp.mobile.auth.issuer");
         String issuerTitle = rb.getString("adssp.mobile.auth.issuer_title");
         String algorithm = configDetails.optString("ALGORITHM_TYPE", null);
         int period = configDetails.getInt("EXPIRY_TIME");
         int digits = configDetails.getInt("DIGITS");
         byte[] buffer = new byte[20];
         new SecureRandom().nextBytes(buffer);
         String secret = new String(new Base32().encode(buffer));
         jObject.put("AUTH_SECRET_KEY", secret);
         String accountName = URLEncoder.encode(configDetails.optString("ISSUER_ACCOUNT_NAME", loginName), StandardCharsets.UTF_8.toString());
         String secretkey = "otpauth://totp/"
            + issuer.trim()
            + ":"
            + accountName
            + "?secret="
            + secret
            + "&issuer="
            + issuerTitle
            + "&algorithm="
            + algorithm
            + "&period="
            + period
            + "&digits="
            + digits;
         secretkey = secretkey.replace(" ", "%20");
         String qrCodeImage = ImageUtil.getQRImageAsBase64String(secretkey, 320);
         jObject.put("AUTH_QR_CODE_STRING", qrCodeImage);
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return jObject;
   }

   public static String getCode(byte[] secret, long timeUnit, String algorithm, int codeDigits) throws NoSuchAlgorithmException, InvalidKeyException {
      ByteBuffer buffer = ByteBuffer.allocate(8);
      buffer.putLong(timeUnit);
      byte[] timeBytes = buffer.array();
      Mac hmac = Mac.getInstance("Hmac" + algorithm);
      SecretKeySpec macKey = new SecretKeySpec(secret, "RAW");
      hmac.init(macKey);
      byte[] hash = hmac.doFinal(timeBytes);
      int offset = hash[hash.length - 1] & 15;
      long truncatedHash = hash[offset] & 127;

      for (int i = 1; i < 4; i++) {
         truncatedHash <<= 8;
         truncatedHash |= hash[offset + i] & 255;
      }

      String otp = String.valueOf(truncatedHash % DIGITS_POWER[codeDigits]);

      while (otp.length() < codeDigits) {
         otp = "0" + otp;
      }

      return otp;
   }

   public static String parseSecretKey(String key) {
      StringBuilder secretKey = new StringBuilder();

      for (int i = 0; i < key.length(); i++) {
         if (i % 4 == 0) {
            secretKey.append(" ");
         }

         secretKey.append(key.charAt(i));
      }

      return secretKey.toString();
   }

   public static boolean verifyCode(String secret, String code, long time, JSONObject configDetails) throws Exception {
      int timeStep = configDetails.getInt("EXPIRY_TIME");
      String varianceStr = ADSSPPersUtil.getSyMParameter("TOTP_AUTH_VARIANCE");
      int variance = varianceStr != null ? getVariance(Integer.valueOf(varianceStr)) : 4;
      long timeUnit = time / 1000L / timeStep;
      byte[] secretBytes = new Base32().decode(secret);

      for (int i = -variance; i <= variance; i++) {
         if (code.equals(getCode(secretBytes, timeUnit + i, configDetails.optString("ALGORITHM_TYPE", null), configDetails.getInt("DIGITS")))) {
            configDetails.put("VERIFIED_TIME_STAMP", time + timeStep * i * 1000);
            return true;
         }
      }

      return false;
   }

   public static String getRegisteredKey(Long loginId, String tableName) {
      try {
         JSONObject values = DBUtil.getColumnsValue(tableName, new String[]{"SECRET_KEY"}, new Criteria(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0));
         if (values != null) {
            return values.optString("SECRET_KEY", null);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return null;
   }

   public static boolean removeEnrollment(Long loginId, String tableName, Long authId) {
      try {
         DBUtil.delete(tableName, "LOGIN_ID", loginId, 0);
         EnrollmentHandler.removeRegistered(loginId, authId);
         Long[] loginIds = new Long[]{loginId};
         clearUsedTOTPBuffer(loginIds, authId);
         return true;
      } catch (Exception var4) {
         var4.printStackTrace();
         return false;
      }
   }

   public static void validateTOTP(String secretKey, JSONObject requestObject, JSONObject responseObject, Long policyId) throws Exception {
      String status = "success";
      String statusMsg = "adssp.common.text.success";
      String strCode = requestObject.optString("AUTH_CODE", "");
      Long time = System.currentTimeMillis();
      JSONObject configDetails = getConfigurationDetails(policyId, requestObject.getLong("AUTH_ID"));
      Boolean isHardwareToken = configDetails.optBoolean("IS_HARDWARE_TOKEN");
      if (!strCode.isEmpty()) {
         try {
            HttpSession session = (HttpSession)requestObject.get("SESSION");
            String varianceStr = ADSSPPersUtil.getSyMParameter("TOTP_AUTH_VARIANCE");
            int variance = varianceStr != null ? getVariance(Integer.valueOf(varianceStr)) : 4;
            Long loginId = requestObject.optLong("LOGIN_ID");
            Long factorConfigId = requestObject.optLong("AUTH_ID");
            boolean isValid = verifyCode(secretKey, strCode, time, configDetails);
            if (isValid) {
               if (!isTOTPUsed(strCode, variance, time, configDetails.optInt("EXPIRY_TIME"), loginId, factorConfigId, configDetails.optLong("CONFIG_ID"))) {
                  addUsedTOTPToBuffer(loginId, factorConfigId, configDetails.optLong("CONFIG_ID"), configDetails.optLong("VERIFIED_TIME_STAMP"), strCode);
               } else {
                  status = "error";
                  statusMsg = "adssp.domain_user.enrollment.auth.alert_used_totp";
               }
            } else {
               status = "error";
               if (!isHardwareToken) {
                  statusMsg = "adssp.domain_user.enrollment.totp_auth.invalid_code";
               } else {
                  statusMsg = "adssp.domain_user.enrollment.totp_auth.hardware_totp.invalid_code";
               }
            }
         } catch (NumberFormatException var16) {
            status = "error";
            statusMsg = "adssp.mfa.domain_user.mobile_app_authenticator.enter_code_here";
         } catch (Exception var17) {
            logger.log(Level.INFO, var17.getMessage());
            status = "error";
            statusMsg = "adssp.mfa.domain_user.mobile_app_authenticator.exception_occured";
         }
      } else {
         status = "error";
         statusMsg = "adssp.mfa.domain_user.mobile_app_authenticator.enter_code_here";
      }

      responseObject.put("STATUS", status);
      responseObject.put("MESSAGE", statusMsg);
   }

   public static void addEnrollment(Long loginId, String secretKey, String tableName, Long authId) {
      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0);
         DataObject dobj = DBUtil.getDataObject(tableName, crit);
         if (dobj.isEmpty()) {
            Row r = new Row(tableName);
            r.set("LOGIN_ID", loginId);
            r.set("SECRET_KEY", secretKey);
            dobj.addRow(r);
            DBUtil.getPersistenceLite().add(dobj);
         } else {
            Row r = dobj.getFirstRow(tableName);
            r.set("SECRET_KEY", secretKey);
            dobj.updateRow(r);
            DBUtil.getPersistenceLite().update(dobj);
         }

         EnrollmentHandler.register(loginId, authId, System.currentTimeMillis());
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void removeEnrollment(String domainName, String[] users, boolean isIN, Long loginId, String tableName, String columnName, Long authId) throws Exception {
      DerivedColumn derivedColumnLoginId = MFAUtil.getDerivedColumnForDisenrollment(domainName, users, loginId);
      int queryConstant = isIN ? 8 : 9;
      Criteria criteria = new Criteria(Column.getColumn(tableName, columnName), derivedColumnLoginId, queryConstant);
      DataAccess.delete(criteria);
      EnrollmentHandler.removeRegistered(derivedColumnLoginId, authId, isIN);
      Long[] loginIds = UserUtil.getLoginIds(users, domainName);
      clearUsedTOTPBuffer(loginIds, authId);
   }

   public static JSONObject getConfigurationDetails(Long policyId, Long authId, Boolean... setDefault) {
      JSONObject configDetails = new JSONObject();

      try {
         if (Arrays.asList(MFAConfigurationHandler.TOTP_BASED_MFA_METHODS).contains(authId)) {
            configDetails = MFAConfigurationHandler.getServerProps(authId, policyId, "SSPCustomTOTPConfiguration");
            if (configDetails.optBoolean("IS_NOT_CONFIGURED_FOR_POLICY")) {
               Long technicianPolicyId = PolicyHandler.getTechnicianPolicyID();
               Long localUserPolicyId = PolicyHandler.getLocalUserPolicyID();
               Long configID = configDetails.optLong("CONFIG_ID", 0L);
               Criteria configIDcriteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "CONFIG_ID"), configID, 0);
               Criteria technicianPolicyCriteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), technicianPolicyId, 0);
               Criteria localUserPolicyCriteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), localUserPolicyId, 0);
               Criteria authCriteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), authId, 0);
               if ((policyId.equals(technicianPolicyId) || policyId.equals(localUserPolicyId))
                  && !DBUtil.isRowExist(
                     "SSPAuthConfigVsPolicies",
                     (policyId.equals(technicianPolicyId) ? technicianPolicyCriteria : localUserPolicyCriteria).and(configIDcriteria).and(authCriteria)
                  )) {
                  configDetails = new JSONObject();
               } else if (!policyId.equals(technicianPolicyId) && !policyId.equals(localUserPolicyId)) {
                  if (configDetails.has("CONFIG_ID")) {
                     if (DBUtil.isRowExist("SSPAuthConfigVsPolicies", technicianPolicyCriteria.and(configIDcriteria))
                        || DBUtil.isRowExist("SSPAuthConfigVsPolicies", localUserPolicyCriteria.and(configIDcriteria))) {
                        Long resultPolicyId = (Long)DBUtil.getColumnValue(
                           "SSPAuthConfigVsPolicies",
                           "POLICY_ID",
                           authCriteria.and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), technicianPolicyId, 1))
                              .and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), localUserPolicyId, 1))
                        );
                        configDetails = resultPolicyId != null
                           ? MFAConfigurationHandler.getServerProps(authId, resultPolicyId, "SSPCustomTOTPConfiguration")
                           : new JSONObject();
                     }
                  } else {
                     configDetails = new JSONObject();
                  }
               }
            }
         }

         if (configDetails.length() <= 0 && setDefault.length == 0) {
            configDetails.put("ALGORITHM_TYPE", "SHA1");
            configDetails.put("DIGITS", 6);
            configDetails.put("EXPIRY_TIME", 30);
            configDetails.put("IS_HARDWARE_TOKEN", false);
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return configDetails;
   }

   public static String getAccountName(String accountName, String domainName, String loginName) throws Exception {
      try {
         if (CommonUtil.isADSSPDomain(domainName)) {
            accountName = loginName + "@" + "ADSelfServicePlus";
         } else {
            if (accountName.toLowerCase().contains("domainDNSName%".toLowerCase())) {
               String domainDNSName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DNS_NAME");
               accountName = accountName.replace("%domainDNSName%", domainDNSName.toLowerCase());
               accountName = accountName.replace("%capsDomainDNSName%", domainDNSName.toUpperCase());
            }

            if (accountName.toLowerCase().contains("domainFlatName%".toLowerCase())) {
               String domainFlatName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_FLAT_NAME");
               accountName = accountName.replace("%domainFlatName%", domainFlatName.toLowerCase());
               accountName = accountName.replace("%capsDomainFlatName%", domainFlatName.toUpperCase());
            }

            if (accountName.toLowerCase().contains("userName%".toLowerCase())) {
               accountName = accountName.replace("%userName%", loginName.toLowerCase());
               accountName = accountName.replace("%capsUserName%", loginName.toUpperCase());
            }

            if (accountName.toLowerCase().contains("userPrincipalName%".toLowerCase())) {
               Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
               ArrayList<String> attrList = new ArrayList<>();
               String userPrincipalName = "";
               attrList.add("userPrincipalName");
               Properties userDetails = UserUtil.getObjValList(loginName, properties, attrList);
               if (userDetails.get("userPrincipalName") != null) {
                  userPrincipalName = (String)((ArrayList)userDetails.get("userPrincipalName")).get(0);
               }

               if ("".equals(userPrincipalName)) {
                  throw new Exception("adssp.login.tfa.duoweb_username_error");
               }

               accountName = accountName.replace("%userPrincipalName%", userPrincipalName);
            }

            accountName = accountName.replace("%\\%", "\\");
            accountName = accountName.replace("%@%", "@");
            accountName = accountName.replace("%%", "");
            if ("".equals(accountName) || "\\".equals(accountName) || "@".equals(accountName)) {
               throw new Exception("adssp.login.tfa.duoweb_username_error");
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
         accountName = loginName + "@" + DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
      }

      return accountName;
   }

   public static boolean isValidSecretKey(String secretKey, Long authenticatorId) {
      secretKey = secretKey.toUpperCase();
      secretKey = secretKey.replace(" ", "");
      if (authenticatorId.equals(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID)) {
         if (secretKey.matches("\\b[A-Za-z2-7]{16,350}\\b")) {
            return true;
         }
      } else if (secretKey.matches("\\b[A-Za-z0-9]{16,350}\\b")) {
         return true;
      }

      logger.log(Level.INFO, "The length of the Secret Key is " + secretKey.length() + " The Expected length of the secret key must be atleast in 16 digits");
      return false;
   }

   public static boolean isHardwareToken(Long policyId) {
      JSONObject configDetails = getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
      return configDetails.optBoolean("IS_HARDWARE_TOKEN");
   }

   public static String getHardwareTokenSerialNumber(Long loginId) {
      try {
         JSONObject values = DBUtil.getColumnsValue(
            "SSPCustomTOTPEnrollment",
            new String[]{"HARDWARE_TOKEN_SERIAL_NUMBER"},
            new Criteria(Column.getColumn("SSPCustomTOTPEnrollment", "LOGIN_ID"), loginId, 0)
         );
         if (values != null) {
            return values.optString("HARDWARE_TOKEN_SERIAL_NUMBER", null);
         }
      } catch (Exception var2) {
         var2.printStackTrace();
         logger.log(Level.SEVERE, "Error in obtaining HardwareTokenSerialNumber" + var2.getMessage());
      }

      return null;
   }

   public static boolean isValidHardwareSerialNumber(String hardwareSerialNumber) {
      hardwareSerialNumber = hardwareSerialNumber.toUpperCase();
      hardwareSerialNumber = hardwareSerialNumber.replace(" ", "");
      if (hardwareSerialNumber.matches("\\b[A-Za-z0-9]{4,250}\\b")) {
         return true;
      } else {
         logger.log(Level.INFO, " The Expected length of the hardware serial number must be greater than 4 and less than 250 characters");
         return false;
      }
   }

   public static boolean isHardwareTokenEnabled(String moduleName, String endpointName, List policies) {
      Boolean isEnrollmentTable = moduleName.equalsIgnoreCase("SSPEnrollmentSettings");
      String tableName = isEnrollmentTable ? "SSPEnrollmentSettings" : "SSPMFASettings";
      Criteria authEnabledcriteria = new Criteria(Column.getColumn(tableName, "AUTHENTICATOR_ID"), MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, 0);
      authEnabledcriteria = authEnabledcriteria.and(new Criteria(Column.getColumn(tableName, "IS_ENABLED"), true, 0));
      authEnabledcriteria = authEnabledcriteria.and(new Criteria(Column.getColumn(tableName, "POLICY_ID"), policies.toArray(), 8));
      if (isEnrollmentTable) {
         authEnabledcriteria = authEnabledcriteria.and(new Criteria(Column.getColumn(tableName, "IS_MANDATORY"), true, 0));
         authEnabledcriteria = authEnabledcriteria.and(new Criteria(Column.getColumn(tableName, "POLICY_ID"), PolicyHandler.getLocalUserPolicyID(), 1));
      } else {
         authEnabledcriteria = authEnabledcriteria.and(
            new Criteria(Column.getColumn(tableName, "MODULE_ID"), MFAUtil.getMFAAccessModuleId(moduleName, endpointName), 0)
         );
      }

      return DBUtil.isRowExist(tableName, authEnabledcriteria);
   }

   public static List getHardwareTokenEnabledPolicies() {
      List polices = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("SSPAuthConfigVsPolicies"));
         Join authJoin = new Join(
            Table.getTable("SSPAuthConfigVsPolicies"), Table.getTable("SSPCustomTOTPConfiguration"), new String[]{"CONFIG_ID"}, new String[]{"CONFIG_ID"}, 2
         );
         sq.addJoin(authJoin);
         Criteria hardwareCriteria = new Criteria(Column.getColumn("SSPCustomTOTPConfiguration", "IS_HARDWARE_TOKEN"), true, 0);
         sq.setCriteria(hardwareCriteria);
         sq.addSelectColumn(new Column("SSPAuthConfigVsPolicies", "POLICY_ID"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            Long policyId = dataSet.getAsLong("POLICY_ID");
            if (!polices.contains(policyId)) {
               polices.add(policyId);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "getHardwareTokenEnabledPolicies : Exception - ", var11.getMessage());
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return polices;
   }

   public static Boolean isTOTPUsed(
      String inputTotp, int variance, Long currentTime, int totpExpiryTime, Long loginId, Long factorConfigId, Long customTotpConfigId
   ) throws Exception {
      long currentTotpValidityTime = (long)Math.floor(currentTime / 1000L) - (variance > 0 ? totpExpiryTime * (variance + 1) : totpExpiryTime);
      Criteria usedotpCheckcriteria = new Criteria(Column.getColumn("SSPClaimedOTPBuffer", "LOGIN_ID"), loginId, 0);
      usedotpCheckcriteria = usedotpCheckcriteria.and(new Criteria(Column.getColumn("SSPClaimedOTPBuffer", "AUTHENTICATOR_ID"), factorConfigId, 0));
      if (factorConfigId.equals(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
         usedotpCheckcriteria = usedotpCheckcriteria.and(new Criteria(Column.getColumn("SSPClaimedOTPBuffer", "TOTP_CONFIG_ID"), customTotpConfigId, 0));
      }

      usedotpCheckcriteria = usedotpCheckcriteria.and(new Criteria(Column.getColumn("SSPClaimedOTPBuffer", "OTP"), inputTotp, 0));
      usedotpCheckcriteria = usedotpCheckcriteria.and(new Criteria(Column.getColumn("SSPClaimedOTPBuffer", "TIME_STAMP"), currentTotpValidityTime, 5));
      return DBUtil.isRowExist("SSPClaimedOTPBuffer", usedotpCheckcriteria);
   }

   public static void addUsedTOTPToBuffer(Long loginId, Long factorConfigId, Long customTotpConfigId, Long timeStamp, String code) throws Exception {
      JSONArray otpBufferRowDetails = new JSONArray();
      JSONObject otpBufferDetails = new JSONObject();
      otpBufferDetails.put("LOGIN_ID", loginId);
      otpBufferDetails.put("AUTHENTICATOR_ID", factorConfigId);
      if (factorConfigId.equals(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
         otpBufferDetails.put("TOTP_CONFIG_ID", customTotpConfigId);
      }

      otpBufferDetails.put("TIME_STAMP", (long)Math.floor(timeStamp / 1000L));
      otpBufferDetails.put("OTP", code);
      otpBufferRowDetails.put(otpBufferDetails);
      DBUtil.addRows("SSPClaimedOTPBuffer", otpBufferRowDetails);
   }

   public static void clearUsedTOTPBuffer() throws Exception {
      long currentTime = System.currentTimeMillis();
      long currentTotpValidityTime = (long)Math.floor(currentTime / 1000L) - 300L;
      Criteria crit = new Criteria(Column.getColumn("SSPClaimedOTPBuffer", "TIME_STAMP"), currentTotpValidityTime, 6);
      DeleteQuery deleteQuery = new DeleteQueryImpl("SSPClaimedOTPBuffer");
      deleteQuery.setCriteria(crit);
      DBUtil.getPersistenceLite().delete(deleteQuery);
   }

   public static void clearUsedTOTPBuffer(Long[] loginIds, Long factorConfigId) throws Exception {
      Criteria clearUsedTOTPcriteria = new Criteria(Column.getColumn("SSPClaimedOTPBuffer", "LOGIN_ID"), loginIds, 8);
      clearUsedTOTPcriteria = clearUsedTOTPcriteria.and(new Criteria(Column.getColumn("SSPClaimedOTPBuffer", "AUTHENTICATOR_ID"), factorConfigId, 0));
      DBUtil.delete(clearUsedTOTPcriteria);
   }

   public static Integer getVariance(Integer variance) {
      if (variance >= 1 && variance <= 4) {
         return variance;
      } else {
         logger.log(Level.INFO, "Setting default variance as the setted value exceeds or goes beyond the default variance");
         return 4;
      }
   }

   public static Boolean isConfigurationValid(JSONObject requestObject, Long authId) {
      String accountName = requestObject.optString("ACCOUNT_NAME");
      String[] accName = accountName.split("%");

      try {
         if (accName.length <= 0) {
            return false;
         } else {
            String customPrefixName = "%" + accName[1] + "%";
            String customSufixName;
            String customInfixName;
            if (accName.length <= 2) {
               customSufixName = "%%";
               customInfixName = "%%";
            } else if (accName.length <= 4) {
               if (accName[3].equals("\\")) {
                  customInfixName = "%" + accName[3] + "\\%";
               } else {
                  customInfixName = "%" + accName[3] + "%";
               }

               customSufixName = "%%";
            } else {
               customSufixName = "%" + accName[5] + "%";
               if (accName[3].equals("\\")) {
                  customInfixName = "%" + accName[3] + "\\%";
               } else {
                  customInfixName = "%" + accName[3] + "%";
               }
            }

            if ("[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
                  .contains(customPrefixName)
               && "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
                  .contains(customSufixName)
               && "[\"%\\\\%\",\"%@%\",\"%%\"]".contains(customInfixName)) {
               if (customPrefixName.indexOf("serName%") == -1
                  && customPrefixName.indexOf("serPrincipalName%") == -1
                  && customSufixName.indexOf("serName%") == -1
                  && customSufixName.indexOf("serPrincipalName%") == -1) {
                  logger.log(Level.INFO, "isConfigurationValid :: Username prefix and suffix have no unique value");
                  return false;
               } else if (!customPrefixName.equals(customSufixName)
                  && (customPrefixName.indexOf("serName%") == -1 || customSufixName.indexOf("serName%") == -1)) {
                  if (authId == MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID && customInfixName.equals("%\\\\%")) {
                     logger.log(Level.INFO, "isConfigurationValid :: Invalid infix in Username pattern");
                     return false;
                  } else {
                     customInfixName = accName.length <= 2 ? customInfixName : "%" + accName[3] + "%";
                     requestObject.put("ACCOUNT_NAME", customPrefixName + customInfixName + customSufixName);
                     return true;
                  }
               } else {
                  logger.log(Level.INFO, "isConfigurationValid :: Username prefix and suffix have the same value");
                  return false;
               }
            } else {
               logger.log(Level.INFO, "isConfigurationValid :: Invalid prefix and suffix in Username pattern");
               return false;
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "isConfigurationValid : Exception - ", var7.getMessage());
         return false;
      }
   }
}
