package com.adventnet.sym.adsm.common.webclient.graphs;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.ads.fw.i18n.I18NUtil;
import com.manageengine.ads.fw.layout.ComponentDataProvider;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.dashboard.DashboardHandler;
import com.manageengine.adssp.server.util.UserUtil;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class GraphDataProvider implements ComponentDataProvider {
   private boolean isDataAvailable = false;

   public boolean isDataAvailable() {
      return this.isDataAvailable;
   }

   public JSONObject getDataModel(HttpServletRequest request, JSONObject dataModel) {
      try {
         JSONObject graphModel = this.getGraphModel(dataModel.getLong("componentId"));
         String domainName = dataModel.optString("domainName", null);
         JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
         if (domainDetails.length() != 0 && !"localusers.domain".equalsIgnoreCase(domainName)) {
            domainName = domainDetails.optString("DOMAIN_NAME", null);
         }

         graphModel.put("GRAPH_TYPE", dataModel.optString("type", null));
         graphModel.put("DOMAIN_NAME", domainName);
         graphModel.put("DURATION", dataModel.optString("duration", null));
         graphModel.put("LOCALE", dataModel.has("locale") ? dataModel.get("locale") : null);
         dataModel.put("GRAPH_MODEL", graphModel);
         dataModel.put("GRAPH_DATA", this.getGraphData(graphModel, request));
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return dataModel;
   }

   private JSONObject getGraphData(JSONObject dataModel, HttpServletRequest request) {
      JSONObject graphData = new JSONObject();
      JSONObject graphReportCounts = new JSONObject();
      JSONObject graphReportURLs = new JSONObject();
      JSONObject graphOrder = new JSONObject();
      String isProductUser = request.getParameter("isProductUser");
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long loginId = UserUtil.getLoginId(request);
         if (dataModel.has("LOCALE")) {
            rb = ResourceBundleMgr.getInstance().getBundle(I18NUtil.getLocale(dataModel.optString("LOCALE", null)));
         }

         String domainName = dataModel.optString("DOMAIN_NAME", null);
         String reportName = dataModel.optString("GRAPH_NAME", null);
         String domainFlatName = DomainHandler.getDomainName("DOMAIN_NAME", domainName);
         if (reportName.equals("USER_REPORT_GRAPH")) {
            Hashtable userRepProps = ReportHandler.getDailyReportResults(domainName, loginId);
            Hashtable resCount = (Hashtable)userRepProps.get(domainName);
            if (resCount != null && !resCount.isEmpty()) {
               Properties userProps = (Properties)resCount.get("count");
               Properties reportProps = (Properties)resCount.get("generationIds");
               graphReportCounts.put(
                  rb.getString("adssp.xml.schedule.name.dashboard_lockedoutuser"), (Integer)userProps.get("adssp.reports.audit_rep.users.locked_out")
               );
               graphReportCounts.put(
                  rb.getString("adssp.xml.schedule.name.dashboard_soontoexpireuser"), (Integer)userProps.get("adssp.xml.reports.soon_to_expire_pwd")
               );
               graphReportCounts.put(rb.getString("adssp.xml.schedule.name.dashboard_pwdexpireduser"), (Integer)userProps.get("adssp.xml.reports.pwd_expired"));
               Iterator iterator = (Iterator)userProps.keys();

               while (iterator.hasNext()) {
                  String key = (String)iterator.next();
                  if ((Integer)userProps.get(key) != 0) {
                     this.isDataAvailable = true;
                     break;
                  }
               }

               Criteria criteria = new Criteria(Column.getColumn("ADSDataProvider", "GRAPH_ID"), dataModel.optString("GRAPH_ID", null), 0);
               DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSDataProvider", criteria);
               if (!dO.isEmpty()) {
                  Iterator it = dO.getRows("ADSDataProvider");

                  while (it.hasNext()) {
                     Row r = (Row)it.next();
                     String url = (String)r.get("URL");
                     String dUrl = (String)r.get("DIRECT_URL");
                     String gen = (String)r.get("GEN_ID");
                     String fqpUrl = com.manageengine.ads.fw.util.CommonUtil.getFQPURL(dUrl, request);
                     url = url.replace("${UR}", isProductUser != null ? fqpUrl : dUrl);
                     url = url.replace("${GID}", String.valueOf(reportProps.get(gen)));
                     url = url.replace("${DN}", domainName);
                     url = url.replace("${TITLE}", rb.getString((String)r.get("DISPLAY_NAME")));
                     graphReportURLs.put(rb.getString((String)r.get("DISPLAY_NAME")), url);
                     graphOrder.put(r.get("PRIORITY_ID").toString(), rb.getString((String)r.get("DISPLAY_NAME")));
                  }
               }
            }
         } else if (reportName.equals("ENROLLMENT_REPORT_GRAPH")) {
            JSONObject userEnrollmentData = DashboardHandler.getUserEnrollmentData(loginId, domainName);
            int nonEnrolledUsers = userEnrollmentData.optInt("NON_ENROLLED_USERS_COUNT", 0);
            int enrolledUsers = userEnrollmentData.optInt("ENROLLED_USERS_COUNT", 0);
            if (nonEnrolledUsers != 0 || enrolledUsers != 0) {
               this.isDataAvailable = true;
            }

            graphReportCounts.put(rb.getString("adssp.dashboard.summary.graph.caption_non_enrolled_users"), nonEnrolledUsers);
            graphReportCounts.put(rb.getString("adssp.common.text.enrolled_users"), enrolledUsers);
            Criteria criteria = new Criteria(Column.getColumn("ADSDataProvider", "GRAPH_ID"), dataModel.optString("GRAPH_ID", null), 0);
            DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSDataProvider", criteria);
            if (!dO.isEmpty()) {
               Iterator it = dO.getRows("ADSDataProvider");

               while (it.hasNext()) {
                  Row r = (Row)it.next();
                  String url = (String)r.get("URL");
                  String dUrl = (String)r.get("DIRECT_URL");
                  String fqpUrl = com.manageengine.ads.fw.util.CommonUtil.getFQPURL(dUrl, request);
                  url = url.replace("${UR}", isProductUser != null ? fqpUrl : dUrl);
                  url = url.replace(
                     "${DNC}", "localusers.domain".equalsIgnoreCase(domainName) ? "localusers.domain" : DomainHandler.getDefaultNamingContext(domainName)
                  );
                  url = url.replace("${DN}", domainName);
                  url = url.replace("${TITLE}", rb.getString((String)r.get("DISPLAY_NAME")));
                  graphReportURLs.put(rb.getString((String)r.get("DISPLAY_NAME")), url);
                  graphOrder.put(r.get("PRIORITY_ID").toString(), rb.getString((String)r.get("DISPLAY_NAME")));
               }
            }
         } else if (reportName.equals("AUDIT_REPORT_GRAPH")) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd MM yyyy");
            Calendar cal = Calendar.getInstance();
            long toTime = cal.getTime().getTime();
            String toTimeFormat = sdf.format(toTime);
            cal.set(11, 0);
            cal.set(12, 0);
            cal.set(13, 0);
            int duration = dataModel.getInt("DURATION");
            cal.add(5, -duration);
            long fromTime = cal.getTime().getTime();
            String fromTimeFormat = sdf.format(fromTime);
            Map countQueryMap = new HashMap();
            countQueryMap.put("domain", domainFlatName);
            countQueryMap.put("startTime", fromTime);
            countQueryMap.put("endTime", toTime);
            if (loginId != null) {
               countQueryMap.put("LOGIN_ID", loginId);
            }

            int[] auditReportCount = AuditAPI.getInstance().getAuditCount(countQueryMap, true);

            for (int k = 0; k < auditReportCount.length; k++) {
               if (auditReportCount[k] != 0) {
                  this.isDataAvailable = true;
                  break;
               }
            }

            graphReportCounts.put(rb.getString("adssp.common.text.reset_password"), auditReportCount[0]);
            graphReportCounts.put(rb.getString("adssp.common.text.unlock_account"), auditReportCount[1]);
            graphReportCounts.put(rb.getString("adssp.common.text.self_update"), auditReportCount[2]);
            graphReportCounts.put(rb.getString("adssp.common.text.mfa_report.failures"), auditReportCount[3]);
            graphReportCounts.put(rb.getString("adssp.common.text.change_password"), auditReportCount[4]);
            Criteria criteria = new Criteria(Column.getColumn("ADSDataProvider", "GRAPH_ID"), dataModel.optString("GRAPH_ID", null), 0);
            DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSDataProvider", criteria);
            if (!dO.isEmpty()) {
               Iterator it = dO.getRows("ADSDataProvider");

               while (it.hasNext()) {
                  Row r = (Row)it.next();
                  String url = (String)r.get("URL");
                  String dUrl = (String)r.get("DIRECT_URL");
                  String fqpUrl = com.manageengine.ads.fw.util.CommonUtil.getFQPURL(dUrl, request);
                  url = url.replace("${UR}", isProductUser != null ? fqpUrl : dUrl);
                  url = url.replace("${FTF}", fromTimeFormat);
                  url = url.replace("${TTF}", toTimeFormat);
                  url = url.replace("${DN}", domainName);
                  url = url.replace("${DFN}", domainFlatName);
                  url = url.replace("${TITLE}", rb.getString((String)r.get("DISPLAY_NAME")));
                  graphReportURLs.put(rb.getString((String)r.get("DISPLAY_NAME")), url);
                  graphOrder.put(r.get("PRIORITY_ID").toString(), rb.getString((String)r.get("DISPLAY_NAME")));
               }
            }
         }

         graphData.put("REPORT_COUNTS", graphReportCounts);
         graphData.put("REPORT_URLS", graphReportURLs);
         graphData.put("REPORT_ORDER", graphOrder);
      } catch (Exception var31) {
         var31.printStackTrace();
      }

      return graphData;
   }

   private JSONObject getGraphModel(Long graphId) {
      JSONObject graphModel = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSGraphs", "GRAPH_ID"), graphId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSGraphs", c);
         Row graphRow = dO.getRow("ADSGraphs");

         for (String col : graphRow.getColumns()) {
            graphModel.put(col, graphRow.get(col));
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return graphModel;
   }
}
