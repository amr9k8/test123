package com.adventnet.sym.adsm.common.webclient.reports;

import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.webclient.util.RestrictUsersUtil;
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

public class RestrictedUsersDataProvider extends ReportBaseClass {
   private ArrayList list = null;
   private int index = -1;
   private String reportId = "";
   AdventNetResourceBundle rb = null;
   SimpleDateFormat simpleDateFormat = null;
   HashMap customDateFormatMap = new HashMap();

   public RestrictedUsersDataProvider(ReportBean bean, HttpServletRequest request) {
      this.dataAvailable = false;

      try {
         this.reportId = request.getParameter("reportId");
         this.list = RestrictUsersUtil.getUsers(true, request, bean);
         if (this.list != null && !this.list.isEmpty()) {
            this.dataAvailable = true;
         }

         this.rb = ResourceBundleMgr.getInstance().getBundle(request);
         this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(request);
         this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
      } catch (Exception var4) {
         this.dataAvailable = false;
         var4.printStackTrace();
      }
   }

   @Override
   public Map getReportParams() {
      HashMap hm = new HashMap();
      hm.put("TITLE", this.rb.getString("adssp.reports.restricted_users.heading"));
      hm.put("reportGenTimeLabel", this.rb.getString("adssp.reports.common.text.generated_at"));
      hm.put("reportGenTimeValue", ((SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat")).format(new Date(System.currentTimeMillis())));
      hm.put("displayName", this.rb.getString("adssp.reports.common.text.display_name_txt"));
      hm.put("samAccountName", this.rb.getString("adssp.reports.common.text.sam_name"));
      hm.put("ouName", this.rb.getString("adssp.common.text.ou_name"));
      hm.put("eMail", this.rb.getString("adssp.reports.common.text.e_mail"));
      hm.put("reportDesc", this.rb.getString("adssp.reports.common.text.description"));
      hm.put("reason", this.rb.getString("adssp.xml.attributedetails.reason"));
      return hm;
   }

   @Override
   public JRDataSource getJRDataSource() {
      return this;
   }

   public Object getFieldValue(JRField jRField) throws JRException {
      String fieldname = jRField.getName();
      Hashtable hash = (Hashtable)this.list.get(this.index);
      return hash.get(fieldname);
   }

   public boolean next() throws JRException {
      this.index++;
      return this.index < this.list.size();
   }

   @Override
   public String getDesignFileName() {
      return "RestrictedUsersReport";
   }
}
