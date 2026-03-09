package com.manageengine.adssp.server.reports.dataprovider;

import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.AuditMgmtUtil;
import com.manageengine.adssp.server.reports.AuditReportHandler;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.audit.MFATrustReportHandler;
import com.manageengine.adssp.server.util.HtmlUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRField;
import org.json.JSONException;
import org.json.JSONObject;

public class AuditReportDataProvider extends ReportDataProvider {
   private static Logger logger = Logger.getLogger(AuditReportDataProvider.class.getName());
   private ArrayList list = null;
   private int index = -1;
   private String reportId = "";
   ADSSPResourceBundle rb = null;
   SimpleDateFormat simpleDateFormat = null;
   JSONObject customDateFormatMap = new JSONObject();
   private String ip = "";

   public AuditReportDataProvider(JSONObject requestObject, HttpServletRequest request) {
      this.dataAvailable = false;

      try {
         this.reportId = requestObject.optString("REPORT_ID", null);
         new JSONObject();
         if (AuditMgmtUtil.MFA_TRUST_REPORT_IDS.contains(this.reportId)) {
            this.list = MFATrustReportHandler.getUsersData(requestObject, new JSONObject(), true);
         } else {
            JSONObject e = AuditReportHandler.getAuditData(requestObject, true);
            this.list = (ArrayList)e.opt("RESULTLIST");
         }

         if (this.list != null && this.list.size() > 0) {
            for (int i = 0; i < this.list.size(); i++) {
               JSONObject resultRow = (JSONObject)this.list.get(i);
               if (resultRow.has("LOGIN_NAME")) {
                  String userName = HtmlUtil.htmlUnescape(resultRow.optString("LOGIN_NAME", null));
                  String tempUserName = "";

                  for (int index = 0; index <= userName.length(); index += 40) {
                     tempUserName = tempUserName + userName.substring(index, Math.min(index + 40, userName.length())) + "";
                  }

                  resultRow.put("LOGIN_NAME", tempUserName);
               }
            }

            this.dataAvailable = true;
         }

         this.rb = ResourceBundleMgr.getInstance().getBundle(request);
         this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(requestObject);
         this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
      } catch (Exception var9) {
         this.dataAvailable = false;
         logger.log(Level.SEVERE, " Exception in AuditReportDataProvider", (Throwable)var9);
      }
   }

   public AuditReportDataProvider(String repId, JSONObject props) {
      this.dataAvailable = false;

      try {
         this.reportId = repId;
         new JSONObject();
         JSONObject e;
         if (AuditMgmtUtil.MFA_TRUST_REPORT_IDS.contains(this.reportId)) {
            e = MFATrustReportHandler.getUsersData(props);
         } else {
            e = AuditReportHandler.getAuditData(this.reportId, props);
         }

         this.list = (ArrayList)e.opt("RESULTLIST");
         if (this.list != null && this.list.size() > 0) {
            this.dataAvailable = true;
         }

         this.rb = ResourceBundleMgr.getInstance().getBundle();
         this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
         this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
      } catch (Exception var4) {
         this.dataAvailable = false;
         logger.log(Level.SEVERE, " Exception in AuditReportDataProvider", (Throwable)var4);
      }
   }

   public boolean next() throws JRException {
      this.index++;
      return this.index < this.list.size();
   }

   @Override
   public String getDesignFileName() {
      return ReportHandler.getExportDesignFileName(this.reportId);
   }

   @Override
   public JRDataSource getJRDataSource() {
      return this;
   }

   public Object getFieldValue(JRField jRField) throws JRException {
      try {
         String fieldname = jRField.getName();
         JSONObject hash = (JSONObject)this.list.get(this.index);
         Object value = hash.opt(fieldname);
         value = value == null && !fieldname.equals("ERROR_MESSAGE") ? this.rb.getString("adssp.reports.adreport.status.NA") : value;
         new Properties();
         if (fieldname.equals("LOGIN_ID")) {
            return !this.reportId.equals("111") && !this.reportId.equals("136") ? (String)hash.get("NAME") : (String)hash.get("LOGIN_NAME");
         } else if (fieldname.equals("DOMAIN_NAME")) {
            return value.toString();
         } else if (fieldname.equals("TIME") || fieldname.equalsIgnoreCase("EXPIRY_TIME")) {
            return value.toString();
         } else if (fieldname.equals("IP")) {
            this.ip = (String)value;
            return this.ip;
         } else if (fieldname.equals("HOST")) {
            String host = (String)value;
            String hostStr = host;
            if (!this.ip.equalsIgnoreCase("") && !this.ip.equals(host)) {
               hostStr = host + "(" + this.ip + ")";
            }

            return hostStr;
         } else {
            if (fieldname.equals("ERROR_MESSAGE")) {
               value = value == null ? this.rb.handleGetObject("adssp.common.text.success") : this.rb.handleGetObject(value.toString());
            } else if (fieldname.equals("TYPE")) {
               value = this.rb.getString(value.toString());
            }

            return value;
         }
      } catch (JSONException var8) {
         logger.log(Level.SEVERE, " Exception in getFieldValue", (Throwable)var8);
         return null;
      }
   }

   @Override
   public Map getReportParams() {
      try {
         String TITLE = "TITLE".toLowerCase();
         HashMap hm = new HashMap();
         hm.put("reportGenTimeLabel", this.rb.getString("adssp.reports.common.text.generated_at"));
         hm.put("reportGenTimeValue", ((SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat")).format(new Date(System.currentTimeMillis())));
         hm.put("domain_Name", this.rb.getString("adssp.common.text.domain_name"));
         hm.put("reportGenTime", this.rb.getString("adssp.reports.common.text.generated_at"));
         hm.put("reportDesc", this.rb.getString("adssp.reports.common.text.description"));
         hm.put("date", hm.get("reportGenTimeValue"));
         if (this.reportId.equals("101")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.audit_rep.reset_audit.title"));
         } else if (this.reportId.equals("102")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.audit_rep.unlock_audit.title"));
         } else if (this.reportId.equals(String.valueOf(403))) {
            hm.put(TITLE, this.rb.getString("adssp.reports.audit_rep.agent.reset_audit.title"));
         } else if (this.reportId.equals(String.valueOf(404))) {
            hm.put(TITLE, this.rb.getString("adssp.reports.audit_rep.agent.unlock_audit.title"));
         } else if (this.reportId.equals("103")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.audit_rep.self_update_audit.title"));
         } else if (this.reportId.equals("106")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.audit_report.failed_identity_ver"));
         } else if (this.reportId.equals("118")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.audit_report.mfa_failure"));
         } else if (this.reportId.equals("108")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.audit_rep.change_pwd_audit.title"));
         } else if (this.reportId.equals("111")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.audit_rep.ssp_user_attempts.title"));
         } else if (this.reportId.equals("130")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.mfa_report.mfa_enrollment"));
         } else if (this.reportId.equals("131")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.mfa_report.mfa_usage_report"));
         } else if (this.reportId.equals("132")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.mfa_report.endpoint_mfa_usage"));
         } else if (this.reportId.equals("133")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.mfa_report.mobile_mfa_usage"));
         } else if (this.reportId.equals("134")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.mfa_report.backup_code_usage"));
         } else if (this.reportId.equals("136")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.mfa_report.trust_browser"));
         } else if (this.reportId.equals("137")) {
            hm.put(TITLE, this.rb.getString("adssp.reports.mfa_report.trust_devices"));
         } else if (this.reportId.equals(String.valueOf(113))) {
            hm.put("title", this.rb.getString("adssp.reports.audit_rep.application_access_report.title"));
            hm.put("date", hm.get("reportGenTimeValue"));
            hm.put("reportGenTime", this.rb.getString("adssp.reports.common.text.generated_at"));
         } else if (this.reportId.equals(String.valueOf(114))) {
            hm.put("title", this.rb.getString("adssp.reports.audit_rep.user_provisioning_report.title"));
            hm.put("date", hm.get("reportGenTimeValue"));
            hm.put("reportGenTime", this.rb.getString("adssp.reports.common.text.generated_at"));
         }

         return hm;
      } catch (Exception var3) {
         logger.log(Level.SEVERE, " Exception in getReportParams", (Throwable)var3);
         return null;
      }
   }

   @Override
   public Object getList() {
      return this.list;
   }
}
