package com.manageengine.idmf.fw.mfa.backupcode;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.common.util.StringUtil.SecureRandomDRBGType;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.mfa.MFADataProviderInterface;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class BackupVerificationCodeHandler extends BackupVerificationCodeConstants {
   private static Logger logger = Logger.getLogger("IDMFLogger");

   public static boolean verifyCode(Long loginId, String confirmCode, JSONObject requestObj) {
      boolean isValidCode = Boolean.FALSE;

      try {
         confirmCode = confirmCode.replaceAll(" ", "");
         deleteExpiredBackupCodes(loginId);
         String tableName = "IDMFMFABackupCode";
         Criteria cr = new Criteria(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0);
         cr = cr.and(new Criteria(Column.getColumn(tableName, "VERIFICATION_CODE"), confirmCode, 0, true));
         DataObject dObj = CommonUtil.getPersistenceLite().get(tableName, cr);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows(tableName);
            if (it.hasNext()) {
               Row r = (Row)it.next();
               isValidCode = true;
               requestObj.put("GENERATED_BY", r.get("GENERATED_BY"));
               CommonUtil.getPersistenceLite().delete(r);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var9);
      }

      return isValidCode;
   }

   public static JSONObject getBackupVerificationCodes(Long loginId, Long generatedBy, Long expiryAge, String expiryAgeTimeUnit, int noOfCodesToGenerate) {
      JSONObject verificationCodeDetails = new JSONObject();

      try {
         boolean isTempCodes = expiryAge != null && expiryAge > 0L;
         if (!isBackupVerificationCodeEnrolled(loginId, null, !isTempCodes)) {
            verificationCodeDetails = generateBackupVerificationCodes(loginId, expiryAge, expiryAgeTimeUnit, generatedBy, noOfCodesToGenerate);
         } else {
            verificationCodeDetails = getBackupVerificationCodeDetails(loginId, null, isTempCodes);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "", (Throwable)var7);
      }

      return verificationCodeDetails;
   }

   public static JSONObject generateBackupVerificationCodeDetails(JSONObject requestObject, Long loginId) throws Exception {
      try {
         removeBackupVerificationCodeEnrollment(loginId, true);
         JSONObject codeDetails = generateBackupVerificationCodes(loginId, -1L, "Minutes", loginId, 5);
         if (codeDetails.length() > 0) {
            setBackupCodeGenerationAudit(requestObject, 1);
         } else {
            setBackupCodeGenerationAudit(requestObject, 0);
         }

         return codeDetails;
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var3);
         setBackupCodeGenerationAudit(requestObject, 0);
         return null;
      }
   }

   public static JSONObject generateBackupVerificationCodes(Long loginId, Long expiryAge, String expiryAgeTimeUnit, Long generatedBy, int noOfCodes) {
      JSONObject codeDetails = new JSONObject();

      try {
         Long currentTime = System.currentTimeMillis();
         ADSResourceBundle rb = I18N.getInstance().getBundle(loginId);
         Row row = null;
         DataObject dObj = CommonUtil.getPersistenceLite().constructDataObject();
         int codeLength = getBackupVerificationCodeLength();
         String codeChars = !"idm.mfa.backup.verification_code.allowed_chars".equals(rb.getString("idm.mfa.backup.verification_code.allowed_chars"))
            ? rb.getString("idm.mfa.backup.verification_code.allowed_chars")
            : "abcdefghijklmnopqrstuvwxyz0123456789";
         JSONArray codeList = new JSONArray();

         for (int i = 0; i < noOfCodes; i++) {
            String verCode = StrUtil.generateUniqueCode(codeLength, codeChars, SecureRandomDRBGType.CTR_DRBG);
            row = new Row("IDMFMFABackupCode");
            row.set("LOGIN_ID", loginId);
            row.set("VERIFICATION_CODE", verCode);
            row.set("GENERATED_TIME", currentTime);
            row.set("EXPIRY_AGE", expiryAge);
            row.set("EXPIRY_AGE_TIME_UNIT", expiryAgeTimeUnit);
            row.set("GENERATED_BY", generatedBy);
            dObj.addRow(row);
            codeList.put(verCode);
         }

         CommonUtil.getPersistenceLite().add(dObj);
         codeList = formatBackupVerificationCodes(codeList);
         codeDetails.put("VERIFICATION_CODE", codeList);
         codeDetails.put("GENERATED_TIME", getFormatedDate(loginId, currentTime));
         codeDetails.put("EXPIRY_AGE", expiryAge);
         codeDetails.put("EXPIRY_AGE_TIME_UNIT", expiryAgeTimeUnit);
         codeDetails.put("IS_BACKUP_CODE_GENERATED", true);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var15);
      }

      return codeDetails;
   }

   public static void exportBackupVerificationCode(HttpServletRequest request, HttpServletResponse response, Long loginId) {
      try {
         String fileName = getBackupCodeDownloadFileName(loginId);
         String encodedFilename = URLEncoder.encode(fileName, "UTF-8").replace("+", "%20");
         response.setContentType("text/plain");
         response.setHeader("content-disposition", "attachment;filename=\"" + encodedFilename + "\"");
         String verificationCodeDetails = getBackupVerificationCodeExportContent(loginId);
         OutputStream out = response.getOutputStream();
         out.write(verificationCodeDetails.getBytes());
         out.close();
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var7);
      }
   }

   public static void printBackupVerificationCode(HttpServletRequest request, HttpServletResponse response, Long loginId) {
      StringBuilder bw = new StringBuilder();

      try {
         JSONObject backupCodesDetails = getBackupVerificationCodeDetails(loginId);
         MFADataProviderInterface dataProviderInterface = IDMAPIFactory.getInstance().getMFADataProvider();
         bw = dataProviderInterface.getBackupVerificationCodePrintContent(
            loginId, backupCodesDetails.getJSONArray("VERIFICATION_CODE"), backupCodesDetails.getString("GENERATED_TIME")
         );
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var6);
      }

      CommonUtil.setResponseText(response, bw.toString());
   }

   public static JSONObject emailBackupVerificationCode(Long loginId, JSONObject queryParams) {
      JSONObject result = new JSONObject();

      try {
         JSONObject mailProps = new JSONObject();
         ADSResourceBundle rb = I18N.getInstance().getBundle(loginId);
         String toMailId = queryParams.getString("TO_MAILID");
         boolean isValidEmailID = StringUtil.isValidEmail(toMailId, new String[0]);
         if (isValidEmailID) {
            String subject = rb.getString("idm.mfa.backup.backup_verification_code_email_subject");
            String message = getBackupVerificationCodeMailContent(loginId);
            mailProps.put("TO_ADDRESSES", toMailId);
            mailProps.put("SUBJECT", subject);
            mailProps.put("MESSAGE", message);
            mailProps.put("ENABLE_HTML_FORMAT", true);
            if (sendMail(mailProps)) {
               result.put("SUCCESS_MESSAGE", "idm.mfa.backup.successfully_sent_mail");
            } else {
               result.put("ERROR_MESSAGE", "idm.mfa.backup.unable_to_send_mail");
            }
         } else {
            result.put("ERROR_MESSAGE", "idm.mfa.backup.enter_valid_mail_address");
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var9);
      }

      return result;
   }

   public static String getBackupVerificationCodeMailContent(Long loginId) {
      String verificationCodeDetails = null;

      try {
         JSONObject backupCodesDetails = getBackupVerificationCodeDetails(loginId);
         MFADataProviderInterface dataProviderInterface = IDMAPIFactory.getInstance().getMFADataProvider();
         verificationCodeDetails = dataProviderInterface.getBackupVerificationCodeMailContent(
            loginId, backupCodesDetails.getJSONArray("VERIFICATION_CODE"), backupCodesDetails.getString("GENERATED_TIME")
         );
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var4);
      }

      return verificationCodeDetails;
   }

   public static String getBackupVerificationCodeExportContent(Long loginId) {
      String verificationCodeDetails = null;

      try {
         JSONObject backupCodesDetails = getBackupVerificationCodeDetails(loginId);
         MFADataProviderInterface dataProviderInterface = IDMAPIFactory.getInstance().getMFADataProvider();
         verificationCodeDetails = dataProviderInterface.getBackupVerificationCodeExportContent(
            loginId, backupCodesDetails.getJSONArray("VERIFICATION_CODE"), backupCodesDetails.getString("GENERATED_TIME")
         );
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var4);
      }

      return verificationCodeDetails;
   }

   public static void removeBackupVerificationCodeEnrollment(Long loginId, boolean isNeverExpireCodesOnly) {
      try {
         Criteria cr = new Criteria(Column.getColumn("IDMFMFABackupCode", "LOGIN_ID"), loginId, 0);
         cr = isNeverExpireCodesOnly ? cr.and(new Criteria(Column.getColumn("IDMFMFABackupCode", "EXPIRY_AGE"), -1L, 0)) : cr;
         CommonUtil.getPersistenceLite().delete(cr);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var3);
      }
   }

   public static boolean isBackupVerificationCodeEnrolled(Long loginId) {
      return isBackupVerificationCodeEnrolled(loginId, null);
   }

   public static boolean isBackupVerificationCodeEnrolled(Long loginId, Long generatedBy) {
      return isBackupVerificationCodeEnrolled(loginId, generatedBy, null);
   }

   public static boolean isBackupVerificationCodeEnrolled(Long loginId, Long generatedBy, Boolean isNeverExpireCodesOnly) {
      boolean isEnrolled = false;

      try {
         deleteExpiredBackupCodes(loginId);
         DataObject dObj = getBackupCodeDO(loginId, generatedBy, isNeverExpireCodesOnly);
         if (!dObj.isEmpty()) {
            isEnrolled = true;
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var5);
      }

      return isEnrolled;
   }

   public static void deleteExpiredBackupCodes(Long loginId) {
      try {
         DataObject dObj = getBackupCodeDO(loginId, null, false);
         if (!dObj.isEmpty()) {
            Long currentTime = System.currentTimeMillis();
            Iterator it = dObj.getRows("IDMFMFABackupCode");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String timeUnit = (String)r.get("EXPIRY_AGE_TIME_UNIT");
               Long expiryAge = (Long)r.get("EXPIRY_AGE");
               if ("Hours".equalsIgnoreCase(timeUnit)) {
                  expiryAge = expiryAge * 60L;
               } else if ("Days".equalsIgnoreCase(timeUnit)) {
                  expiryAge = expiryAge * 24L * 60L;
               }

               if ((Long)r.get("GENERATED_TIME") + expiryAge * 60L * 1000L < currentTime) {
                  dObj.deleteRow(r);
               }
            }

            CommonUtil.getPersistenceLite().update(dObj);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var7);
      }
   }

   public static boolean sendMail(JSONObject mailProps) throws Exception {
      try {
         MFADataProviderInterface dataProviderInterface = IDMAPIFactory.getInstance().getMFADataProvider();
         return dataProviderInterface.sendMail(mailProps);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var2);
         return false;
      }
   }

   public static String getFormatedDate(Long loginId, Long time) throws Exception {
      try {
         MFADataProviderInterface dataProviderInterface = IDMAPIFactory.getInstance().getMFADataProvider();
         return dataProviderInterface.getFormattedDate(loginId, time);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var3);
         return time.toString();
      }
   }

   public static int getBackupVerificationCodeLength() throws Exception {
      try {
         MFADataProviderInterface dataProviderInterface = IDMAPIFactory.getInstance().getMFADataProvider();
         int backupCodeLength = dataProviderInterface.getBackupVerificationCodeLength();
         return Math.min(32, Math.max(8, backupCodeLength));
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var2);
         return 12;
      }
   }

   public static boolean isBackupVerificationCodeEnabled(Long loginId) {
      try {
         MFADataProviderInterface dataProviderInterface = IDMAPIFactory.getInstance().getMFADataProvider();
         return dataProviderInterface.isBackupVerificationCodeEnabled(loginId);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var2);
         return false;
      }
   }

   public static boolean updateBackupCodeExpiryAge(Long codeUniqueId, Long expiryAge, String expiryAgeTimeUnit) {
      boolean status = true;

      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFMFABackupCode", "UNIQUE_ID"), codeUniqueId, 0);
         DataObject dObj = CommonUtil.getPersistenceLite().get("IDMFMFABackupCode", criteria);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("IDMFMFABackupCode");
            r.set("EXPIRY_AGE", expiryAge);
            r.set("EXPIRY_AGE_TIME_UNIT", expiryAgeTimeUnit);
            dObj.updateRow(r);
            CommonUtil.getPersistenceLite().update(dObj);
         }
      } catch (Exception var7) {
         status = false;
         logger.log(Level.SEVERE, "Exception", (Throwable)var7);
      }

      return status;
   }

   public static boolean isMailSettingsConfigured() {
      try {
         MFADataProviderInterface dataProviderInterface = IDMAPIFactory.getInstance().getMFADataProvider();
         return dataProviderInterface.isMailSettingsConfigured();
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var1);
         return false;
      }
   }

   public static String getBackupCodeDownloadFileName(Long loginId) throws Exception {
      try {
         MFADataProviderInterface dataProviderInterface = IDMAPIFactory.getInstance().getMFADataProvider();
         return dataProviderInterface.getBackupCodeDownloadFileName(loginId);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var2);
         return CommonUtil.getProductName().replaceAll(" ", "_") + "_Backup_Verification_Codes.txt";
      }
   }

   public static JSONObject getBackupVerificationCodeDetails(Long loginId) {
      return getBackupVerificationCodeDetails(loginId, loginId, false);
   }

   public static JSONObject getBackupVerificationCodeDetails(Long loginId, Long generatedBy, boolean isTempCodesOnly) {
      try {
         DataObject dObj = getBackupCodeDO(loginId, generatedBy, isTempCodesOnly ? false : null);
         if (!dObj.isEmpty()) {
            JSONObject codeDetails = new JSONObject();
            JSONArray verificationCodes = new JSONArray();
            Row row = dObj.getFirstRow("IDMFMFABackupCode");
            codeDetails.put("GENERATED_TIME", getFormatedDate(loginId, (Long)row.get("GENERATED_TIME")));
            codeDetails.put("EXPIRY_AGE", (Long)row.get("EXPIRY_AGE"));
            codeDetails.put("EXPIRY_AGE_TIME_UNIT", (String)row.get("EXPIRY_AGE_TIME_UNIT"));
            Iterator it = dObj.getRows("IDMFMFABackupCode");

            while (it.hasNext()) {
               row = (Row)it.next();
               String verCode = (String)row.get("VERIFICATION_CODE");
               verificationCodes.put(verCode);
            }

            codeDetails.put("VERIFICATION_CODE", formatBackupVerificationCodes(verificationCodes));
            return codeDetails;
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var9);
      }

      return null;
   }

   private static JSONArray formatBackupVerificationCodes(JSONArray verificationCodes) {
      try {
         for (int i = 0; i < verificationCodes.length(); i++) {
            String code = verificationCodes.getString(i);
            StringBuilder res = new StringBuilder();

            for (int k = 0; k < code.length() / 4; k++) {
               res.append(code.substring(k * 4, k * 4 + 4));
               res.append(" ");
            }

            if (code.length() % 4 != 0) {
               res.append(code.substring(code.length() - code.length() % 4, code.length()));
            }

            verificationCodes.put(i, res.toString());
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var5);
      }

      return verificationCodes;
   }

   public static String getBackupVerificationCodeGeneratedTime(Long loginId, Long generatedBy, boolean isNeverExpireCodes) {
      try {
         DataObject dObj = getBackupCodeDO(loginId, generatedBy, isNeverExpireCodes);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("IDMFMFABackupCode");
            Long time = (Long)r.get("GENERATED_TIME");
            return getFormatedDate(loginId, time);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var6);
      }

      return null;
   }

   public static JSONObject getRequiredBackupVerificationCodeDetails(String[] requiredColumns, Long loginId, Long generatedBy, boolean isTempCodesOnly) {
      JSONObject requiredValues = new JSONObject();

      try {
         DataObject dObj = getBackupCodeDO(loginId, generatedBy, isTempCodesOnly ? false : null);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("IDMFMFABackupCode");

            for (String colName : requiredColumns) {
               requiredValues.put(colName, r.get(colName));
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var11);
      }

      return requiredValues;
   }

   private static DataObject getBackupCodeDO(Long loginId, Long generatedBy, Boolean isNeverExpireCodes) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFMFABackupCode", "LOGIN_ID"), loginId, 0);
         criteria = generatedBy != null ? criteria.and(new Criteria(Column.getColumn("IDMFMFABackupCode", "GENERATED_BY"), generatedBy, 0)) : criteria;
         if (isNeverExpireCodes != null) {
            criteria = isNeverExpireCodes
               ? criteria.and(new Criteria(Column.getColumn("IDMFMFABackupCode", "EXPIRY_AGE"), -1L, 0))
               : criteria.and(new Criteria(Column.getColumn("IDMFMFABackupCode", "EXPIRY_AGE"), -1L, 1));
         }

         return CommonUtil.getPersistenceLite().get("IDMFMFABackupCode", criteria);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var4);
         return null;
      }
   }

   public static void setBackupCodeGenerationAudit(JSONObject requestObject, int statusType) throws Exception {
      try {
         MFADataProviderInterface dataProviderInterface = IDMAPIFactory.getInstance().getMFADataProvider();
         dataProviderInterface.auditBackupCodeGeneration(requestObject, System.currentTimeMillis(), statusType);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var3);
      }
   }
}
