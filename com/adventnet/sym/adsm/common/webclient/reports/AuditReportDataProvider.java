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

public class AuditReportDataProvider extends ReportBaseClass {
   private ArrayList list = null;
   private int index = -1;
   private String reportId = "";
   AdventNetResourceBundle rb = null;
   SimpleDateFormat simpleDateFormat = null;
   HashMap customDateFormatMap = new HashMap();

   public AuditReportDataProvider(ReportBean bean, HttpServletRequest request) {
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

   public AuditReportDataProvider(String repId, Hashtable props) {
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
      hm.put("loginName", this.rb.getString("adssp.reports.common.text.audit_login_name"));
      hm.put("userName", this.rb.getString("adssp.reports.common.text.audit_user_name"));
      hm.put("time", this.rb.getString("adssp.reports.common.text.audit_time"));
      hm.put("fromAddress", this.rb.getString("adssp.reports.common.text.audit_from_adress"));
      hm.put("domain_Name", this.rb.getString("adssp.common.text.domain_name"));
      hm.put("errorMessage", this.rb.getString("adssp.reports.common.text.status"));
      hm.put("reportDesc", this.rb.getString("adssp.reports.common.text.description"));
      if (this.reportId.equals("101")) {
         hm.put("type", this.rb.getString("adssp.common.text.type"));
         hm.put("TITLE", this.rb.getString("adssp.reports.audit_rep.reset_audit.title"));
      } else if (this.reportId.equals("102")) {
         hm.put("type", this.rb.getString("adssp.common.text.type"));
         hm.put("TITLE", this.rb.getString("adssp.reports.audit_rep.unlock_audit.title"));
      } else if (this.reportId.equals("103")) {
         hm.put("TITLE", this.rb.getString("adssp.reports.audit_rep.self_update_audit.title"));
      } else if (this.reportId.equals("106")) {
         hm.put("type", this.rb.getString("adssp.common.text.identity_type"));
         hm.put("TITLE", this.rb.getString("adssp.reports.audit_report.failed_identity_ver"));
      } else if (this.reportId.equals("108")) {
         hm.put("type", this.rb.getString("adssp.common.text.type"));
         hm.put("TITLE", this.rb.getString("adssp.reports.audit_rep.change_pwd_audit.title"));
      } else if (this.reportId.equals("111")) {
         hm.put("type", this.rb.getString("adssp.common.text.type"));
         hm.put("TITLE", this.rb.getString("adssp.reports.audit_rep.ssp_user_attempts.title"));
      }

      return hm;
   }

   @Override
   public JRDataSource getJRDataSource() {
      return this;
   }

   @Deprecated
   public Object getFieldValue(JRField jRField) throws JRException {
      return null;
   }

   public boolean next() throws JRException {
      this.index++;
      return this.index < this.list.size();
   }

   @Override
   public String getDesignFileName() {
      return " 101 102 111 ".contains(this.reportId) ? "UserAttemptsAuditReport" : "AuditReport";
   }
}
