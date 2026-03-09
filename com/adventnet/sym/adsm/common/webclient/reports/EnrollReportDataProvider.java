package com.adventnet.sym.adsm.common.webclient.reports;

import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.reports.LicensedUsersHandler;
import com.adventnet.sym.adsm.common.server.reports.enrollment.EnrollHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.webclient.util.ExportEnrollUtil;
import com.adventnet.sym.adsm.common.webclient.util.LicensedUsersUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRField;
import org.json.JSONObject;

public class EnrollReportDataProvider extends ReportBaseClass {
   private ArrayList list = null;
   private int index = -1;
   private String reportId = "";
   AdventNetResourceBundle rb = null;
   SimpleDateFormat simpleDateFormat = null;
   HashMap customDateFormatMap = new HashMap();
   public static final String LICENSE_REPORT = "107";

   public EnrollReportDataProvider(String repId, Hashtable props) {
      this.dataAvailable = false;

      try {
         this.reportId = repId;
         if (Long.parseLong(this.reportId) == 107L) {
            this.list = LicensedUsersUtil.getUsers(props);
         } else {
            this.list = ExportEnrollUtil.getUsers(props);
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
      String[] reportParamsKeys = new String[]{"samAccountName", "userdomainName", "osVersion", "deviceModel", "mobileAppStatus", "platform", "deviceUniqueId"};
      String TITLE = "TITLE";
      HashMap hm = new HashMap();
      hm.put("samAccountName", this.rb.getString("adssp.reports.common.text.sam_name"));
      hm.put("reportDesc", this.rb.getString("adssp.reports.common.text.description"));
      hm.put("reportGenTimeLabel", this.rb.getString("adssp.reports.common.text.generated_at"));
      hm.put("reportGenTimeValue", ((SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat")).format(new Date(System.currentTimeMillis())));
      if (this.reportId.equals("115")) {
         hm.put("TITLE", this.rb.getString("adssp.reports.audit_rep.ssp_push_registerd_device"));
         int len = EnrollHandler.PUSH_REG_DEVICE_COLUMNS_DISPLAY.length;

         while (len-- > 0) {
            hm.put(reportParamsKeys[len], this.rb.getString(EnrollHandler.PUSH_REG_DEVICE_COLUMNS_DISPLAY[len]));
         }
      } else {
         hm.put("displayName", this.rb.getString("adssp.reports.common.text.display_name_txt"));
         hm.put("ouName", this.rb.getString("adssp.common.text.ou_name"));
         if (this.reportId.equals("107")) {
            JSONObject disclaimerSettings = ADSSPPersUtil.getUserDisclaimerSettings();
            String isDisclaimerEnabled = disclaimerSettings.optString("USER_DISCLAIMER_ENABLE_STATUS");
            if ("true".equals(isDisclaimerEnabled)) {
               hm.put("isDisclaimerEnabled", this.rb.getString("true"));
            } else {
               hm.put("isDisclaimerEnabled", this.rb.getString("false"));
            }

            hm.put("disclaimerStatus", this.rb.getString("adssp.reports.lincensedUsers.Disclaimer_status"));
            hm.put("enrollStatus", this.rb.getString("adssp.reports.audit.licensedusers.table_enroll_status"));
            hm.put("TITLE", this.rb.getString("adssp.reports.audit.licensedUsers"));
            hm.put("licCountLabel", this.rb.getString("adssp.reports.audit.licensedUsers.export.lice_count"));
            hm.put("licCountNoteLabel", this.rb.getString("adssp.reports.audit.licensedUsers.export.lic_count_note"));
            int usedLicenseCount = LicensedUsersHandler.getUsedSSPRLicenseCount();
            String totalLicense = CommonUtil.getLicenseProperty("DomainUsers", "NumberOfUsers");
            hm.put("licCountLabelValue", usedLicenseCount + "/" + totalLicense);
         } else {
            hm.put("eMail", this.rb.getString("adssp.reports.common.text.e_mail"));
            hm.put("mobileNumber", this.rb.getString("adssp.reports.common.text.mob_num"));
            hm.put("enrollTime", this.rb.getString("adssp.reports.enroll_rep.enroll.head_enrolled_time"));
            hm.put("modifyTime", this.rb.getString("adssp.reports.enroll_rep.enroll.head_modified_time"));
            hm.put("registrationStatus", this.rb.getString("adssp.reports.enroll_rep.enroll.registration_status"));
         }

         if (this.reportId.equals("104")) {
            hm.put("TITLE", this.rb.getString("adssp.reports.enroll_rep.enroll.heading"));
         } else if (this.reportId.equals("105")) {
            hm.put("TITLE", this.rb.getString("adssp.common.text.non_enrolled_users"));
         }
      }

      return hm;
   }

   @Override
   public JRDataSource getJRDataSource() {
      return this;
   }

   public Object getFieldValue(JRField jRField) throws JRException {
      String fieldname = jRField.getName();
      Hashtable hash = (Hashtable)this.list.get(this.index);
      Object value = hash.get(fieldname);
      if (this.reportId.equals("104") && (fieldname.equalsIgnoreCase("ENROLLED_TIME") || fieldname.equalsIgnoreCase("MODIFIED_TIME"))) {
         if ((Long)value == 0L) {
            return this.rb.getString("adssp.reports.adreport.status.NA");
         }

         value = TimeZoneUtil.getTimeInCustomFormat((Long)value, this.customDateFormatMap, this.rb);
      }

      if (this.reportId.equals("115") && fieldname.equals("MAPP_STATUS")) {
         value = this.rb.getString((String)hash.get("MAPP_STATUS"));
      }

      if (this.reportId.equals("104") && fieldname.equalsIgnoreCase("REGISTRATION_STATUS")) {
         value = hash.containsKey("IS_PARTIALLY_ENROLLED") && hash.get("IS_PARTIALLY_ENROLLED") == 1
            ? this.rb.getString("adssp.reports.enroll.status.partial")
            : this.rb.getString("adssp.reports.enroll.status.fully_enrolled");
      } else if (fieldname.equalsIgnoreCase("REGISTRATION_STATUS") && value != null) {
         value = this.rb.getString(value.toString());
      }

      if (fieldname.equalsIgnoreCase("DISCLAIMER_STATUS") && hash.get("DISCLAIMER_STATUS") != null) {
         value = this.rb.getString((String)hash.get("DISCLAIMER_STATUS"));
      }

      return value;
   }

   public boolean next() throws JRException {
      this.index++;
      return this.index < this.list.size();
   }

   @Override
   public String getDesignFileName() {
      return this.reportId.equals("107") ? "LicenseReport" : "EnrollReport";
   }
}
