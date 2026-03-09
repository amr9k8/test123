package com.manageengine.adssp.server.api.idmf;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.PersonalizeHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.idmf.fw.mfa.MFADataProviderInterface;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.io.File;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringEscapeUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMMFADataProviderImpl implements MFADataProviderInterface {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private static final String PRINT_BACKUPCODE_FILE = System.getProperty("user.dir")
      + File.separator
      + ".."
      + File.separator
      + "webapps"
      + File.separator
      + "adssp"
      + File.separator
      + "html"
      + File.separator
      + "PrintBackupCode.html";

   public boolean sendMail(JSONObject mailProps) throws Exception {
      boolean status = false;
      String mailResponse = "adssp.common.text.success";
      Long sentTime = System.currentTimeMillis();

      try {
         MailAction.sendMail(mailProps);
         status = true;
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in sendMail:IDMFMFADataProviderImpl ", (Throwable)var6);
         mailResponse = var6.getMessage();
      }

      AuditAPI.notifyDeliveryReport(
         AuthUtil.getUserCredential().getLoginName(),
         AuthUtil.getUserCredential().getDomainName(),
         mailProps.optString("TO_ADDRESSES"),
         "adssp.reports.audit_report.notification_delivery_report.backup_code_notificaiton",
         "adssp.reports.audit_report.notification_delivery_report.category.enduser",
         "adssp.reports.audit_report.notification_delivery_report.mail",
         mailResponse,
         mailProps.optString("TO_ADDRESSES")
      );
      return status;
   }

   public String getFormattedDate(Long loginId, Long time) throws Exception {
      return TimeZoneUtil.getTimeInCustomFormat(time, loginId, UserHandler.getUserAdapter().getLocale(loginId), true);
   }

   public String getBackupCodeDownloadFileName(Long loginId) throws Exception {
      JSONObject userProps = new JSONObject();
      UserUtil.getUserDetailsFromLoginId(loginId, new String[]{"NAME"}, userProps);
      return CommonUtil.getProductName().replaceAll(" ", "_") + "_" + userProps.optString("NAME", null) + "_Backup_Verification_Codes.txt";
   }

   public String getBackupVerificationCodeExportContent(Long loginId, JSONArray generatedCodes, String generatedTime) throws Exception {
      return this.getBackupVerificationCodeContent(loginId, generatedCodes, generatedTime, "EXPORT_CONTENT");
   }

   public String getBackupVerificationCodeMailContent(Long loginId, JSONArray generatedCodes, String generatedTime) throws Exception {
      return this.getBackupVerificationCodeContent(loginId, generatedCodes, generatedTime, "MAIL_CONTENT");
   }

   public String getBackupVerificationCodeContent(Long loginId, JSONArray generatedCodes, String generatedTime, String contentType) throws Exception {
      Long userLocaleId = ResourceBundleMgr.getInstance().getUserLocaleId(loginId);
      if (userLocaleId == -1L && (loginId == null || loginId != 1L)) {
         userLocaleId = ResourceBundleMgr.getInstance().getUserLocaleId(1L);
      }

      Locale locale = ResourceBundleMgr.getInstance().getLocale(userLocaleId);
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(locale);
      JSONObject userProps = new JSONObject();
      UserUtil.getUserDetailsFromLoginId(loginId, new String[]{"NAME", "DOMAINNAME"}, userProps);
      StringBuilder codeBuild = new StringBuilder();
      if (generatedCodes != null) {
         for (int i = 0; i < generatedCodes.length(); i++) {
            if (contentType.equalsIgnoreCase("EXPORT_CONTENT")) {
               codeBuild.append("     " + (i + 1) + ". " + generatedCodes.getString(i) + "\n");
            } else {
               codeBuild.append("&nbsp;" + (i + 1) + ". " + generatedCodes.getString(i) + "<br>");
            }
         }
      }

      if (contentType.equalsIgnoreCase("EXPORT_CONTENT")) {
         return MessageFormat.format(
            rb.getString("idm.mfa.backup.backup_verification_code_export_content"),
            userProps.optString("NAME", null),
            userProps.optString("DOMAINNAME", null),
            codeBuild.toString(),
            generatedTime
         );
      } else {
         String selfProductName = CommonUtil.getProductName();
         return MessageFormat.format(
            rb.getString("idm.mfa.backup.backup_verification_code_email_body"),
            userProps.optString("NAME", null),
            userProps.optString("DOMAINNAME", null),
            generatedTime,
            codeBuild.toString(),
            selfProductName
         );
      }
   }

   public StringBuilder getBackupVerificationCodePrintContent(Long loginId, JSONArray generatedCodes, String generatedTime) throws Exception {
      StringBuilder bw = new StringBuilder();

      try {
         JSONObject personalizeSettings = PersonalizeHandler.getUserPersonalizedSettings(loginId);
         Long userLocaleId = ResourceBundleMgr.getInstance().getUserLocaleId(loginId);
         if (userLocaleId == -1L && (loginId == null || loginId != 1L)) {
            userLocaleId = ResourceBundleMgr.getInstance().getUserLocaleId(1L);
         }

         Locale locale = userLocaleId >= 0L ? ResourceBundleMgr.getInstance().getLocale(userLocaleId) : ResourceBundleMgr.getInstance().getDefaultLocale();
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(locale);
         String browserTitle = rb.getString(personalizeSettings.optString("TITLE", "adssp.common.text.product_title"));
         JSONObject userProps = new JSONObject();
         UserUtil.getUserDetailsFromLoginId(loginId, new String[]{"NAME", "DOMAINNAME"}, userProps);
         String backupVCTableValue = "";

         for (int i = 0; i < generatedCodes.length(); i++) {
            backupVCTableValue = backupVCTableValue
               + "<tr> <td>"
               + StringEscapeUtils.escapeHtml4(Integer.toString(i + 1))
               + "</td> <td>"
               + StringEscapeUtils.escapeHtml4(generatedCodes.getString(i))
               + "</td> </tr>";
         }

         String printContent = FileUtil.getFileContent(PRINT_BACKUPCODE_FILE, null);
         printContent = printContent.replace("{BROWSER_TITLE}", browserTitle);
         printContent = printContent.replace("{BACKUP_VC_TITLE}", StringEscapeUtils.escapeHtml4(rb.getString("idm.mfa.backup.backup_verification_codes")));
         printContent = printContent.replace("{BACKUP_VC_DESC_HEADING}", StringEscapeUtils.escapeHtml4(rb.getString("idm.mfa.backup.description_heading")));
         printContent = printContent.replace(
            "{BACKUP_VC_DESC}", StringEscapeUtils.escapeHtml4(rb.getString("idm.mfa.backup.backup_verification_code_print_desc"))
         );
         printContent = printContent.replace("{BACKUP_VC_USERNAME_KEY}", StringEscapeUtils.escapeHtml4(rb.getString("idm.mfa.backup.user_name")));
         printContent = printContent.replace("{BACKUP_VC_USERNAME_VALUE}", StringEscapeUtils.escapeHtml4(userProps.optString("NAME", null)));
         printContent = printContent.replace("{BACKUP_VC_DOMAINNAME_KEY}", StringEscapeUtils.escapeHtml4(rb.getString("idm.common.text.domain_name")));
         printContent = printContent.replace("{BACKUP_VC_DOMAINNAME_VALUE}", StringEscapeUtils.escapeHtml4(userProps.optString("DOMAINNAME", null)));
         printContent = printContent.replace("{BACKUP_VC_GENERATED_TIME_KEY}", StringEscapeUtils.escapeHtml4(rb.getString("idm.mfa.backup.generated_time")));
         printContent = printContent.replace("{BACKUP_VC_GENERATED_TIME_VALUE}", StringEscapeUtils.escapeHtml4(generatedTime));
         printContent = printContent.replace("{BACKUP_VC_SER_NO_KEY}", StringEscapeUtils.escapeHtml4(rb.getString("idm.mfa.backup.serial_number")));
         printContent = printContent.replace("{BACKUP_VC_CODE_KEY}", StringEscapeUtils.escapeHtml4(rb.getString("idm.mfa.backup.backup_verification_code")));
         printContent = printContent.replace("{BACKUP_VC_TABLE_VALUE}", backupVCTableValue);
         bw.append(printContent);
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return bw;
   }

   public boolean isBackupVerificationCodeEnabled(Long loginId) throws Exception {
      try {
         Long policyId = ADSSPRoleHandler.isADSSPUser(loginId) ? PolicyHandler.getTechnicianPolicyID() : PolicyHandler.getPolicyId(loginId);
         String isBackupVCEnabled = MFAUtil.getRequiredPCValue(policyId, "BACKUP_VERIFICATION_CODE_ENABLED", "SSPSecurity");
         if (isBackupVCEnabled.equals("1")) {
            Integer regStatus = (Integer)DBUtil.getColumnValue(
               "SSPUserPropertyMap", "REGISTRATION_STATUS", new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0)
            );
            return regStatus != null && 1 == regStatus;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return false;
   }

   public boolean isMailSettingsConfigured() throws Exception {
      try {
         return MailHandler.isMailConfigured();
      } catch (Exception var2) {
         var2.printStackTrace();
         return false;
      }
   }

   public int getBackupVerificationCodeLength() throws Exception {
      try {
         String codeLength = ADSSPPersUtil.getSyMParameter("BACKUP_VERIFICATION_CODE_LENGTH");
         return codeLength != null ? Integer.parseInt(codeLength) : 12;
      } catch (Exception var2) {
         var2.printStackTrace();
         return 12;
      }
   }

   public void auditBackupCodeGeneration(JSONObject requestObject, Long time, int statusType) {
      try {
         HttpServletRequest request = IDMThreadLocal.getCurrentRequest();
         MFAUtil.parseRequest(IDMThreadLocal.getCurrentRequest(), requestObject);
         JSONObject reqHostDetails = com.manageengine.adssp.server.util.CommonUtil.getHostDetails(requestObject.getString("IP_ADDRESS"));
         MFAAudit.addMFAEnrollmentAudit(
            AuthUtil.getUserCredential().getLoginName(),
            AuthUtil.getUserCredential().getDomainName(),
            AuthUtil.getUserCredential().getLoginName(),
            AuthUtil.getUserCredential().getDomainName(),
            PolicyHandler.getPolicyName((Long)request.getSession().getAttribute("POLICY_ID")),
            MFAAudit.getMFAAuditTypeId("Enroll"),
            MFAAudit.getMFAEnrollmentModuleId("SELF_ENROLLMENT", MFAAudit.getMFAAccessEndPointID("PRODUCT")),
            MFAAudit.getMFAAccessModeId(requestObject),
            MFAConfigurationHandler.BACKUP_VC_AUTHENTICATOR_ID,
            "audit.action.backup_verification_code",
            time,
            reqHostDetails.optString("ip"),
            reqHostDetails.optString("host"),
            requestObject.optString("USER_AGENT"),
            statusType,
            statusType == 1 ? "adssp.common.text.success" : "adssp.common.text.failure"
         );
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in setBackupCodeGenerationAudit method", (Throwable)var6);
      }
   }
}
