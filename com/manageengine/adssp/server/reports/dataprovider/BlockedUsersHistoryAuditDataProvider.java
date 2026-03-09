package com.manageengine.adssp.server.reports.dataprovider;

import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.audit.BlockedUsersHistoryAuditReportHandler;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRField;
import org.json.JSONObject;

public class BlockedUsersHistoryAuditDataProvider extends ReportDataProvider {
   private static final Logger LOGGER = Logger.getLogger(BlockedUsersHistoryAuditDataProvider.class.getName());
   private ArrayList list = null;
   private int index = -1;
   ADSSPResourceBundle rb = null;
   SimpleDateFormat simpleDateFormat = null;
   JSONObject customDateFormatMap = new JSONObject();
   JSONObject requestObj = null;

   public BlockedUsersHistoryAuditDataProvider(JSONObject requestObject, HttpServletRequest request, boolean export) {
      this.dataAvailable = false;
      this.requestObj = requestObject;

      try {
         JSONObject json = BlockedUsersHistoryAuditReportHandler.getBlockedUserAuditData(requestObject, export);
         this.list = (ArrayList)json.opt("RESULTLIST");
         if (this.list != null && this.list.size() > 0) {
            this.dataAvailable = true;
         }

         this.rb = ResourceBundleMgr.getInstance().getBundle(request);
         this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(requestObject);
         this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
      } catch (Exception var5) {
         this.dataAvailable = false;
         LOGGER.log(Level.SEVERE, "Exception while retrieving data in BlockedUsersHistoryAuditDataProvider constructor ", (Throwable)var5);
      }
   }

   public BlockedUsersHistoryAuditDataProvider(JSONObject props) {
      this.dataAvailable = false;

      try {
         JSONObject json = BlockedUsersHistoryAuditReportHandler.getBlockedUserAuditData(props);
         this.list = (ArrayList)json.opt("RESULTLIST");
         if (this.list != null && this.list.size() > 0) {
            this.dataAvailable = true;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while retrieving data in BlockedUsersHistoryAuditDataProvider constructor ", (Throwable)var3);
      }
   }

   @Override
   public JRDataSource getJRDataSource() {
      return this;
   }

   @Override
   public Map getReportParams() {
      try {
         if (this.rb == null) {
            this.rb = ResourceBundleMgr.getInstance().getBundle();
         }

         HashMap hm = new HashMap();
         hm.put("TITLE".toLowerCase(), this.rb.getString("adssp.reports.enroll_rep.blocked_user_audit_history"));
         hm.put("reportDesc", this.rb.getString("adssp.xml.attributedetails.description"));
         hm.put(
            "reportGenTimeValue",
            this.requestObj != null
               ? TimeZoneUtil.getTimeInCustomFormat(System.currentTimeMillis(), this.requestObj)
               : TimeZoneUtil.getTimeInCustomFormat(System.currentTimeMillis(), TimeZoneUtil.getCustomDateFormat(1L), this.rb)
         );
         hm.put("reportGenTimeLabel", this.rb.getString("adssp.reports.common.text.generated_at"));
         hm.put("reportGenTime", this.rb.getString("adssp.reports.common.text.generated_at"));
         hm.put("name", this.rb.getString("adssp.reports.enroll_rep.blocked_user_audit.name"));
         hm.put("blockedTime", this.rb.getString("adssp.reports.enroll_rep.blocked_user_audit.blocked_time"));
         hm.put("unblockTime", this.rb.getString("adssp.reports.enroll_rep.blocked_user_audit.unblock_time"));
         hm.put("badAttemptsCount", this.rb.getString("adssp.reports.enroll_rep.blocked_user_audit.bad_attempts_count"));
         hm.put("DOMAIN_NAME", this.rb.getString("adssp.common.text.domain_name"));
         hm.put("POLICY_NAME", this.rb.getString("adssp.admin.policies.policy_config.policy_name"));
         hm.put("date", hm.get("reportGenTimeValue"));
         return hm;
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception in getReportparams of blocked user audit ", (Throwable)var2);
         return null;
      }
   }

   @Override
   public String getDesignFileName() {
      return ReportHandler.getExportDesignFileName(String.valueOf(120));
   }

   public boolean next() throws JRException {
      this.index++;
      return this.index < this.list.size();
   }

   public Object getFieldValue(JRField jrField) throws JRException {
      try {
         String fieldName = jrField.getName();
         JSONObject hash = (JSONObject)this.list.get(this.index);
         Object value = hash.opt(fieldName);
         return value.toString();
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in get field value of blocked user audit ", (Throwable)var5);
         return null;
      }
   }

   @Override
   public Object getList() {
      return this.list;
   }
}
