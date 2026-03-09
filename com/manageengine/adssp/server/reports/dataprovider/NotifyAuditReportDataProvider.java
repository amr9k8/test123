package com.manageengine.adssp.server.reports.dataprovider;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.adssp.server.configuration.SoonToExpireHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.AuditReportHandler;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.util.HtmlUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRField;
import org.json.JSONObject;

public class NotifyAuditReportDataProvider extends ReportDataProvider {
   private static Logger logger = Logger.getLogger(NotifyAuditReportDataProvider.class.getName());
   private ArrayList list = null;
   private int index = -1;
   private String reportId = "";
   ADSSPResourceBundle rb = null;
   SimpleDateFormat simpleDateFormat = null;
   JSONObject customDateFormatMap = new JSONObject();
   boolean isLastRunReport = false;

   public NotifyAuditReportDataProvider(JSONObject requestObject, HttpServletRequest request) {
      this.dataAvailable = false;

      try {
         this.reportId = requestObject.optString("REPORT_ID", null);
         if (requestObject.has("IS_LAST_RUN_REPORT")) {
            this.isLastRunReport = true;
            String uuId = requestObject.optString("UNIQUE_GENERATION_ID");
            JSONObject navigationDetails = new JSONObject(requestObject.optString("NAVIGATION_DETAILS"));
            navigationDetails.put("REPORT_TYPE", requestObject.get("REPORT_TYPE"));
            Long loginId = AuthUtil.getUserCredential().getLoginId();
            List<String> authorizedDomains = DomainHandler.getAllowedDomainList(loginId);
            JSONObject json = SoonToExpireHandler.getPasswordExpReportDetails(uuId, navigationDetails, "SSPSTEMailAudit", authorizedDomains);
            this.list = (ArrayList)json.opt("REPORT_DETAILS");
            this.isLastRunReport = true;
         } else {
            this.isLastRunReport = false;
            JSONObject json = AuditReportHandler.getAuditData(requestObject, true);
            this.list = (ArrayList)json.opt("RESULTLIST");
            if (this.list != null && this.list.size() > 0) {
               for (int i = 0; i < this.list.size(); i++) {
                  JSONObject resultRow = (JSONObject)this.list.get(i);
                  String userName = HtmlUtil.htmlUnescape(resultRow.optString("NAME", null));
                  String tempUserName = "";

                  for (int index = 0; index <= userName.length(); index += 40) {
                     tempUserName = tempUserName + userName.substring(index, Math.min(index + 40, userName.length())) + "";
                  }

                  resultRow.put("NAME", tempUserName);
               }
            }

            this.isLastRunReport = false;
         }

         if (this.list != null && this.list.size() > 0) {
            this.dataAvailable = true;
         }

         this.rb = ResourceBundleMgr.getInstance().getBundle(request);
         this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(requestObject);
         this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
      } catch (Exception var9) {
         this.dataAvailable = false;
         logger.log(Level.SEVERE, " Exception in NotifyAuditReportDataProvider", (Throwable)var9);
      }
   }

   public NotifyAuditReportDataProvider(String repId, JSONObject props) {
      this.dataAvailable = false;

      try {
         this.reportId = repId;
         JSONObject json = AuditReportHandler.getAuditData(this.reportId, props);
         this.list = (ArrayList)json.opt("RESULTLIST");
         if (this.list != null && this.list.size() > 0) {
            this.dataAvailable = true;
         }

         this.rb = ResourceBundleMgr.getInstance().getBundle();
         this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
         this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
      } catch (Exception var4) {
         this.dataAvailable = false;
         logger.log(Level.SEVERE, " Exception in NotifyAuditReportDataProvider", (Throwable)var4);
      }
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
         if (value != null) {
            return this.rb.handleGetObject(value.toString());
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return null;
   }

   public boolean next() throws JRException {
      this.index++;
      return this.index < this.list.size();
   }

   @Override
   public String getDesignFileName() {
      return this.reportId.equals(String.valueOf(110)) && this.isLastRunReport ? "NotifyAuditReport" : ReportHandler.getExportDesignFileName(this.reportId);
   }

   @Override
   public Map getReportParams() {
      try {
         HashMap hm = new HashMap();
         hm.put("reportGenTimeLabel", this.rb.getString("adssp.reports.common.text.generated_at"));
         hm.put("reportGenTimeValue", ((SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat")).format(new Date(System.currentTimeMillis())));
         hm.put("name", this.rb.getString("adssp.reports.common.text.user_name"));
         hm.put("action_name", this.rb.getString("adssp.reports.audit_rep.column.action_name"));
         hm.put("time", this.rb.getString("adssp.reports.common.text.audit_sent_on"));
         hm.put("domain_Name", this.rb.getString("adssp.common.text.domain_name"));
         hm.put("errorMessage", this.rb.getString("adssp.common.text.notification_delivery_status"));
         hm.put("notificationType", this.rb.getString("adssp.reports.audit_rep.column.notify_type"));
         hm.put("notificationSentTo", this.rb.getString("adssp.reports.audit_rep.column.notification_sent_to"));
         hm.put("reportGenTime", this.rb.getString("adssp.reports.common.text.generated_at"));
         hm.put("reportDesc", this.rb.getString("adssp.reports.common.text.description"));
         hm.put("date", hm.get("reportGenTimeValue"));
         if (this.reportId.equals("119")) {
            hm.put("TITLE".toLowerCase(), this.rb.getString("adssp.reports.audit_rep.pwd_acc_exp_notify_audit.title"));
         } else {
            hm.put(this.isLastRunReport ? "TITLE" : "TITLE".toLowerCase(), this.rb.getString("adssp.reports.audit_rep.notify_audit.title"));
         }

         hm.put("reportDesc", this.rb.getString("adssp.reports.common.text.description"));
         hm.put("schedulerName", this.rb.getString("adssp.common.text.scheduler_name"));
         hm.put("scheduleName", this.rb.getString("adssp.common.text.scheduler_name"));
         hm.put("notificationCategory", this.rb.getString("adssp.reports.audit_rep.column.category_name"));
         return hm;
      } catch (Exception var2) {
         logger.log(Level.SEVERE, " Exception in getReportParams", (Throwable)var2);
         return null;
      }
   }

   @Override
   public Object getList() {
      return this.list;
   }
}
