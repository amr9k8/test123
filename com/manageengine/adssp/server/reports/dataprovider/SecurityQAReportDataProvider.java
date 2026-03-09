package com.manageengine.adssp.server.reports.dataprovider;

import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.sqa.SecurityQAReportHandler;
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

public class SecurityQAReportDataProvider extends ReportDataProvider {
   private ArrayList list = null;
   private int index = -1;
   ADSSPResourceBundle rb = null;
   SimpleDateFormat simpleDateFormat = null;
   JSONObject customDateFormatMap = new JSONObject();

   public SecurityQAReportDataProvider(HttpServletRequest request, JSONObject requestObj) {
      this.dataAvailable = false;

      try {
         this.rb = ResourceBundleMgr.getInstance().getBundle(request);
         this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(requestObj);
         this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
         JSONObject resultData = SecurityQAReportHandler.getUsersSecurityQAData(request, requestObj, true);
         this.list = (ArrayList)resultData.opt("RESULTLIST");
         if (this.list != null && this.list.size() > 0) {
            this.dataAvailable = true;
         }
      } catch (Exception var4) {
         this.dataAvailable = false;
         var4.printStackTrace();
      }
   }

   public SecurityQAReportDataProvider(JSONObject props) {
      this.dataAvailable = false;

      try {
         this.rb = ResourceBundleMgr.getInstance().getBundle();
         this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
         this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
         JSONObject resultData = SecurityQAReportHandler.getUsers(props);
         this.list = (ArrayList)resultData.opt("RESULTLIST");
         if (this.list != null && this.list.size() > 0) {
            this.dataAvailable = true;
         }
      } catch (Exception var3) {
         this.dataAvailable = false;
         var3.printStackTrace();
      }
   }

   @Override
   public Map getReportParams() {
      try {
         HashMap hm = new HashMap();
         hm.put("reportGenTimeLabel", this.rb.getString("adssp.reports.common.text.generated_at"));
         hm.put("title", this.rb.getString("adssp.reports.enroll_rep.sq_rep.heading"));
         hm.put("reportGenTime", this.rb.getString("adssp.reports.common.text.generated_at"));
         hm.put("reportDesc", this.rb.getString("adssp.reports.common.text.description"));
         hm.put("date", ((SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat")).format(new Date(System.currentTimeMillis())));
         return hm;
      } catch (Exception var2) {
         var2.printStackTrace();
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
         JSONObject hash = (JSONObject)this.list.get(this.index);
         return hash.get(fieldname);
      } catch (Exception var5) {
         var5.printStackTrace();
         return null;
      }
   }

   public boolean next() throws JRException {
      this.index++;
      return this.index < this.list.size();
   }

   @Override
   public String getDesignFileName() {
      return ReportHandler.getExportDesignFileName("109");
   }

   @Override
   public Object getList() {
      return this.list;
   }
}
