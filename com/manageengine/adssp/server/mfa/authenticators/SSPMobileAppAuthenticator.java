package com.manageengine.adssp.server.mfa.authenticators;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.configuration.APCModuleHandler;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthTokenHandler;
import com.manageengine.ads.fw.mobile.pushnotification.PNEnrollmentHandler;
import com.manageengine.ads.fw.mobile.pushnotification.SendPushNotification;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.configuration.EnrollmentNotifyHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.reports.enrollment.EnrollmentReportHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.adssp.server.util.file.ImageUtil;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class SSPMobileAppAuthenticator implements MultiFactAuthenticatorInterface {
   private static Logger logger = Logger.getLogger(SSPMobileAppAuthenticator.class.getName());
   public static final String SSPPCMOBILEONEAUTH = "SSPPolicyVsOneAuthModes";
   public static final String SSPMOBILEONEAUTH = "SSPMobileOneAuthEnrollment";
   public static final String SSPMOBILEONEAUTHMODES = "SSPMobileOneAuthModes";
   public static final String SSPMOBILEONEAUTHBUFFER = "SSPMobileOneAuthBuffer";
   public static final String SSPMOBILEONEAUTH_ENROLLED_MODES = "ENROLLED_MODES";
   public static final String SUCCESS = "success";
   public static final String ERROR = "error";
   public static final String FAIL = "fail";
   public static final String DENY = "deny";
   public static final String LATER = "later";
   public static final String PUSH_NOTIFICATION_AUTH = "PUSH_NOTIFICATION_AUTH";
   public static final String FINGER_PRINT_AUTH = "FINGER_PRINT_AUTH";
   public static final String QR_CODE_AUTH = "QR_CODE_AUTH";
   public static final String TOTP_AUTH = "TOTP_AUTH";
   public static final long PUSH_NOTIFICATION_ID = 64L;
   public static final long FINGERPRINT_ID = 128L;
   public static final long QR_CODE_ID = 256L;
   public static final long TOTP_ID = 512L;
   public static final int TOTP_CODE_LENTH = 6;
   public static final Long[] IDENTITIES = new Long[]{
      MFAConfigurationHandler.PN_VERIFICATION_ID,
      MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID,
      MFAConfigurationHandler.QR_CODE_VERIFICATION_ID,
      MFAConfigurationHandler.TOTP_VERIFICATION_ID
   };
   public static Long[] modeIds = new Long[]{64L, 128L, 256L, 512L};
   public static String[] modeNames = new String[]{"PUSH_NOTIFICATION_AUTH", "FINGER_PRINT_AUTH", "QR_CODE_AUTH", "TOTP_AUTH"};
   public static final Long[] MOBILE_ENROLLMENT_AUTH_IDS = new Long[]{256L, 512L, 1024L, 2048L};
   public static final String[] MOBILE_ENROLLMENT_AUTHS_CONFIG_NAME = new String[]{
      "adssp.enrollment.push_notification_auth.heading",
      "adssp.enrollment.finger_print_auth.heading",
      "adssp.enrollment.qr_code_auth.heading",
      "adssp.enrollment.totp_auth.heading"
   };

   public static long getOneAuthEnrolledModes(JSONObject requestObject, Long loginId, boolean checkNativeApp) {
      Long enrolledValue = 0L;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "USER_LOGIN_ID"), loginId, 0);
         if (checkNativeApp && requestObject.optBoolean("IS_NATIVE_APP")) {
            String oneAuthUniqueToken = requestObject.optString("ONE_AUTH_UNIQUE_TOKEN", null);
            cri = cri.and(new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), oneAuthUniqueToken, 0));
         }

         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long bitValue = (Long)r.get("ENROLLED_MODES");
               enrolledValue = enrolledValue | bitValue;
            }
         }
      } catch (Exception var9) {
         logger.severe("Exception while getting oneAuth Enrolled Modes. Error:" + var9.getMessage());
      }

      return enrolledValue;
   }

   public static boolean isModeBitSet(Long enrolledValue, Long modeId) {
      return (enrolledValue & 1L << (int)getModePos(modeId)) != 0L;
   }

   public static boolean isPushNotificationSet(Long bitValue) {
      return (bitValue & 64L) == 64L;
   }

   public static boolean isFingerprintSet(Long bitValue) {
      return (bitValue & 128L) == 128L;
   }

   public static boolean isQRCodeSet(Long bitValue) {
      return (bitValue & 256L) == 256L;
   }

   public static boolean isTOTPSet(Long bitValue) {
      return (bitValue & 512L) == 512L;
   }

   public static List<String> getUniqueTokenList(Long modeId, Long loginId) {
      List<String> uniqueList = new ArrayList<>();

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "USER_LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long enrolledModes = (Long)row.get("ENROLLED_MODES");
               boolean isModeSet = isModeBitSet(enrolledModes, modeId);
               if (isModeSet) {
                  uniqueList.add((String)row.get("UNIQUE_TOKEN"));
               }
            }

            return uniqueList;
         }
      } catch (Exception var9) {
         logger.severe("Exception while getting unique token list. Error:" + var9.getMessage());
      }

      return uniqueList;
   }

   public static void updateOneAuthEnrollmentStatus(JSONObject requestObject, String uniqueToken, Long loginId, Long bitVal) throws Exception {
      String oneAuthUniqueToken = uniqueToken;

      try {
         String deviceId = requestObject.optString("DEVICE_ID", null);
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), oneAuthUniqueToken, 0);
         cri = cri.and(new Criteria(new Column("SSPMobileOneAuthEnrollment", "USER_LOGIN_ID"), loginId, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         Long currentTime = System.currentTimeMillis();
         if (dataObject.isEmpty()) {
            dataObject = CommonUtil.getPersistence().constructDataObject();
            oneAuthUniqueToken = StringUtil.getUniqueToken();
            Row row = new Row("SSPMobileOneAuthEnrollment");
            row.set("USER_LOGIN_ID", loginId);
            row.set("UNIQUE_TOKEN", oneAuthUniqueToken);
            row.set("ENROLLED_MODES", bitVal);
            row.set("DEVICE_ID", deviceId);
            row.set("ENROLLED_TIME", currentTime);
            dataObject.addRow(row);
            CommonUtil.getPersistence().add(dataObject);
         } else {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");
            Long enrolledTime = 0L;
            if (it.hasNext()) {
               Row r = (Row)it.next();
               enrolledTime = (Long)r.get("ENROLLED_TIME");
            }

            Row row = new Row("SSPMobileOneAuthEnrollment");
            row.set("USER_LOGIN_ID", loginId);
            row.set("UNIQUE_TOKEN", oneAuthUniqueToken);
            row.set("DEVICE_ID", deviceId);
            row.set("ENROLLED_MODES", bitVal);
            row.set("ENROLLED_TIME", enrolledTime);
            row.set("MODIFIED_TIME", currentTime);
            dataObject.updateRow(row);
            CommonUtil.getPersistence().update(dataObject);
         }
      } catch (Exception var12) {
         logger.severe("Exception while updating oneauth enrollment status. Error:" + var12.getMessage());
      }

      requestObject.put("ONE_AUTH_UNIQUE_TOKEN", oneAuthUniqueToken);
   }

   public static void updateExpiryTime(String requestID, int sessionTime) {
      try {
         Long sessionTimeinMillis = (long)(sessionTime * 60 * 1000);
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestID, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               Long expiryTime = System.currentTimeMillis() + sessionTimeinMillis;
               row.set("EXPIRY_TIME", expiryTime);
               dataObject.updateRow(row);
               CommonUtil.getPersistence().update(dataObject);
            }
         }
      } catch (Exception var8) {
         logger.severe("Exception while updating Expiry time. Error:" + var8.getMessage());
      }
   }

   public static Long getModeId(Long authId) {
      for (int i = 0; i < IDENTITIES.length; i++) {
         if (IDENTITIES[i].equals(authId)) {
            return modeIds[i];
         }
      }

      return -1L;
   }

   public static boolean isEnrolled(Long authId, Long loginId, Long policyId, boolean checkNonSup, JSONObject requestObject) {
      Long authMode = getModeId(authId);
      if (authMode != -1L) {
         Long enrolledValues = getOneAuthEnrolledModes(requestObject, loginId, checkNonSup);
         if ((enrolledValues & authMode) == authMode) {
            return true;
         }
      }

      return false;
   }

   public static Long getPrevEnrolledValue(String uniqueToken, Long loginId) {
      try {
         if (uniqueToken != null && !uniqueToken.equals("")) {
            Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "USER_LOGIN_ID"), loginId, 0);
            cri = cri.and(new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), uniqueToken, 0));
            DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
            if (!dataObj.isEmpty()) {
               Iterator it = dataObj.getRows("SSPMobileOneAuthEnrollment");
               if (it.hasNext()) {
                  Row row = (Row)it.next();
                  return (Long)row.get("ENROLLED_MODES");
               }
            }
         }
      } catch (Exception var6) {
         logger.severe("Exception while getting previous Enrolled value. Error:" + var6.getMessage());
      }

      return 0L;
   }

   private static boolean isPowerOfTwo(long number) {
      return number == 0L || (number & -number) == number;
   }

   public static long getModePos(Long modeIdValue) {
      return isPowerOfTwo(modeIdValue) ? Long.toBinaryString(modeIdValue).length() - 1 : 0L;
   }

   public static JSONObject getMobileAppAuthRegValues(JSONObject requestObject, Long loginId, boolean checkNativeApp) {
      JSONObject mobileAppAuthReg = new JSONObject();

      try {
         Long enrolledValues = getOneAuthEnrolledModes(requestObject, loginId, checkNativeApp);

         for (int i = 0; i < modeNames.length; i++) {
            boolean isModeEnrolled = (enrolledValues & modeIds[i]) == modeIds[i];
            mobileAppAuthReg.put(modeNames[i], String.valueOf(isModeEnrolled));
         }
      } catch (Exception var7) {
         logger.severe("Exception while getting Mobile App Auth Reg value. Error:" + var7.getMessage());
      }

      return mobileAppAuthReg;
   }

   public static boolean isMobileAppAuthEnabled() {
      try {
         Criteria cri = new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), APCModuleHandler.getModuleId("ID_VERIFICATIONS"), 0);
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPCPOLICYVSMODULES", cri);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("SSPPCPOLICYVSMODULES");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long enabledBitValues = (Long)r.get("FLAG_BIT_VALS");
               if (isPushNotificationSet(enabledBitValues)
                  || isFingerprintSet(enabledBitValues)
                  || isQRCodeSet(enabledBitValues)
                  || isTOTPSet(enabledBitValues)) {
                  return true;
               }
            }

            return false;
         }
      } catch (Exception var5) {
         logger.severe("Exception while checking Mobile Auth Enabled. Error:" + var5.getMessage());
      }

      return false;
   }

   public static void removeEnrolledMode(Long loginId, Long enrolledMode) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPMobileOneAuthEnrollment", "USER_LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", criteria);
         if (!dataObject.isEmpty()) {
            Iterator rowsIterator = dataObject.getRows("SSPMobileOneAuthEnrollment");

            while (rowsIterator.hasNext()) {
               Row row = (Row)rowsIterator.next();
               Long mode = (Long)row.get("ENROLLED_MODES");
               if ((mode & enrolledMode) == enrolledMode) {
                  row.set("ENROLLED_MODES", mode ^ enrolledMode);
                  dataObject.updateRow(row);
                  CommonUtil.getPersistence().update(dataObject);
               }
            }
         }
      } catch (Exception var7) {
         logger.severe("Exception while removing Enrolled Mode. Error:" + var7.getMessage());
      }
   }

   public static JSONArray getOneAuthProps() {
      JSONArray oneAuthProps = new JSONArray();

      try {
         for (int i = 0; i < modeNames.length; i++) {
            JSONObject mode = new JSONObject();
            mode.put("MODE_ID", modeIds[i]);
            mode.put("MODE_NAME", modeNames[i]);
            oneAuthProps.put(mode);
         }
      } catch (Exception var3) {
         logger.severe("Exception while getting oneAuth props. Error:" + var3.getMessage());
      }

      return oneAuthProps;
   }

   public static String getBitValue(long flagPos, long bitValue) {
      return (bitValue >> (int)flagPos & 1L) == 0L ? "0" : "1";
   }

   public static void deleteQRImage(String imageName) {
      String imageDir = System.getProperty("server.home")
         + File.separator
         + "webapps"
         + File.separator
         + "adssp"
         + File.separator
         + "temp"
         + File.separator
         + "mfa"
         + File.separator;
      String imageNam = imageName + ".png";
      String imagePath = imageDir + imageNam;

      try {
         File file = new File(imagePath);
         if (file.isFile() && FileUtil.isWritePermitted(file.getCanonicalPath(), FileUtil.WHITE_LISTED_FILE_PATHS.MOBILE_MFA)) {
            file.delete();
         }
      } catch (Exception var5) {
         logger.severe("Exception while deleting QR Image. Error:" + var5.getMessage());
      }
   }

   public static void deleteOneAuthRecord(String tableName, String columnName, String uniquetoken, String columnValue) {
      try {
         Criteria cri = new Criteria(new Column(tableName, columnName), columnValue, 0);
         Criteria uniquetokenCrit = new Criteria(Column.getColumn("SSPMobileOneAuthBuffer", "UNIQUE_TOKEN"), uniquetoken, 12);
         cri = cri.and(uniquetokenCrit);
         CommonUtil.getPersistence().delete(cri);
      } catch (Exception var6) {
         logger.severe("Exception while deleting oneAuth Record. Error:" + var6.getMessage());
      }
   }

   public static void deleteOneAuthRecord(String tableName, String columnName, String columnValue) {
      try {
         Criteria cri = new Criteria(new Column(tableName, columnName), columnValue, 0);
         CommonUtil.getPersistence().delete(cri);
      } catch (Exception var4) {
         logger.severe("Exception while deleting oneAuth Record. Error:" + var4.getMessage());
      }
   }

   public static void deleteStatus(String requestId) {
      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               row.set("STATUS", null);
               dataObject.updateRow(row);
               CommonUtil.getPersistence().update(dataObject);
            }
         }
      } catch (Exception var5) {
         logger.severe("Exception while deleting oneAuth status. Error:" + var5.getMessage());
      }
   }

   public static void deleteRequest(String requestId) {
      deleteOneAuthRecord("SSPMobileOneAuthBuffer", "REQUEST_ID", requestId);
      deleteQRImage(requestId);
   }

   public static void deleteRequest(String requestId, String uniquetoken) {
      deleteOneAuthRecord("SSPMobileOneAuthBuffer", "REQUEST_ID", uniquetoken, requestId);
      deleteQRImage(requestId);
   }

   public static void checkOneAuthStatus(String requestId, JSONObject responseObject) throws Exception {
      String status = getStatusForRequest(requestId);
      if (status == null) {
         status = "";
      }

      responseObject.put("ONE_AUTH_STATUS", status);
   }

   public static String getStatusForRequest(String requestId) {
      String status = null;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               status = (String)row.get("STATUS");
            }
         }
      } catch (Exception var6) {
         logger.severe("Exception while getting status from request. Error:" + var6.getMessage());
      }

      return status != null ? status : "";
   }

   public static int getTOTPCodeLength(Long policyId) {
      int totpLength = 8;

      try {
         totpLength = MFAConfigurationHandler.getVerificationCodeLength(policyId);
         if (totpLength <= 0 || totpLength > 10) {
            totpLength = 8;
         }
      } catch (Exception var3) {
         logger.severe("Exception while getting TOTP Code length. Error:" + var3.getMessage());
      }

      return totpLength;
   }

   private static long getCode(byte[] secret, long timeUnit, String crypto, int noDigits) {
      try {
         ByteBuffer buffer = ByteBuffer.allocate(8).putLong(timeUnit);
         byte[] timeBytes = buffer.array();
         Mac hmac = Mac.getInstance(crypto);
         SecretKeySpec macKey = new SecretKeySpec(secret, "RAW");
         hmac.init(macKey);
         byte[] hash = hmac.doFinal(timeBytes);
         int offset = hash[hash.length - 1] & 15;
         long truncatedHash = hash[offset] & 127;

         for (int i = 1; i < 4; i++) {
            truncatedHash <<= 8;
            truncatedHash |= hash[offset + i] & 255;
         }

         return truncatedHash % power(10L, noDigits);
      } catch (Exception var14) {
         logger.severe("Exception while getting code:" + var14.getMessage());
         return 0L;
      }
   }

   private static long power(long a, long b) {
      if (b == 0L) {
         return 1L;
      } else if (b == 1L) {
         return a;
      } else {
         return b % 2L == 0L ? power(a * a, b / 2L) : a * power(a * a, b / 2L);
      }
   }

   public static boolean verifyTotpCode(String secretKey, String code, Long time, String crypto, int noDigits) throws NumberFormatException {
      long timeUnit = time / 1000L / 30L;
      secretKey = secretKey.toUpperCase();
      byte[] secretBytes = secretKey.getBytes();
      long _code = Long.parseLong(code);

      for (int i = -5; i <= 5; i++) {
         long gCode = getCode(secretBytes, timeUnit + i, crypto, noDigits);
         if (gCode == _code) {
            return true;
         }
      }

      return false;
   }

   public static ArrayList getPushEnrolledDeviceList(Long loginId) {
      ArrayList pushEnrolledDeviceList = new ArrayList();

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "USER_LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String deviceId = (String)row.get("DEVICE_ID");
               Long enrolledValue = (Long)row.get("ENROLLED_MODES");
               if (isPushNotificationSet(enrolledValue)) {
                  pushEnrolledDeviceList.add(deviceId);
               }
            }
         }
      } catch (Exception var8) {
         logger.severe("Exception while getting push enrolled device list. Error:" + var8.getMessage());
      }

      return pushEnrolledDeviceList;
   }

   public static ArrayList getPushEnrolledDevice(String oneAuthToken) {
      ArrayList pushEnrolledDeviceList = new ArrayList();

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), oneAuthToken, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String deviceId = (String)row.get("DEVICE_ID");
               Long enrolledValue = (Long)row.get("ENROLLED_MODES");
               if (isPushNotificationSet(enrolledValue)) {
                  pushEnrolledDeviceList.add(deviceId);
               }
            }
         }
      } catch (Exception var8) {
         logger.severe("Exception while getting push enrolled devices. Error:" + var8.getMessage());
      }

      return pushEnrolledDeviceList;
   }

   public static Long getRowNumber(String requestId) {
      Long rowNumber = 0L;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               rowNumber = (Long)row.get("REQUEST_NUMBER");
            }
         }
      } catch (Exception var6) {
         logger.severe("Exception while getting row number. Error:" + var6.getMessage());
      }

      return rowNumber;
   }

   public static String updateBuffer(Long modeId, Long loginId, int sessionTime) {
      String uniqueId = null;

      try {
         Long maxRefNum = getMaxReferenceNumber();
         uniqueId = UUID.randomUUID().toString();
         List<String> tokenList = getUniqueTokenList(modeId, loginId);
         String uniqueTokenList = "";

         for (String token : tokenList) {
            uniqueTokenList = uniqueTokenList + token;
            uniqueTokenList = uniqueTokenList + ",";
         }

         Long sessionTimeinMillis = (long)(sessionTime * 60 * 1000);
         Long expiryTime = System.currentTimeMillis() + sessionTimeinMillis;
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("SSPMobileOneAuthBuffer");
         row.set("REQUEST_ID", uniqueId);
         row.set("REQUEST_NUMBER", maxRefNum + 1L);
         row.set("MODE_ID", modeId);
         row.set("UNIQUE_TOKEN", uniqueTokenList);
         row.set("USER_LOGIN_ID", loginId);
         row.set("EXPIRY_TIME", expiryTime);
         row.set("PUSH_STATUS", "fail");
         dataObject.addRow(row);
         CommonUtil.getPersistence().add(dataObject);
      } catch (Exception var12) {
         logger.severe("Exception while updating buffer. Error:" + var12.getMessage());
      }

      return uniqueId;
   }

   public static Long getMaxReferenceNumber() {
      Long maxReferenceNum = 0L;

      try {
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long refNum = (Long)row.get("REQUEST_NUMBER");
               if (refNum > maxReferenceNum) {
                  maxReferenceNum = refNum;
               }
            }
         }
      } catch (Exception var5) {
         logger.severe("Exception while getting Max Ref Number. Error:" + var5.getMessage());
      }

      return maxReferenceNum;
   }

   public static void addPushNotificationAudit(JSONObject pushJSON) {
      try {
         if (pushJSON != null) {
            Hashtable notificationProps = new Hashtable();
            notificationProps.put("ACTION_NAME", "adssp.reports.audit_report.notification_delivery_report.mfa_notificaiton");
            notificationProps.put("NOTIFICATION_FROM", "MFA_NOTIFICATION");
            String returnValue = pushJSON.get("STATUS") + "";
            if (returnValue.equals("success")) {
               JSONArray notifiedUserList = pushJSON.getJSONArray("DELIVERY_DETAILS");
               EnrollmentNotifyHandler.auditProcess(notifiedUserList, notificationProps);
            }
         }
      } catch (Exception var4) {
         logger.severe("Exception while adding push notification audit. Error:" + var4.getMessage());
      }
   }

   public static void setPushNotificationStatus(String requestId) {
      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               row.set("PUSH_STATUS", "success");
               dataObject.updateRow(row);
               CommonUtil.getPersistence().update(dataObject);
            }
         }
      } catch (Exception var5) {
         logger.severe("Exception while updating push notification status. Error:" + var5.getMessage());
      }
   }

   public static boolean isPushSuccess(JSONObject pushResponse) {
      try {
         JSONArray pnDetails = pushResponse.optJSONArray("DELIVERY_DETAILS");
         if (pnDetails != null) {
            for (int i = 0; i < pnDetails.length(); i++) {
               JSONObject cMobile = pnDetails.optJSONObject(i);
               if (cMobile != null) {
                  String status = cMobile.optString("STATUS");
                  if (status != null && status.equals("ads.push_notification.pn_sent_success_txt")) {
                     return true;
                  }
               }
            }
         }
      } catch (Exception var5) {
         logger.severe("Exception while checking push success. Error:" + var5.getMessage());
      }

      return false;
   }

   public static boolean sendPushNotification(Long loginId, String domain, String operation, String userName, String timerStr, JSONObject requestObject) {
      boolean isPushSuccess = false;

      try {
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         String oneAuthToken = requestObject.optString("ONE_AUTH_UNIQUE_TOKEN", null);
         int timer = new Integer(timerStr);
         String uniqueId = null;
         uniqueId = updateBuffer(64L, loginId, timer);
         mfaProps.put("REQUEST_ID", uniqueId);
         List<String> tokenList = getUniqueTokenList(64L, loginId);
         new ArrayList();
         ArrayList mobUserList;
         int notificationId;
         if (oneAuthToken != null && !oneAuthToken.equals("") && tokenList.contains(oneAuthToken)) {
            mobUserList = getPushEnrolledDevice(oneAuthToken);
            notificationId = 512;
         } else {
            mobUserList = getPushEnrolledDeviceList(loginId);
            notificationId = 8;
         }

         JSONObject customAttribs = new JSONObject();
         customAttribs.put("NA", notificationId);
         JSONObject domainDetails = DomainHandler.getConfiguredDomains();
         String domainDisplayName = "";
         Iterator iterator = domainDetails.keys();

         while (iterator.hasNext()) {
            String distinName = (String)iterator.next();
            JSONObject domainDetail = domainDetails.getJSONObject(distinName);
            String domainName = domainDetail.optString("DOMAIN_NAME", null);
            String domainDispName = domainDetail.optString("DOMAIN_DISPLAY_NAME", null);
            if (domainName.equals(domain)) {
               domainDisplayName = domainDispName;
            }
         }

         if (domainDisplayName == null || domainDisplayName.equals("")) {
            domainDisplayName = domain;
         }

         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
         String pushNotificationText = "";
         pushNotificationText = rb.getString("adssp.reset_unlock.accounts.mobile_one_auth.push_notification.reset.mssg");
         String subject = rb.getString("adssp.common.text.reset_password");
         if (operation.equalsIgnoreCase("unlock")) {
            subject = rb.getString("adssp.common.text.unlock");
            pushNotificationText = rb.getString("adssp.reset_unlock.accounts.mobile_one_auth.push_notification.unlock.mssg");
         } else if (operation.equalsIgnoreCase("TWOFACTOR")) {
            subject = rb.getString("adssp.common.text.login_request");
            pushNotificationText = rb.getString("adssp.reset_unlock.accounts.mobile_one_auth.push_notification.login.mssg");
         }

         pushNotificationText = pushNotificationText.replace("%sAMAccountName%", userName);
         pushNotificationText = pushNotificationText.replace("%domainDisplayName%", domainDisplayName);
         pushNotificationText = pushNotificationText.replace("%domainName%", domain);
         pushNotificationText = pushNotificationText.replace("%dateTime%", TimeZoneUtil.getPresentDateTime(requestObject, 1L));
         DataObject accountDO = ADAuthHandler.getAccountDO(userName, domain, "System");
         Row aaaUser = accountDO.getRow("AaaUser");
         String displayName = (String)aaaUser.get("DISPLAY_NAME");
         String fullName = (String)aaaUser.get("FULL_NAME");
         String ipAddress = requestObject.optString("IP_ADDRESS", null);
         JSONObject hostDetails = CommonUtil.getHostDetails(requestObject, ipAddress);
         String hostName = hostDetails.optString("host");
         ipAddress = hostDetails.optString("ip");
         displayName = displayName == null ? "" : displayName;
         fullName = fullName == null ? "" : fullName;
         ipAddress = ipAddress == null ? "" : ipAddress;
         hostName = hostName == null ? "" : hostName;
         pushNotificationText = pushNotificationText.replaceAll("%displayName%", displayName);
         pushNotificationText = pushNotificationText.replaceAll("%fullName%", fullName);
         pushNotificationText = pushNotificationText.replaceAll("%ipAddress%", ipAddress);
         pushNotificationText = pushNotificationText.replaceAll("%hostName%", hostName);
         new JSONObject();
         JSONObject returnValueJSON = SendPushNotification.getInstance()
            .sendBulkNotificationToDevices(subject, pushNotificationText, customAttribs, mobUserList, domain);
         String status = returnValueJSON.optString("STATUS");
         addPushNotificationAudit(returnValueJSON);
         isPushSuccess = isPushSuccess(returnValueJSON);
         if (!isPushSuccess) {
            deleteRequest(uniqueId);
            mfaProps.remove("REQUEST_ID");
         } else {
            setPushNotificationStatus(uniqueId);
         }
      } catch (Exception var30) {
         logger.severe("Exception while sending push notification. Error:" + var30.getMessage());
      }

      return isPushSuccess;
   }

   public static JSONObject validatePushNotification(Long loginId, Long policyId, JSONObject requestObject, JSONObject result, Long authId) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");

      try {
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         String operation = mfaProps.optString("OPERATION", null);
         boolean isGina = mfaProps.getBoolean("IS_GINA");
         String status = null;
         String requestID = null;
         String uniquetoken = requestObject.optString("ONE_AUTH_UNIQUE_TOKEN", null);
         if (!mfaProps.optBoolean("IS_NOTIFICATION_SENT")) {
            mfaProps.remove("REQUEST_ID");
            result.put("eSTATUS", "adssp.reset_unlock.accounts.push_notification.device_fail");
            result.put("ERROR", true);
            AuthTokenHandler.invalidateAuthToken(session);
         }

         requestID = mfaProps.optString("REQUEST_ID");
         if (requestObject.optBoolean("IS_NATIVE_APP") && !StringUtil.isEmpty(uniquetoken)) {
            status = validateOneAuthResult(requestID, uniquetoken, requestObject);
         } else {
            status = getStatusForRequest(requestID);
         }

         if (requestObject.optBoolean("IS_NATIVE_APP") && status == null) {
            status = getStatusForRequest(requestID);
         }

         boolean isPushValid = status.equalsIgnoreCase("success");
         Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
            ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
            : true;
         if (isPushValid) {
            MFAAudit.addMFAAccessAuthenticatorAudit(authId, "adssp.enrollment.push_notification_auth.heading", 1, "adssp.common.text.success");
            deleteRequest(requestID);
            mfaProps.remove("REQUEST_ID");
         } else {
            if (status.equals("deny")) {
               result.put("ERROR", true);
               result.put(
                  "eSTATUS",
                  status.equals("deny")
                     ? "adssp.reset_unlock.accounts.push_notification_denied"
                     : "adssp.configuration.enrollment_notificaiton.push_notification.request_expired"
               );
               deleteRequest(requestID);
               mfaProps.remove("REQUEST_ID");
               AuthTokenHandler.invalidateAuthToken(session);
            } else {
               result.put("eSTATUS", "adssp.reset_unlock.accounts.push_notification_fail");
               deleteStatus(requestID);
            }

            MFAAudit.addMFAAccessAuthenticatorAudit(authId, "adssp.enrollment.push_notification_auth.heading", isModuleEnabled ? 2 : 6, getAuditStatus(result));
         }

         if (isModuleEnabled) {
            JSONObject prop = MFAUtil.enrollBlocking(loginId, policyId, isPushValid, requestObject);
            String statusMsg = prop.optString("statusMsg");
            if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
               result.put("blockStatus", statusMsg);
               result.put("ERROR", true);
               deleteRequest(requestID);
               mfaProps.remove("REQUEST_ID");
               return result;
            }
         }
      } catch (Exception var16) {
         String errMsg = StringUtil.isEmpty(var16.getMessage()) ? "adssp.mfa.common.error.authentication_failed" : var16.getMessage();
         logger.severe("Exception while validating push notification. Error:" + errMsg);
         result.put("eSTATUS", errMsg);
      }

      return result;
   }

   private static String getAuditStatus(JSONObject result) {
      String auditStatus = result.optString("eSTATUS", null) != null ? result.optString("eSTATUS", null) : "";
      if (auditStatus.equals("adssp.reset_unlock.accounts.status_msg.totp.enter_valid_ver_code")
         || "adssp.domain_user.enrollment.auth.invalid_numb".equals(auditStatus)
         || "adssp.mfa.domain_user.mobile_app_authenticator.enter_code_here".equals(auditStatus)
         || "adssp.domain_user.enrollment.auth.invalid_code".equals(auditStatus)) {
         auditStatus = "adssp.login.tfa.audit_invalid_verification_code";
      } else if (auditStatus.equals("adssp.reset_unlock.accounts.qr_code_fail")) {
         auditStatus = "adssp.login.tfa.audit_invalid_qr_code";
      } else if (auditStatus.equals("adssp.reset_unlock.accounts.finger_print_fail")) {
         auditStatus = "adssp.login.tfa.audit_invalid_finger_print";
      }

      return auditStatus;
   }

   public static void validateQRCode(Long loginId, Long policyId, JSONObject requestObject, JSONObject result, Long authId) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");

      try {
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         String operation = mfaProps.optString("OPERATION", null);
         boolean isGina = mfaProps.getBoolean("IS_GINA");
         String requestID = mfaProps.optString("REQUEST_ID");
         String code = mfaProps.optString("OneAuthCode");
         String uniquetoken = requestObject.optString("ONE_AUTH_UNIQUE_TOKEN", null);
         String status = getStatusForRequest(requestID);
         boolean isQRValid = status.equalsIgnoreCase(code);
         Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
            ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
            : true;
         if (isQRValid) {
            MFAAudit.addMFAAccessAuthenticatorAudit(authId, "adssp.enrollment.qr_code_auth.heading", 1, "adssp.common.text.success");
            deleteRequest(requestID);
            mfaProps.remove("REQUEST_ID");
            mfaProps.remove("OneAuthCode");
         } else {
            if (status.equals("deny")) {
               result.put("eSTATUS", "adssp.reset_unlock.accounts.qr_code_denied");
               result.put("ERROR", true);
               deleteRequest(requestID);
               mfaProps.remove("REQUEST_ID");
               mfaProps.remove("OneAuthCode");
               AuthTokenHandler.invalidateAuthToken(session);
            } else {
               result.put("eSTATUS", "adssp.reset_unlock.accounts.qr_code_fail");
               deleteStatus(requestID);
            }

            MFAAudit.addMFAAccessAuthenticatorAudit(authId, "adssp.enrollment.qr_code_auth.heading", isModuleEnabled ? 2 : 6, getAuditStatus(result));
         }

         if (isModuleEnabled) {
            JSONObject prop = MFAUtil.enrollBlocking(loginId, policyId, isQRValid, requestObject);
            String statusMsg = prop.optString("statusMsg");
            if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
               deleteRequest(requestID);
               mfaProps.remove("REQUEST_ID");
               mfaProps.remove("OneAuthCode");
               result.put("ERROR", true);
               result.put("eSTATUS", statusMsg);
               return;
            }
         }
      } catch (Exception var17) {
         String errMsg = StringUtil.isEmpty(var17.getMessage()) ? "adssp.mfa.common.error.authentication_failed" : var17.getMessage();
         logger.severe("Exception while validating QR code. Error" + errMsg);
         result.put("eSTATUS", errMsg);
      }
   }

   public static String validateOneAuthResult(String requestID, String uniquetoken, JSONObject requestObject) throws Exception {
      Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestID, 0);
      Criteria uniquetokenCrit = new Criteria(Column.getColumn("SSPMobileOneAuthBuffer", "UNIQUE_TOKEN"), uniquetoken, 12);
      cri = cri.and(uniquetokenCrit);
      DataObject dataObject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0]).get("SSPMobileOneAuthBuffer", cri);
      if (!dataObject.isEmpty()) {
         Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");
         if (it.hasNext()) {
            Row row = (Row)it.next();
            String statusDB = (String)row.get("STATUS");
            String s = (String)row.get("UNIQUE_TOKEN");

            for (String token : new ArrayList<>(Arrays.asList(s.split(",")))) {
               if (token.equals(uniquetoken) && statusDB == null) {
                  return requestObject.optString("RESULT", null);
               }
            }
         }
      }

      return null;
   }

   public static void validateFingerprint(Long loginId, Long policyId, JSONObject requestObject, JSONObject result, Long authId) throws Exception {
      try {
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         String operation = mfaProps.optString("OPERATION", null);
         boolean isGina = mfaProps.getBoolean("IS_GINA");
         String status = null;
         String requestID = null;
         String uniquetoken = requestObject.optString("ONE_AUTH_UNIQUE_TOKEN", null);
         boolean isFingerprintValid = false;
         requestID = mfaProps.optString("REQUEST_ID");
         if (requestObject.optBoolean("IS_NATIVE_APP", false) && !StringUtil.isEmpty(uniquetoken)) {
            status = validateOneAuthResult(requestID, uniquetoken, requestObject);
         } else {
            status = getStatusForRequest(requestID);
         }

         if (requestObject.optBoolean("IS_NATIVE_APP") && status == null) {
            status = getStatusForRequest(requestID);
         }

         isFingerprintValid = status.equalsIgnoreCase("success");
         Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
            ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
            : true;
         if (isFingerprintValid) {
            MFAAudit.addMFAAccessAuthenticatorAudit(authId, "adssp.enrollment.finger_print_auth.heading", 1, "adssp.common.text.success");
            if (requestID != null) {
               deleteRequest(requestID);
               mfaProps.remove("REQUEST_ID");
            }
         } else {
            if (status.equalsIgnoreCase("deny")) {
               result.put("eSTATUS", "adssp.reset_unlock.accounts.finger_print_deny");
               if (requestID != null) {
                  deleteRequest(requestID);
                  mfaProps.remove("REQUEST_ID");
               }

               AuthTokenHandler.invalidateAuthToken(session);
               result.put("ERROR", true);
            } else if (status.equalsIgnoreCase("later")) {
               result.put("eSTATUS", "adssp.reset_unlock.accounts.mobile_one_auth.too_many_failures");
               if (requestID != null) {
                  deleteRequest(requestID);
                  mfaProps.remove("REQUEST_ID");
               }

               result.put("ERROR", true);
            } else if (status.equalsIgnoreCase("disable")) {
               result.put("eSTATUS", "adssp.mobile.enrollment.touch_id.not_available");
               if (requestID != null) {
                  deleteRequest(requestID);
                  mfaProps.remove("REQUEST_ID");
               }

               result.put("ERROR", true);
            } else {
               result.put("eSTATUS", "adssp.reset_unlock.accounts.finger_print_fail");
               if (requestObject.optBoolean("IS_NATIVE_APP")) {
                  if (requestID != null) {
                     deleteRequest(requestID);
                     mfaProps.remove("REQUEST_ID");
                  }

                  AuthTokenHandler.invalidateAuthToken(session);
                  result.put("ERROR", true);
               } else if (requestID != null) {
                  deleteStatus(requestID);
               }
            }

            MFAAudit.addMFAAccessAuthenticatorAudit(authId, "adssp.enrollment.finger_print_auth.heading", isModuleEnabled ? 2 : 6, getAuditStatus(result));
         }

         if (isModuleEnabled) {
            JSONObject prop = MFAUtil.enrollBlocking(loginId, policyId, isFingerprintValid, requestObject);
            String statusMsg = prop.optString("statusMsg");
            if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
               if (requestID != null) {
                  deleteRequest(requestID);
                  mfaProps.remove("REQUEST_ID");
               }

               result.put("ERROR", true);
               result.put("blockStatus", statusMsg);
               return;
            }
         }
      } catch (Exception var16) {
         logger.severe("Exception while validating fingerprint. Error:" + var16.getMessage());
         var16.printStackTrace();
      }
   }

   public static void validateTotp(Long loginId, Long policyId, JSONObject requestObject, JSONObject result, Long authId) throws Exception {
      try {
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         Long captchaBitValueForTOTP = MFAUtil.getDefaultCaptchaBitValues().getLong("TOTP_AUTHENTICATOR");
         String operation = mfaProps.optString("OPERATION", null);
         boolean isGina = mfaProps.getBoolean("IS_GINA");
         String requestID = mfaProps.optString("REQUEST_ID");
         String status = getStatusForRequest(requestID);
         String secretKey = "";
         String enteredCode = "";
         boolean isValidCode = false;
         String uniquetoken = requestObject.optString("ONE_AUTH_UNIQUE_TOKEN", null);
         Long time = 0L;
         if ((mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForTOTP) == 0L
            && status.length() == 0
            && !SelfServiceUtil.validateCaptcha(requestObject, result)) {
            return;
         }

         if (status.length() == 0) {
            enteredCode = requestObject.optString("CONFIRMATION_CODE", null);
            if (StringUtil.isEmpty(enteredCode)) {
               throw new Exception("adssp.mfa.domain_user.mobile_app_authenticator.enter_code_here");
            }

            secretKey = requestID.replaceAll("-", "");
            time = System.currentTimeMillis();

            try {
               isValidCode = verifyTotpCode(secretKey, enteredCode, time, "HmacSHA1", getTOTPCodeLength(policyId));
            } catch (NumberFormatException var21) {
               throw new Exception("adssp.mfa.domain_user.mobile_app_authenticator.enter_code_here");
            }
         }

         new JSONObject();
         Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
            ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
            : true;
         Boolean isVPNBackupVCEnabled = MFAUtil.isBackupVerificationEnabledForVPN(
            session, mfaProps.optBoolean("IS_BACKUP_VC_CONFIGURED"), requestObject.optString("mfa_code")
         );
         if (isValidCode) {
            MFAAudit.addMFAAccessAuthenticatorAudit(authId, "adssp.enrollment.totp_auth.heading", 1, "adssp.common.text.success");
            deleteRequest(requestID);
            mfaProps.remove("REQUEST_ID");
         } else {
            if (status.equals("deny")) {
               result.put("eSTATUS", "adssp.reset_unlock.accounts.totp_denied");
               result.put("ERROR", true);
               deleteRequest(requestID);
               mfaProps.remove("REQUEST_ID");
               AuthTokenHandler.invalidateAuthToken(session);
            } else {
               String statusMessage = "adssp.domain_user.enrollment.auth.invalid_code";
               result.put("eSTATUS", statusMessage);
            }

            MFAAudit.addMFAAccessAuthenticatorAudit(authId, "adssp.enrollment.totp_auth.heading", isModuleEnabled ? 2 : 6, getAuditStatus(result));
         }

         if (isModuleEnabled && !isVPNBackupVCEnabled) {
            JSONObject prop = MFAUtil.enrollBlocking(loginId, policyId, isValidCode, requestObject);
            String statusMsg = prop.optString("statusMsg");
            if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
               deleteRequest(requestID);
               result.put("ERROR", true);
               result.put("blockStatus", statusMsg);
               return;
            }
         }
      } catch (Exception var22) {
         String errMsg = StringUtil.isEmpty(var22.getMessage()) ? "adssp.mfa.common.error.authentication_failed" : var22.getMessage();
         logger.severe("Exception while validating TOTP. Error:" + errMsg);
         result.put("eSTATUS", errMsg);
      }
   }

   public boolean remove(Long loginId, Long verificationId) {
      try {
         if (verificationId > 0L && verificationId <= 20L) {
            if (verificationId == MFAConfigurationHandler.PN_VERIFICATION_ID) {
               removeEnrolledMode(loginId, 64L);
            } else if (verificationId == MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID) {
               removeEnrolledMode(loginId, 128L);
            } else if (verificationId == MFAConfigurationHandler.QR_CODE_VERIFICATION_ID) {
               removeEnrolledMode(loginId, 256L);
            } else if (verificationId == MFAConfigurationHandler.TOTP_VERIFICATION_ID) {
               removeEnrolledMode(loginId, 512L);
            }
         }

         return true;
      } catch (Exception var4) {
         logger.severe("Exception while removing enrolled mode. Error:" + var4.getMessage());
         return false;
      }
   }

   public static Long getEnrolledTime(Long loginId) {
      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "USER_LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("SSPMobileOneAuthEnrollment");
            if (row.get("MODIFIED_TIME") != null) {
               return (Long)row.get("MODIFIED_TIME");
            }

            return (Long)row.get("ENROLLED_TIME");
         }
      } catch (Exception var4) {
         logger.severe("Exception while getting Enrolled Time. Error:" + var4.getMessage());
      }

      return 0L;
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      return isEnrolled(authId, loginId, policyId, false, requestObject) ? "TRUE" : "FALSE";
   }

   @Override
   public void doEnrollmentAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      String attributeAction = requestObject.optString("ACTION");
      boolean isEdit = requestObject.optBoolean("IS_EDIT");
      Long verificationId = enrollmentToken.getCurrentAuthId();
      if ((enrollmentToken.isEnrolled() || !enrollmentToken.containsEnrollableAuths()) && requestObject.has("AUTH_ID")) {
         verificationId = requestObject.optLong("AUTH_ID");
      }

      if (isEdit && attributeAction.equalsIgnoreCase("REMOVE")) {
         if (this.remove(enrollmentToken.getLoginId(), verificationId)) {
            responseObject.put("sSTATUS", "Success");
            throw new ADSSPException("SUCCESS");
         }

         responseObject.put("eSTATUS", "Failure");
      } else if (requestObject.has("checkStatus")) {
         if (isEnrolled(verificationId, enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), true, requestObject)) {
            requestObject.remove("checkStatus");
            throw new ADSSPException("REGISTRATION_SUCCESS");
         }

         responseObject.put("eSTATUS", "Enroll for Mobile App Authenticator");
      } else if (requestObject.has("MOBILE_ONE_AUTH")) {
         ArrayList disEnrollment = new ArrayList();
         register(requestObject, enrollmentToken.getLoginId());
         if (requestObject.has("PUSH_NOTIFICATION_AUTH")) {
            if (requestObject.optString("PUSH_NOTIFICATION_AUTH").equals("1")) {
               enrollAppForPushNotification(requestObject, enrollmentToken.getLoginId());
               requestObject.put("SOURCE", "adssp.enrollment.push_notification_auth.heading");
               responseObject.put("sSTATUS", "Success");
            } else {
               disEnrollment.add("PUSH_NOTIFICATION_AUTH");
            }
         }

         if (requestObject.has("FINGER_PRINT_AUTH")) {
            if (requestObject.optString("FINGER_PRINT_AUTH").equals("1")) {
               requestObject.put("SOURCE", "adssp.enrollment.finger_print_auth.heading");
               responseObject.put("sSTATUS", "Success");
            } else {
               disEnrollment.add("FINGER_PRINT_AUTH");
            }
         }

         if (requestObject.has("QR_CODE_AUTH")) {
            if (requestObject.optString("QR_CODE_AUTH").equals("1")) {
               requestObject.put("SOURCE", "adssp.enrollment.qr_code_auth.heading");
               responseObject.put("sSTATUS", "Success");
            } else {
               disEnrollment.add("QR_CODE_AUTH");
            }
         }

         if (requestObject.has("TOTP_AUTH")) {
            if (requestObject.optString("TOTP_AUTH").equals("1")) {
               requestObject.put("SOURCE", "adssp.enrollment.totp_auth.heading");
               responseObject.put("sSTATUS", "Success");
            } else {
               disEnrollment.add("TOTP_AUTH");
            }
         }

         disenrollMobileOneAuth(requestObject, disEnrollment, enrollmentToken.getLoginId());
         String oneAuthUniqueToken = requestObject.getString("ONE_AUTH_UNIQUE_TOKEN");
         if (oneAuthUniqueToken != null) {
            responseObject.put("ONE_AUTH_UNIQUE_TOKEN", oneAuthUniqueToken);
         }
      } else {
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails().getJSONObject(Long.toString(verificationId)).optString("VERIFICATION_ENROLL_COMPONENT", null)
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails().getJSONObject(Long.toString(verificationId)).optString("AUTHENTICATOR_ICON_CLASS", null)
         );
         responseObject.put(
            "AUTH_DISPLAY_NAME",
            MFAConfigurationHandler.getAuthenticatorDetails().getJSONObject(Long.toString(verificationId)).optString("AUTHENTICATOR_DISPLAY_NAME", null)
         );
         responseObject.put("AUTH_ID", verificationId);
         if (requestObject.optBoolean("IS_NATIVE_APP")) {
            responseObject.put("IS_Enrolled", enrollmentToken.isEnrolled(verificationId));
            responseObject.put("IS_USER_ENROLLED", enrollmentToken.isEnrolled());
         }

         String oneAuthUniqueToken = requestObject.optString("ONE_AUTH_UNIQUE_TOKEN", null);
         if (!StringUtil.isEmpty(oneAuthUniqueToken)) {
            responseObject.put("ONE_AUTH_UNIQUE_TOKEN", oneAuthUniqueToken);
         }
      }
   }

   public static void register(JSONObject request, Long loginId) {
      try {
         JSONArray modeProps = getOneAuthProps();
         String uniqueToken = request.optString("ONE_AUTH_UNIQUE_TOKEN");
         Long prevValue = getPrevEnrolledValue(uniqueToken, loginId);
         Long bitVal = 0L;

         for (int i = 0; i < modeProps.length(); i++) {
            JSONObject mode = modeProps.getJSONObject(i);
            String modeName = mode.getString("MODE_NAME");
            Long modeId = mode.getLong("MODE_ID");
            Long modePos = getModePos(modeId);
            String modeVal = request.optString(modeName) != null ? (request.optString(modeName).equals("1") ? "1" : "0") : getBitValue(modePos, prevValue);
            if (modeVal.equals("1")) {
               bitVal = prevValue | 1 << (int)modePos.longValue();
            }
         }

         updateOneAuthEnrollmentStatus(request, uniqueToken, loginId, bitVal);
      } catch (Exception var12) {
         logger.severe("Exception while registering oneauth enrollment status. Error:" + var12.getMessage());
      }
   }

   public static boolean enrollAppForPushNotification(JSONObject request, Long loginId) {
      boolean result = false;
      Boolean mAppEnrolled = false;
      String loginStatus = null;

      try {
         String oldAppToken = request.optString("oldAppToken");
         String newAppToken = request.optString("newAppToken");
         String appBundleId = request.optString("appBundleId");
         String deviceModel = request.optString("DEVICE_MODEL");
         String osVersion = request.optString("OS_VERSION");
         String platform = request.optString("USER_AGENT");
         if (platform.equals("NAPP_Android")) {
            platform = "ANDROID";
         } else {
            platform = "IOS";
         }

         String deviceId = request.optString("DEVICE_UNIQUE_ID");
         HttpSession session = (HttpSession)request.opt("SESSION");
         session.setAttribute("appToken", request.optString("oldAppToken") + "");
         session.setAttribute("newAppToken", request.optString("newAppToken") + "");
         if (loginId != null) {
            loginStatus = "true";
         }

         if (loginStatus.equals("true")) {
            session = (HttpSession)request.opt("SESSION");
            loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            if (!newAppToken.equals("") && newAppToken != null) {
               mAppEnrolled = PNEnrollmentHandler.enrollDevice(loginId, oldAppToken, newAppToken, platform, deviceId, deviceModel, osVersion, appBundleId);
            }

            if (mAppEnrolled) {
               result = true;
            }
         }
      } catch (Exception var13) {
         result = false;
         logger.severe("Exception while enrolling App for push notification. Error:" + var13.getMessage());
      }

      return result;
   }

   public static void disenrollMobileOneAuth(JSONObject requestObject, ArrayList disEnrollmentList, Long loginId) {
      boolean deleteUser = false;

      try {
         JSONObject mobileAppAuth = getMobileAppAuthRegValues(requestObject, loginId, true);
         Criteria c = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPUserPropertyMap", c);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPUserPropertyMap");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               Long enrollmentType = (Long)row.get("ENROLLMENT_TYPE");
               if (disEnrollmentList.contains("PUSH_NOTIFICATION_AUTH") && mobileAppAuth.getString("PUSH_NOTIFICATION_AUTH").equals("false")) {
                  enrollmentType = enrollmentType - 256L;
               }

               if (disEnrollmentList.contains("FINGER_PRINT_AUTH") && mobileAppAuth.getString("FINGER_PRINT_AUTH").equals("false")) {
                  enrollmentType = enrollmentType - 512L;
               }

               if (disEnrollmentList.contains("QR_CODE_AUTH") && mobileAppAuth.getString("QR_CODE_AUTH").equals("false")) {
                  enrollmentType = enrollmentType - 1024L;
               }

               if (disEnrollmentList.contains("TOTP_AUTH") && mobileAppAuth.getString("TOTP_AUTH").equals("false")) {
                  enrollmentType = enrollmentType - 2048L;
               }

               row.set("ENROLLMENT_TYPE", enrollmentType);
               if (enrollmentType.equals(0L)) {
                  deleteUser = true;
               }

               obj.updateRow(row);
            }

            if (deleteUser) {
               Criteria cri = new Criteria(new Column("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
               CommonUtil.getPersistence().delete(cri);
            } else {
               CommonUtil.getPersistenceLite().update(obj);
            }
         }
      } catch (Exception var10) {
         logger.severe("Exception while disenroll mobile oneauth. Error:" + var10.getMessage());
      }
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      JSONObject mfaClientProps = (JSONObject)session.getAttribute("MFA_CLIENT_PROPS");
      Long captchaBitValueForTOTP = MFAUtil.getDefaultCaptchaBitValues().getLong("TOTP_AUTHENTICATOR");
      Long authId = requestObject.getLong("CURR_AUTH_ID");
      String sessionExpiryTime = mfaProps.optString("SESSION_EXPIRY_TIME");
      if (sessionExpiryTime.equalsIgnoreCase("-1") || sessionExpiryTime.equalsIgnoreCase("0") || sessionExpiryTime.equalsIgnoreCase("")) {
         if (session.getMaxInactiveInterval() < 0) {
            sessionExpiryTime = "30";
         } else {
            sessionExpiryTime = Integer.toString(session.getMaxInactiveInterval() / 60);
         }
      }

      if (mfaProps.has("CURR_AUTH_ID") && !requestObject.optString("init").equalsIgnoreCase("true") && mfaProps.optString("REQUEST_ID").length() > 0) {
         JSONObject result = new JSONObject();
         if (requestObject.has("checkAuthStatus")) {
            checkOneAuthStatus(mfaProps.optString("REQUEST_ID"), responseObject);
            if (responseObject.optString("ONE_AUTH_STATUS").equalsIgnoreCase("deny")) {
               mfaProps.put("IS_AUTH_DENIED", true);
            }

            return;
         }

         if (authId.equals(MFAConfigurationHandler.PN_VERIFICATION_ID)) {
            validatePushNotification(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), requestObject, result, authId);
         } else if (authId.equals(MFAConfigurationHandler.QR_CODE_VERIFICATION_ID)) {
            validateQRCode(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), requestObject, result, authId);
         } else if (authId.equals(MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID)) {
            validateFingerprint(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), requestObject, result, authId);
         } else if (authId.equals(MFAConfigurationHandler.TOTP_VERIFICATION_ID)) {
            validateTotp(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), requestObject, result, authId);
         }

         if (!requestObject.has("checkAuthStatus")) {
            mfaProps.put("IS_NOTIFICATION_SENT", false);
            if (!result.has("eSTATUS") && !result.optBoolean("ERROR")) {
               mfaProps.remove("CURR_AUTH_ID");
               throw new ADSSPException("VERIFICATION_SUCCESS");
            }

            if (result.has("blockStatus")) {
               result.put("eSTATUS", result.getString("blockStatus"));
            }

            if (result.optBoolean("ERROR")) {
               responseObject.put("eSTATUS", result.optString("eSTATUS"));
               throw new ADSSPException(result.optString("eSTATUS"));
            }

            responseObject.put("eSTATUS", result.optString("eSTATUS"));
            if (requestObject.optBoolean("IS_NATIVE_APP")) {
               responseObject.put("REQUEST_ID", requestObject.optString("REQUEST_ID"));
            }
         }
      } else {
         mfaProps.put("CURR_AUTH_ID", authId);
         mfaProps.put("IS_AUTH_DENIED", false);
         if (mfaProps.optString("REQUEST_ID").length() == 0) {
            if (authId.equals(MFAConfigurationHandler.PN_VERIFICATION_ID)) {
               if (requestObject.optBoolean("IS_NATIVE_APP")) {
                  this.getIsEnrolledDevice(requestObject, responseObject, mfaProps, 64L);
               }

               if (!sendPushNotification(
                  enrollmentToken.getLoginId(),
                  enrollmentToken.getDomainName(),
                  mfaProps.optString("OPERATION", null),
                  enrollmentToken.getLoginName(),
                  sessionExpiryTime,
                  requestObject
               )) {
                  responseObject.put("IS_PUSH_SUCCESS", false);
                  if (mfaProps.optBoolean("CHOOSE_VERIFICATION")) {
                     responseObject.put("eSTATUS", "adssp.reset_unlock.accounts.status.mobile_one_auth.push_send_failed");
                     MFAAudit.addMFAAccessAuthenticatorAudit(
                        authId, "adssp.enrollment.push_notification_auth.heading", 3, (String)responseObject.get("eSTATUS")
                     );
                     throw new ADSSPException("CHOOSE_VERIFY");
                  }

                  MFAAudit.addMFAAccessAuthenticatorAudit(
                     authId, "adssp.enrollment.push_notification_auth.heading", 3, "adssp.reset_unlock.accounts.push_notification.device_fail"
                  );
                  responseObject.put("eSTATUS", "adssp.reset_unlock.accounts.push_notification.device_fail");
                  throw new ADSSPException("adssp.reset_unlock.accounts.push_notification.device_fail");
               }

               responseObject.put("IS_PUSH_SUCCESS", true);
               mfaProps.put("IS_NOTIFICATION_SENT", true);
            } else if (authId.equals(MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID)) {
               if (requestObject.optBoolean("IS_NATIVE_APP")) {
                  this.getIsEnrolledDevice(requestObject, responseObject, mfaProps, 128L);
               }

               String uniqueId = updateBuffer(128L, mfaProps.getLong("LOGIN_ID"), new Integer(sessionExpiryTime));
               mfaProps.put("REQUEST_ID", uniqueId);
            } else if (authId.equals(MFAConfigurationHandler.QR_CODE_VERIFICATION_ID)) {
               String uniqueId = updateBuffer(256L, mfaProps.getLong("LOGIN_ID"), new Integer(sessionExpiryTime));
               String code = MFAConfigurationHandler.generateVerificationCode(
                  enrollmentToken.getPolicyId(), ResourceBundleMgr.getInstance().getBundle(requestObject)
               );
               session.setAttribute("OneAuthCode", code);
               mfaProps.put("OneAuthCode", code);
               mfaProps.put("REQUEST_ID", uniqueId);
            } else if (authId.equals(MFAConfigurationHandler.TOTP_VERIFICATION_ID)) {
               String uniqueId = updateBuffer(512L, mfaProps.getLong("LOGIN_ID"), new Integer(sessionExpiryTime));
               mfaProps.put("REQUEST_ID", uniqueId);
            }
         } else if (!authId.equals(MFAConfigurationHandler.PN_VERIFICATION_ID)) {
            updateExpiryTime(mfaProps.optString("REQUEST_ID"), new Integer(sessionExpiryTime));
         }

         String requestId = mfaProps.optString("REQUEST_ID");
         if (authId.equals(MFAConfigurationHandler.QR_CODE_VERIFICATION_ID)) {
            String code = (String)session.getAttribute("OneAuthCode");
            responseObject.put("QR_CODE_STRING", ImageUtil.generateQRCodeForMFA(code));
         } else if (authId.equals(MFAConfigurationHandler.TOTP_VERIFICATION_ID)) {
            int totpCodeLength = getTOTPCodeLength(enrollmentToken.getPolicyId());
            responseObject.put("TOTP_CODE_LENGTH", totpCodeLength);
            responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForTOTP) == 0L);
         }

         if (requestObject.optBoolean("IS_NATIVE_APP")) {
            responseObject.put("REQUEST_ID", requestId);
         }

         responseObject.put("REQUEST_NUMBER", getRowNumber(requestId));
         responseObject.put(
            "LOAD", MFAConfigurationHandler.getAuthenticatorDetails().getJSONObject(Long.toString(authId)).optString("VERIFICATION_AUTH_COMPONENT", null)
         );
      }

      responseObject.put("CURR_AUTH_ID", authId);
   }

   private void getIsEnrolledDevice(JSONObject requestObject, JSONObject responseObject, JSONObject mfaProps, long authID) {
      try {
         String oneAuthUniqueToken = requestObject.optString("ONE_AUTH_UNIQUE_TOKEN", null);
         List<String> tokenList = getUniqueTokenList(authID, mfaProps.getLong("LOGIN_ID"));
         boolean isRegisteredDevice = tokenList.contains(oneAuthUniqueToken);
         if (MobileUtil.isOneAuthTokenHashSupportedNativeApp(requestObject)) {
            responseObject.put("IS_ENROLLED_DEVICE", isRegisteredDevice);
         } else if (oneAuthUniqueToken != null) {
            responseObject.put("UNIQUE_TOKEN_LIST", isRegisteredDevice ? oneAuthUniqueToken : StringUtil.generateRandomString(10));
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception :: SSPMobileAppAuthenticator :: getIsEnrolledDevice " + var9.getMessage(), (Throwable)var9);
      }
   }

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      responseObject.put("IS_MOBILE_APP_RESTRICTED", MobileUtil.isMobileAppAccessRestricted());
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      responseObject.put(
         "ENROLLED_TIME",
         TimeZoneUtil.getTimeInCustomFormat(getEnrolledTime(enrollmentToken.getLoginId()), enrollmentToken.getLoginId(), (Locale)requestObject.get("LOCALE"))
      );
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeId, JSONObject disEnrollData) throws Exception {
      JSONObject usersEnrollmentType = disEnrollData.optJSONObject("USERS_VS_ENROLLMENT_TYPE");
      int authIndex = Arrays.asList(MOBILE_ENROLLMENT_AUTH_IDS).indexOf(enrollmentTypeId);

      try {
         Long authMods = modeIds[authIndex];
         DerivedColumn userIDColumn = MFAUtil.getDerivedColumnForDisenrollment(domainName, users, loginId);
         EnrollmentReportHandler.updateDisEnrollmentValue(authMods, "SSPMobileOneAuthEnrollment", "ENROLLED_MODES", userIDColumn);

         for (int i = 0; i < users.length; i++) {
            if ((MOBILE_ENROLLMENT_AUTH_IDS[authIndex] & usersEnrollmentType.optLong(users[i])) == MOBILE_ENROLLMENT_AUTH_IDS[authIndex]) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[i],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  PolicyHandler.getPolicyName(PolicyHandler.getPolicyId(domainName, users[i])),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MOBILE_ENROLLMENT_AUTH_IDS[authIndex],
                  MOBILE_ENROLLMENT_AUTHS_CONFIG_NAME[authIndex],
                  System.currentTimeMillis(),
                  disEnrollData.optString("IP_ADDRESS"),
                  disEnrollData.optString("HOST"),
                  disEnrollData.optString("USER_AGENT"),
                  1,
                  "adssp.common.text.success"
               );
            }
         }

         Criteria criteria = new Criteria(Column.getColumn("SSPMobileOneAuthEnrollment", "ENROLLED_MODES"), 0L, 0);
         DBUtil.delete(criteria);
      } catch (Exception var12) {
         Exception e = var12;

         for (int ix = 0; ix < users.length; ix++) {
            if ((MOBILE_ENROLLMENT_AUTH_IDS[authIndex] & usersEnrollmentType.optLong(users[ix])) == MOBILE_ENROLLMENT_AUTH_IDS[authIndex]) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[ix],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  PolicyHandler.getPolicyName(PolicyHandler.getPolicyId(domainName, users[ix])),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MOBILE_ENROLLMENT_AUTH_IDS[authIndex],
                  MOBILE_ENROLLMENT_AUTHS_CONFIG_NAME[authIndex],
                  System.currentTimeMillis(),
                  disEnrollData.optString("IP_ADDRESS"),
                  disEnrollData.optString("HOST"),
                  disEnrollData.optString("USER_AGENT"),
                  3,
                  e.getMessage()
               );
            }
         }

         logger.log(Level.SEVERE, "Exception in SSPMobileAppAuthenticator disEnroll method.", (Throwable)e);
      }
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      return true;
   }

   @Override
   public void removeConfiguration(Long policyId, Long authId) throws Exception {
      throw new Exception("INVALID_AUTH_ID");
   }

   @Override
   public void handleBack(JSONObject requestObject, String operation) throws Exception {
      if (operation.equals("MFA")) {
         HttpSession session = (HttpSession)requestObject.opt("SESSION");
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         DBUtil.delete(new Criteria(Column.getColumn("SSPMobileOneAuthBuffer", "REQUEST_ID"), mfaProps.optString("REQUEST_ID", null), 0));
         mfaProps.remove("REQUEST_ID");
      }
   }
}
