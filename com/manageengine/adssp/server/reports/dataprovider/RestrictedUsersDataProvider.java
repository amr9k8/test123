package com.manageengine.adssp.server.reports.dataprovider;

import com.manageengine.adssp.server.admin.RestrictUsersHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRField;
import org.json.JSONArray;
import org.json.JSONObject;

public class RestrictedUsersDataProvider extends ReportDataProvider {
   private JSONArray resultList = null;
   private int index = -1;
   private String reportId = "";
   ADSSPResourceBundle rb = null;
   SimpleDateFormat simpleDateFormat = null;
   JSONObject customDateFormatMap = new JSONObject();

   public RestrictedUsersDataProvider(JSONObject requestObj, HttpServletRequest request) {
      this.dataAvailable = false;

      try {
         this.reportId = request.getParameter("REPORT_ID");
         this.resultList = RestrictUsersHandler.getUsers(true, request, requestObj);
         if (this.resultList != null) {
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

   @Override
   public Map getReportParams() {
      HashMap hm = new HashMap();

      try {
         hm.put("TITLE", this.rb.getString("adssp.reports.restricted_users.heading"));
         hm.put("reportGenTimeLabel", this.rb.getString("adssp.reports.common.text.generated_at"));
         hm.put("reportGenTimeValue", ((SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat")).format(new Date(System.currentTimeMillis())));
         hm.put("displayName", this.rb.getString("adssp.reports.common.text.display_name_txt"));
         hm.put("samAccountName", this.rb.getString("adssp.reports.common.text.sam_name"));
         hm.put("ouName", this.rb.getString("adssp.common.text.ou_name"));
         hm.put("eMail", this.rb.getString("adssp.reports.common.text.e_mail"));
         hm.put("reportDesc", this.rb.getString("adssp.reports.common.text.description"));
         hm.put("reason", this.rb.getString("adssp.xml.attributedetails.reason"));
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return hm;
   }

   @Override
   public JRDataSource getJRDataSource() {
      return this;
   }

   public Object getFieldValue(JRField jRField) throws JRException {
      Object value = null;

      try {
         String fieldname = jRField.getName();
         JSONObject recordData = (JSONObject)this.resultList.get(this.index);
         value = recordData.get(fieldname);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return value;
   }

   public boolean next() throws JRException {
      this.index++;
      return this.index < this.resultList.length();
   }

   @Override
   public String getDesignFileName() {
      return "RestrictedUsersReport";
   }
}
