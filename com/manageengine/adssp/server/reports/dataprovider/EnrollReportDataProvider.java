package com.manageengine.adssp.server.reports.dataprovider;

import com.adventnet.sym.adsm.common.server.reports.LicensedUsersHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.enrollment.EnrollmentReportHandler;
import com.manageengine.adssp.server.reports.enrollment.FIDOCredentialsReportHandler;
import com.manageengine.adssp.server.reports.enrollment.OfflineMFAReportHandler;
import com.manageengine.adssp.server.reports.license.LicenseReportHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRField;
import org.json.JSONObject;

public class EnrollReportDataProvider extends ReportDataProvider {
   private ArrayList list = null;
   private int index = -1;
   private String reportId = "";
   ADSSPResourceBundle rb = null;
   SimpleDateFormat simpleDateFormat = null;
   JSONObject customDateFormatMap = new JSONObject();
   private int licUserCount = 0;
   public static final String LICENSE_REPORT = "107";

   public EnrollReportDataProvider(JSONObject requestObj, HttpServletRequest request) {
      this.dataAvailable = false;

      try {
         this.reportId = requestObj.optString("REPORT_ID");
         String domainName = requestObj.has("DOMAIN_NAME") ? requestObj.optString("DOMAIN_NAME", null) : null;
         if (!CommonUtil.isADSSPDomain(domainName)) {
            if (this.reportId.equals("107")) {
               this.list = LicenseReportHandler.getUsersData(request, requestObj, new JSONObject(), true);
            } else if (this.reportId.equals("116")) {
               this.list = OfflineMFAReportHandler.getReportData(requestObj, new JSONObject(), true);
            } else if (this.reportId.equals("117")) {
               this.list = FIDOCredentialsReportHandler.getCredentials(request, requestObj, new JSONObject(), true);
            } else {
               this.list = EnrollmentReportHandler.getUsersData(request, requestObj, new JSONObject(), true);
            }
         }

         if (this.list != null && !this.list.isEmpty()) {
            this.dataAvailable = true;
         }

         this.rb = ResourceBundleMgr.getInstance().getBundle(request);
         this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(requestObj);
         this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
      } catch (Exception var4) {
         this.dataAvailable = false;
         var4.printStackTrace();
      }
   }

   public EnrollReportDataProvider(String repId, JSONObject props) {
      this.dataAvailable = false;

      try {
         this.reportId = repId;
         if (Long.parseLong(this.reportId) == 107L) {
            this.list = LicenseReportHandler.getUsers(props);
         } else if (this.reportId.equals("116")) {
            this.list = OfflineMFAReportHandler.getUsers(props);
         } else if (this.reportId.equals("117")) {
            this.list = FIDOCredentialsReportHandler.getCredentials(props);
         } else {
            this.list = EnrollmentReportHandler.getUsers(props);
         }

         if (this.list != null && !this.list.isEmpty()) {
            this.dataAvailable = true;
         }

         this.rb = ResourceBundleMgr.getInstance().getBundle();
         this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
         this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
      } catch (Exception var4) {
         this.dataAvailable = false;
         var4.printStackTrace();
      }
   }

   @Override
   public Map getReportParams() {
      try {
         String[] reportParamsKeys = new String[]{
            "samAccountName", "userdomainName", "osVersion", "deviceModel", "mobileAppStatus", "platform", "deviceUniqueId"
         };
         String TITLE = "TITLE";
         HashMap hm = new HashMap();
         hm.put("samAccountName", this.rb.getString("adssp.reports.common.text.sam_name"));
         hm.put("reportDesc", this.rb.getString("adssp.reports.common.text.description"));
         hm.put("reportGenTimeLabel", this.rb.getString("adssp.reports.common.text.generated_at"));
         hm.put("reportGenTimeValue", ((SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat")).format(new Date(System.currentTimeMillis())));
         if (this.reportId.equals("115")) {
            hm.put("TITLE", this.rb.getString("adssp.reports.audit_rep.ssp_push_registerd_device"));
            int len = EnrollmentReportHandler.PUSH_REG_DEVICE_COLUMNS_DISPLAY.length;

            while (len-- > 0) {
               hm.put(reportParamsKeys[len], this.rb.getString(EnrollmentReportHandler.PUSH_REG_DEVICE_COLUMNS_DISPLAY[len]));
            }
         } else if (this.reportId.equals("116")) {
            hm.put("TITLE", this.rb.getString("adssp.reports.audit_rep.offline_mfa_enrolled_device"));
            hm.put("COMPUTER_NAME", this.rb.getString("adssp.reports.offlinemfa.text.machine_name"));
            hm.put("OS", this.rb.getString("adssp.common.text.operating_system"));
            hm.put("NAME", this.rb.getString("adssp.reports.common.text.sam_name"));
            hm.put("ENROLLED_TIME", this.rb.getString("adssp.reports.enroll_rep.enroll.head_enrolled_time"));
            hm.put("LAST_SYNCED_TIME", this.rb.getString("adssp.reports.offlinemfa.text.last_synced_time"));
         } else if (this.reportId.equals("117")) {
            hm.put("TITLE", this.rb.getString("adssp.reports.audit_rep.fido_credentials"));
            hm.put("NAME", this.rb.getString("adssp.reports.common.text.audit_login_name"));
            hm.put("FIDO_TYPE", this.rb.getString("adssp.reports.fido.credential_type"));
            hm.put("ENROLLED_CLIENT_USER_AGENT", this.rb.getString("adssp.reports.fido.registered_device_type"));
            hm.put("IS_BACKUP_ELIGIBLE", this.rb.getString("adssp.reports.fido.passkey"));
            hm.put("ENROLLED_TIME", this.rb.getString("adssp.reports.fido.enrolled_time"));
            hm.put("LAST_USED_TIME", this.rb.getString("adssp.reports.fido.last_used_time"));
            hm.put("LAST_USED_CLIENT_USER_AGENT", this.rb.getString("adssp.reports.fido.last_used_device_type"));
         } else {
            hm.put("displayName", this.rb.getString("adssp.reports.common.text.display_name_txt"));
            hm.put("ouName", this.rb.getString("adssp.common.text.ou_name"));
            if (this.reportId.equals("107")) {
               JSONObject disclaimerSettings = ADSSPPersUtil.getUserDisclaimerSettings();
               boolean isDisclaimerEnabled = disclaimerSettings.optBoolean("USER_DISCLAIMER_ENABLE_STATUS", false);
               if (isDisclaimerEnabled) {
                  hm.put("isDisclaimerEnabled", this.rb.getString("true"));
               } else {
                  hm.put("isDisclaimerEnabled", this.rb.getString("false"));
               }

               hm.put("disclaimerStatus", this.rb.getString("adssp.reports.lincensedUsers.Disclaimer_status"));
               hm.put("enrollStatus", this.rb.getString("adssp.reports.audit.licensedusers.table_enroll_status"));
               hm.put("emfaLicenseStatus", this.rb.getString("adssp.reports.audit.licensedusers.text_emfa_license_consumed"));
               hm.put("TITLE", this.rb.getString("adssp.reports.audit.licensedUsers"));
               hm.put("licCountLabel", this.rb.getString("adssp.reports.audit.licensedUsers.export.lice_count"));
               hm.put("emfaLicenseCountLabel", this.rb.getString("adssp.reports.audit.licensedUsers.export.emfa_lice_count"));
               hm.put("licCountNoteLabel", this.rb.getString("adssp.reports.audit.licensedUsers.export.lic_count_note"));
               int usedLicenseCount = LicensedUsersHandler.getUsedSSPRLicenseCount();
               int totalLicense = LicenseUtil.getPurchasedUserCountForSSPR();
               int usedUsersCountForEMFA = LicenseComponentUtil.getUsedLicenseCountForComponent(
                  LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId()
               );
               int purchaseCountForEMFA = LicenseUtil.getPurchasedUserCountforEMFA();
               hm.put(
                  "licCountLabelValue",
                  usedLicenseCount
                     + " "
                     + this.rb.getString("adssp.common.text.of")
                     + " "
                     + (totalLicense >= 1000000 ? this.rb.getString("adssp.tab.license.text.unlimited_license") : totalLicense)
               );
               hm.put(
                  "emfaLicenseCountLabelValue",
                  usedUsersCountForEMFA
                     + " "
                     + this.rb.getString("adssp.common.text.of")
                     + " "
                     + (purchaseCountForEMFA >= 1000000 ? this.rb.getString("adssp.tab.license.text.unlimited_license") : purchaseCountForEMFA)
               );
            } else {
               hm.put("reportGenTime", this.rb.getString("adssp.reports.common.text.generated_at"));
               hm.put("date", hm.get("reportGenTimeValue"));
            }

            if (this.reportId.equals("104")) {
               hm.put("TITLE".toLowerCase(), this.rb.getString("adssp.reports.enroll_rep.enroll.heading"));
            } else if (this.reportId.equals("105")) {
               hm.put("TITLE".toLowerCase(), this.rb.getString("adssp.common.text.non_enrolled_users"));
            }
         }

         return hm;
      } catch (Exception var10) {
         var10.printStackTrace();
         return null;
      }
   }

   @Override
   public JRDataSource getJRDataSource() {
      return this;
   }

   public Object getFieldValue(JRField jRField) throws JRException {
      try {
         String fieldname = jRField.getName();
         JSONObject userObj = (JSONObject)this.list.get(this.index);
         Object value = userObj.opt(fieldname);
         if (this.reportId.equals("104")
            && (fieldname.equalsIgnoreCase("ENROLLED_TIME") || fieldname.equalsIgnoreCase("MODIFIED_TIME"))
            && ((String)value).equalsIgnoreCase("adssp.reports.adreport.status.NA")) {
            return this.rb.getString("adssp.reports.adreport.status.NA");
         } else {
            if (this.reportId.equals("115") && fieldname.equals("MAPP_STATUS")) {
               value = this.rb.getString((String)userObj.get("MAPP_STATUS"));
            }

            if (value != null
               && (
                  fieldname.equalsIgnoreCase("DISCLAIMER_STATUS")
                     || fieldname.equalsIgnoreCase("EMFA_LICENSE_STATUS")
                     || fieldname.equalsIgnoreCase("REGISTRATION_STATUS")
               )) {
               value = this.rb.getString(value.toString());
            }

            return value;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
         return null;
      }
   }

   @Override
   public Object getList() {
      return this.list;
   }

   public boolean next() throws JRException {
      this.index++;
      return this.index < this.list.size();
   }

   @Override
   public String getDesignFileName() {
      return ReportHandler.getExportDesignFileName(this.reportId);
   }
}
