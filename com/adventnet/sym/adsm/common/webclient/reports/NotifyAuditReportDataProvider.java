package com.adventnet.sym.adsm.common.webclient.reports;

import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.webclient.util.ExportAuditUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRField;

public class NotifyAuditReportDataProvider extends ReportBaseClass {
   private ArrayList list = null;
   private int index = -1;
   private String reportId = "";
   AdventNetResourceBundle rb = null;
   SimpleDateFormat simpleDateFormat = null;
   HashMap customDateFormatMap = new HashMap();
   public static String ip = "";

   public NotifyAuditReportDataProvider(ReportBean bean, HttpServletRequest request) {
      Long[] loginId = null;
      this.dataAvailable = false;

      try {
         this.reportId = request.getParameter("reportId");
         this.list = ExportAuditUtil.getAuditLogs(true, bean, request);
         if (this.list != null && !this.list.isEmpty()) {
            this.dataAvailable = true;
         }

         this.rb = ResourceBundleMgr.getInstance().getBundle(request);
         this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(request);
         this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
      } catch (Exception var5) {
         this.dataAvailable = false;
         var5.printStackTrace();
      }
   }

   public NotifyAuditReportDataProvider(String repId, Hashtable props) {
      Long[] loginId = null;
      this.dataAvailable = false;

      try {
         this.reportId = repId;
         this.list = ExportAuditUtil.getAuditLogs(this.reportId, props);
         if (this.list != null && !this.list.isEmpty()) {
            this.dataAvailable = true;
         }

         this.rb = ResourceBundleMgr.getInstance().getBundle();
         this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
         this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
      } catch (Exception var5) {
         this.dataAvailable = false;
         var5.printStackTrace();
      }
   }

   @Override
   public Map getReportParams() {
      HashMap hm = new HashMap();
      hm.put("reportGenTimeLabel", this.rb.getString("adssp.reports.common.text.generated_at"));
      hm.put("reportGenTimeValue", ((SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat")).format(new Date(System.currentTimeMillis())));
      hm.put("name", this.rb.getString("adssp.reports.common.text.audit_login_name"));
      hm.put("action_name", this.rb.getString("adssp.reports.audit_rep.column.action_name"));
      hm.put("time", this.rb.getString("adssp.reports.common.text.audit_sent_on"));
      hm.put("domain_Name", this.rb.getString("adssp.common.text.domain_name"));
      hm.put("errorMessage", this.rb.getString("adssp.common.text.delivery_status"));
      hm.put("notificationType", this.rb.getString("adssp.reports.audit_rep.column.notify_type"));
      hm.put("TITLE", this.rb.getString("adssp.reports.audit_rep.notify_audit.title"));
      hm.put("reportDesc", this.rb.getString("adssp.reports.common.text.description"));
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
      return this.rb.handleGetObject(value.toString());
   }

   public boolean next() throws JRException {
      this.index++;
      return this.index < this.list.size();
   }

   @Override
   public String getDesignFileName() {
      return "NotifyAuditReport";
   }
}
