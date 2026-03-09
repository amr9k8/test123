package com.manageengine.adssp.server.dashboard;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import com.adventnet.sym.adsm.common.server.scheduler.ScheduleReportsHandler;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.i18n.I18NUtil;
import com.manageengine.ads.fw.layout.ComponentDataProvider;
import com.manageengine.ads.fw.layout.ComponentGenerator;
import com.manageengine.ads.fw.layout.LayoutBean;
import com.manageengine.ads.fw.layout.customization.TabsHandler;
import com.manageengine.ads.fw.taglib.LayoutTag;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.reports.enrollment.EnrolledUsersReportUtil;
import com.manageengine.adssp.server.reports.enrollment.NonEnrolledUsersReportUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.batik.transcoder.Transcoder;
import org.apache.batik.transcoder.TranscoderInput;
import org.apache.batik.transcoder.TranscoderOutput;
import org.apache.fop.svg.PDFTranscoder;
import org.json.JSONArray;
import org.json.JSONObject;

public class DashboardHandler implements DashboardConstants {
   private static Logger out = Logger.getLogger(DashboardHandler.class.getName());

   public static JSONObject getContainerData(HttpServletRequest request) throws Exception {
      JSONObject params = new JSONObject(request.getParameter("dashboardparams"));
      return getContainerData(request, params, false);
   }

   public static JSONObject getContainerData(HttpServletRequest request, JSONObject params, boolean formatLHSForAD360) throws Exception {
      LayoutBean layout = new LayoutBean();
      JSONObject layoutDataModel = layout.getLayout(params.getLong("userId"), null);
      Long layoutId = layoutDataModel.getLong("LAYOUT_ID");
      Long tabId = TabsHandler.getDefaultTabId(layoutId);
      return getContainerData(layout, request, params, tabId, formatLHSForAD360);
   }

   public static JSONObject getContainerData(LayoutBean layout, HttpServletRequest request, JSONObject params, Long tabId, boolean formatLHSForAD360) throws Exception {
      ADSResourceBundle rb = params.has("locale")
         ? I18N.getInstance().getBundle(I18NUtil.getLocale(params.optString("locale", null)))
         : I18N.getInstance().getBundle(request);
      JSONObject adsLHSContainers = layout.getTabContainerDetails(tabId, rb, false, request);
      if (formatLHSForAD360) {
         formatLHSContainerDataForAD360(adsLHSContainers, params.optString("domainName"));
      } else {
         formatLHSForADSSP(adsLHSContainers, params.optString("domainName"));
      }

      return adsLHSContainers;
   }

   private static void formatLHSForADSSP(JSONObject adsLHSContainers, String domainName) throws Exception {
      JSONArray lhsContainersData = adsLHSContainers.getJSONArray("DATA");
      JSONArray lhsData = lhsContainersData.getJSONArray(0);

      for (int index = 0; index < lhsData.length(); index++) {
         JSONObject eachData = lhsData.optJSONObject(index);
         String containerWidth = "6";
         Long containerId = eachData.optLong("CONTAINER_ID");
         if ("localusers.domain".equalsIgnoreCase(domainName)) {
            containerWidth = "12";
            if (containerId != 2L) {
               lhsData.remove(index);
               index--;
               continue;
            }
         }

         if (eachData.optLong("CONTAINER_ID") == 3L) {
            containerWidth = "12";
         }

         eachData.put("CONTAINER_WIDTH", containerWidth);
      }

      adsLHSContainers.put("DATA", lhsData);
   }

   private static void formatLHSContainerDataForAD360(JSONObject adsLHSContainers, String domainName) throws Exception {
      JSONArray lhsContainersData = adsLHSContainers.getJSONArray("DATA");
      JSONArray lhsData = new JSONArray();
      JSONArray lhsContainersRowData = new JSONArray();

      for (int i = 0; i < lhsContainersData.length(); i++) {
         try {
            JSONArray containers = lhsContainersData.getJSONArray(i);

            for (int j = 0; j < containers.length(); j++) {
               JSONObject containerData = containers.getJSONObject(j);
               containerData.put("MENUS", new JSONArray());
               containerData.put("IS_CUSTOMIZABLE", false);
               containerData.put("WIDTH", "50");
               lhsContainersRowData.put(containerData);
               if (j > 0 || containers.length() == 1) {
                  lhsData.put(lhsContainersRowData);
                  lhsContainersRowData = new JSONArray();
               }
            }
         } catch (Exception var9) {
            var9.printStackTrace();
         }
      }

      adsLHSContainers.put("DATA", lhsData);
   }

   public static String loadDashboardComponent(HttpServletRequest request, HttpServletResponse response) {
      response.setContentType("text/html;charset=UTF-8");
      String status = null;
      String forward = "unavailable";

      try {
         JSONObject responseobj = new JSONObject();
         String paramsStr = StringUtil.htmlUnescape(request.getParameter("params"));
         JSONObject params = new JSONObject(paramsStr);
         Boolean isEmbedDashboard = params.optBoolean("isEmbedDashboard");
         String selectedDomain = params.optString("domainName");
         if (!isEmbedDashboard && selectedDomain != null && !selectedDomain.isEmpty()) {
            Long currentLoginId = AuthUtil.getUserCredential().getLoginId();
            ArrayList<String> allowedDomainList = DomainHandler.getAllowedDomainList(currentLoginId);
            Boolean isLocalUserDomain = "localusers.domain".equalsIgnoreCase(selectedDomain);
            if (isLocalUserDomain && !ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)request.getSession().getAttribute("ROLES"))
               || !isLocalUserDomain && !allowedDomainList.contains(selectedDomain)) {
               params.put("domainName", allowedDomainList.get(0));
            }
         }

         Long conId = Long.parseLong(params.optString("containerId", null));
         Long layoutTagId = params.has("layoutTagId") ? params.getLong("layoutTagId") : 1L;
         LayoutTag layoutTag = LayoutTag.getLayoutTag(layoutTagId);
         layoutTag.setParams(params);
         request.setAttribute("layoutTag", layoutTag);
         ADSResourceBundle rb = params.has("locale")
            ? I18N.getInstance().getBundle(I18NUtil.getLocale(params.optString("locale", null)))
            : I18N.getInstance().getBundle(request);
         JSONObject containerComponent = new LayoutBean(request).getContainerComponent(conId);
         if (containerComponent.length() != 0) {
            String dataProvider = containerComponent.optString("DATA_PROVIDER_CLASS", null);
            if (containerComponent.has("COMPONENT_ID")) {
               params.put("componentId", containerComponent.getLong("COMPONENT_ID"));
            }

            Class classToInvoke = Class.forName(dataProvider);
            ComponentDataProvider componentDataProvider = (ComponentDataProvider)classToInvoke.newInstance();
            JSONObject dataModel = componentDataProvider.getDataModel(request, params);
            if (componentDataProvider.isDataAvailable()) {
               if (containerComponent.has("NAME")) {
                  forward = containerComponent.optString("NAME", null);
               }

               if (containerComponent.has("GENERATOR_CLASS")) {
                  try {
                     String generator = containerComponent.optString("GENERATOR_CLASS", null);
                     classToInvoke = Class.forName(generator);
                     ComponentGenerator componentGenerator = (ComponentGenerator)classToInvoke.newInstance();
                     JSONObject componentModel = componentGenerator.generate(dataModel, new com.manageengine.ads.fw.common.i18n.ADSResourceBundle[]{rb});
                     if (params.has("isEmber") && params.getBoolean("isEmber")) {
                        responseobj = getHighChartData(componentModel, params.optString("type", null), params.getLong("containerId"), rb);
                        response.getWriter().write(responseobj.toString());
                        return null;
                     }

                     if (componentModel.has("responseType") && componentModel.optString("responseType", null).equalsIgnoreCase("JSON")) {
                        response.getWriter().write(componentModel.toString());
                        return null;
                     }

                     request.setAttribute("COMPONENT_MODEL", componentModel);
                     out.log(Level.INFO, "COMPONENT_MODEL " + componentModel);
                  } catch (Exception var21) {
                     forward = "unavailable";
                     out.log(Level.INFO, "Error in Generating the Component!");
                     status = "ads.home.layout.container.component_no_comp_avail";
                     if (params.has("isEmber") && params.getBoolean("isEmber")) {
                        JSONObject data = new JSONObject();
                        data.put("COMPONENT_ERROR_MESSAGE", rb.getString("ads.home.layout.container.component_no_comp_avail"));
                        data.put("PRODUCT_NAME", CommonUtil.getProductName());
                        responseobj.put("NAME", "service-unavailable");
                        responseobj.put("DATA", data);
                        responseobj.put("IS_CUSTOM", true);
                        response.getWriter().write(responseobj.toString());
                        return null;
                     }
                  }
               }

               request.setAttribute("DATA_MODEL", dataModel);
            } else {
               if (params.has("isEmber") && params.getBoolean("isEmber")) {
                  responseobj.put("NAME", "html-component");
                  responseobj.put(
                     "DATA",
                     "<div style='height:400px;'><p class='fwdash-no-data'><i class='no-data-icon'></i><span>"
                        + rb.getString("ads.home.layout.container.component_no_data_avail")
                        + "</span></p></div>"
                  );
                  response.getWriter().write(responseobj.toString());
                  return null;
               }

               status = "ads.home.layout.container.component_no_rep_avail";
            }
         } else {
            if (params.has("isEmber") && params.getBoolean("isEmber")) {
               JSONObject data = new JSONObject();
               data.put("COMPONENT_ERROR_MESSAGE", rb.getString("ads.home.layout.container.component_no_comp_avail"));
               data.put("PRODUCT_NAME", CommonUtil.getProductName());
               responseobj.put("NAME", "service-unavailable");
               responseobj.put("DATA", data);
               responseobj.put("IS_CUSTOM", true);
               response.getWriter().write(responseobj.toString());
               return null;
            }

            status = "ads.home.layout.container.component_no_comp_avail";
         }

         if (status != null) {
            request.setAttribute("STATUS", status);
         }

         if ((forward.equalsIgnoreCase("unavailable") || forward.equalsIgnoreCase("quicklinks"))
            && params.has("layoutType")
            && params.optString("layoutType", null).equals("flat")) {
            forward = forward + "flat";
         }
      } catch (Exception var22) {
         out.log(Level.INFO, " ", (Throwable)var22);
      }

      return forward;
   }

   public static JSONObject getHighChartData(JSONObject params, String type, Long containerId, ADSResourceBundle rb) {
      JSONObject series = new JSONObject();
      JSONObject chartData = new JSONObject();

      try {
         int colWidth = 120;
         JSONObject yAxis = new JSONObject();
         JSONObject title = new JSONObject();
         JSONObject credits = new JSONObject();
         JSONObject chart = new JSONObject();
         JSONObject xAxis = new JSONObject();
         JSONObject toolTip = new JSONObject();
         title.put("text", rb.getString("adssp.dashboard.column_name"));
         title.put("align", "middle");
         yAxis.put("title", title);
         credits.put("enabled", false);
         chart.put("height", 270);
         if (type.equals("Bar")) {
            if (containerId == 3L) {
               chart.put("type", "bar");
            } else {
               chart.put("type", "column");
            }

            xAxis.put("type", "category");
         } else if (type.equals("Pie")) {
            chart.put("type", "pie");
         }

         toolTip.put("useHTML", true);
         toolTip.put(
            "headerFormat",
            "<span style=\"display:inline-block;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;max-width:35em;font-size: 10px\">{point.key}</span><br>"
         );
         series.put("yAxis", yAxis);
         series.put("title", "");
         series.put("credits", credits);
         series.put("chart", chart);
         series.put("xAxis", xAxis);
         series.put("tooltip", toolTip);
         JSONObject plotOptions = new JSONObject();
         JSONArray seriesJSONArray = new JSONArray();
         if (params.has("LEGEND_ITEM") && type.equals("Bar")) {
            JSONArray seriesArrayData = new JSONArray();
            JSONObject seriesJSONData = new JSONObject();
            JSONObject legendItem = params.getJSONObject("LEGEND_ITEM");
            JSONObject reportCounts = legendItem.getJSONObject("REPORT_COUNTS");
            JSONObject reportsOrder = legendItem.getJSONObject("REPORT_ORDER");

            for (int i = 1; i <= reportCounts.length(); i++) {
               JSONArray seriesData = new JSONArray();
               String key = reportsOrder.optString(Integer.toString(i), null);
               seriesData.put(key);
               seriesData.put(reportCounts.getLong(key));
               seriesArrayData.put(seriesData);
            }

            colWidth /= reportCounts.length();
            if (colWidth < 15) {
               colWidth = 15;
            }

            JSONObject dataLabels = new JSONObject();
            JSONObject plotBarData = new JSONObject();
            dataLabels.put("enabled", true);
            plotBarData.put("pointWidth", colWidth);
            plotBarData.put("dataLabels", dataLabels);
            plotOptions.put("column", plotBarData);
            seriesJSONData.put("name", rb.getString("adssp.dashboard.column_name"));
            seriesJSONData.put("data", seriesArrayData);
            seriesJSONArray.put(seriesJSONData);
         } else if (params.has("LEGEND_ITEM") && type.equals("Pie")) {
            JSONObject seriesJSONData = new JSONObject();
            JSONArray seriesArrayData = new JSONArray();
            JSONObject legendItem = params.getJSONObject("LEGEND_ITEM");
            JSONObject reportCounts = legendItem.getJSONObject("REPORT_COUNTS");
            Iterator iterator = reportCounts.keys();
            seriesJSONData.put("name", rb.getString("adssp.dashboard.column_name"));

            while (iterator.hasNext()) {
               JSONArray seriesData = new JSONArray();
               String count = (String)iterator.next();
               seriesData.put(count);
               seriesData.put(reportCounts.getLong(count));
               seriesArrayData.put(seriesData);
            }

            seriesJSONData.put("data", seriesArrayData);
            seriesJSONArray.put(seriesJSONData);
            JSONObject plotSeriesData = new JSONObject();
            JSONObject plotPieData = new JSONObject();
            JSONObject dataLables = new JSONObject();
            dataLables.put("enabled", true);
            plotSeriesData.put("cursor", "pointer");
            plotPieData.put("dataLabels", dataLables);
            plotPieData.put("size", "75%");
            plotOptions.put("series", plotSeriesData);
            plotOptions.put("pie", plotPieData);
            plotOptions.put("size", "100%");
         }

         series.put("plotOptions", plotOptions);
         series.put("series", seriesJSONArray);
         series.put("USE_OFFSET_HEIGHT", true);
         chartData.put("DATA", series);
         chartData.put("responseType", "JSON");
         chartData.put("NAME", "chart-component");
      } catch (Exception var24) {
         var24.printStackTrace();
      }

      return chartData;
   }

   public static JSONObject getDashboardWidgetData(Long loginId, String domainName) {
      JSONObject dashboardWidgetData = new JSONObject();

      try {
         Hashtable userRepProps = ReportHandler.getDailyReportResults(domainName, loginId);
         Hashtable resCount = (Hashtable)userRepProps.get(domainName);
         int soonToExpirePwdCount = 0;
         int expiredPwdCount = 0;
         boolean isLocalUserDomain = "localusers.domain".equalsIgnoreCase(domainName);
         if (resCount != null && !resCount.isEmpty()) {
            Properties reportCountProp = (Properties)resCount.get("count");
            Properties reportProps = (Properties)resCount.get("generationIds");
            soonToExpirePwdCount = reportCountProp.get("adssp.xml.reports.soon_to_expire_pwd") != null
               ? (Integer)reportCountProp.get("adssp.xml.reports.soon_to_expire_pwd")
               : 0;
            expiredPwdCount = reportCountProp.get("adssp.xml.reports.pwd_expired") != null ? (Integer)reportCountProp.get("adssp.xml.reports.pwd_expired") : 0;
         }

         if (!isLocalUserDomain) {
            JSONObject userAccountWidgetData = new JSONObject();
            userAccountWidgetData.put("WIDGET_CONTENT", soonToExpirePwdCount + " / " + expiredPwdCount);
            userAccountWidgetData.put("WIDGET_TEXT", "adssp.dashboard.widget.user_account_data.text");
            userAccountWidgetData.put("WIDGET_HEADING", "adssp.dashboard.widget.user_account_data.heading");
            userAccountWidgetData.put("WIDGET_ICON", "db_tile db-tile-1");
            dashboardWidgetData.put("USER_ACCOUNT_WIDGET_DATA", userAccountWidgetData);
         }

         JSONObject userEnrollmentData = getUserEnrollmentData(loginId, domainName);
         JSONObject enrollUserWidgetData = new JSONObject();
         enrollUserWidgetData.put(
            "WIDGET_CONTENT", userEnrollmentData.optInt("ENROLLED_USERS_COUNT") + " / " + userEnrollmentData.optInt("NON_ENROLLED_USERS_COUNT")
         );
         enrollUserWidgetData.put("WIDGET_TEXT", "adssp.dashboard.widget.enroll_user_data.text");
         enrollUserWidgetData.put("WIDGET_HEADING", "adssp.dashboard.widget.enroll_user_data.heading");
         enrollUserWidgetData.put("WIDGET_ICON", "db_tile db-tile-2");
         dashboardWidgetData.put("ENROLL_USER_WIDGET_DATA", enrollUserWidgetData);
         if (!LicenseManager.isEnterprise()) {
            int usedLicenseCount = LicenseUtil.getUsedSSPRLicenseCount();
            int unusedLicenseCount = LicenseUtil.getPurchasedUserCountForSSPR() - usedLicenseCount;
            JSONObject licenseUserWidgetData = new JSONObject();
            licenseUserWidgetData.put("WIDGET_CONTENT", usedLicenseCount + " / " + (unusedLicenseCount <= 0 ? 0 : unusedLicenseCount));
            licenseUserWidgetData.put("WIDGET_HEADING", "adssp.dashboard.widget.license_user_data.heading");
            licenseUserWidgetData.put("WIDGET_TEXT", "adssp.dashboard.widget.license_user_data.text");
            licenseUserWidgetData.put("WIDGET_ICON", "db_tile db-tile-3");
            dashboardWidgetData.put("LICENSE_USER_WIDGET_DATA", licenseUserWidgetData);
         }

         LicenseManager licenseManager = LicenseManager.getInstance();
         if (!LicenseManager.isEnterprise()
            && licenseManager.isModuleLicensed("ENDPOINT_MFA")
            && (licenseManager.getLicenseProductVersion(null) >= 6.0 || Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("IS_EMFA_USER_UNITS_ENABLED")))) {
            int usedEMFALicenseCount = LicenseComponentUtil.getUsedLicenseCountForComponent(
               LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId()
            );
            int unusedEMFALicenseCount = LicenseUtil.getPurchasedUserCountforEMFA() - usedEMFALicenseCount;
            JSONObject licenseUserWidgetDataForEMFA = new JSONObject();
            licenseUserWidgetDataForEMFA.put("WIDGET_CONTENT", usedEMFALicenseCount + " / " + (unusedEMFALicenseCount <= 0 ? 0 : unusedEMFALicenseCount));
            licenseUserWidgetDataForEMFA.put("WIDGET_HEADING", "adssp.dashboard.widget.emfa_license_user_data.heading");
            licenseUserWidgetDataForEMFA.put("WIDGET_TEXT", "adssp.dashboard.widget.license_user_data.text");
            licenseUserWidgetDataForEMFA.put("WIDGET_ICON", "db_tile db-tile-7");
            dashboardWidgetData.put("LICENSE_USER_WIDGET_EMFA_DATA", licenseUserWidgetDataForEMFA);
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return dashboardWidgetData;
   }

   public static JSONObject getUserEnrollmentData(Long loginId, String domainName) throws Exception {
      JSONObject reportData = new JSONObject();
      reportData.put("DOMAIN_NAME", domainName);
      reportData.put("OU_LIST", new ArrayList());
      reportData.put("SHOW_NOTIFIED", false);
      reportData.put("SEARCH_STRING", "");
      HashMap<String, String> techOuMap = com.manageengine.adssp.server.reports.ReportHandler.getUserVsReportOUMapping(
         loginId, ScheduleReportsHandler.NON_ENROLL_REP.intValue(), domainName
      );
      ArrayList techOuList = new ArrayList<>(techOuMap.values());
      if (!techOuList.isEmpty()) {
         boolean inheritChildOus = com.manageengine.adssp.server.reports.ReportHandler.isChildOUsInherited(
            loginId, ScheduleReportsHandler.NON_ENROLL_REP, domainName
         );
         techOuList = inheritChildOus ? OUUtil.getParentOUs(techOuList) : techOuList;
         reportData.put("OU_LIST", techOuList);
         reportData.put("INHERIT_CHILD_OUS", inheritChildOus);
      }

      int nonEnrolledUsers = NonEnrolledUsersReportUtil.getNonEnrolledUsersCount(reportData);
      techOuMap = com.manageengine.adssp.server.reports.ReportHandler.getUserVsReportOUMapping(
         loginId, ScheduleReportsHandler.ENROLLED_USER_REP.intValue(), domainName
      );
      techOuList = new ArrayList<>(techOuMap.values());
      if (!techOuList.isEmpty()) {
         boolean inheritChildOus = com.manageengine.adssp.server.reports.ReportHandler.isChildOUsInherited(
            loginId, ScheduleReportsHandler.ENROLLED_USER_REP, domainName
         );
         techOuList = inheritChildOus ? OUUtil.getParentOUs(techOuList) : techOuList;
         reportData.put("OU_LIST", techOuList);
         reportData.put("INHERIT_CHILD_OUS", inheritChildOus);
      } else {
         reportData.put("OU_LIST", new ArrayList());
      }

      reportData.put("SELECT_PARTIALLY_ENROLLED_USERS", true);
      reportData.put("SELECT_FULLY_ENROLLED_USERS", true);
      int enrolledUsers = EnrolledUsersReportUtil.getEnrolledUsersCount(reportData);
      JSONObject userEnrollmentData = new JSONObject();
      userEnrollmentData.put("NON_ENROLLED_USERS_COUNT", nonEnrolledUsers);
      userEnrollmentData.put("ENROLLED_USERS_COUNT", enrolledUsers);
      return userEnrollmentData;
   }

   private static String getExportFilePath() {
      String fileExportFolderPath = System.getProperty("server.home")
         + File.separator
         + "webapps"
         + File.separator
         + "adssp"
         + File.separator
         + "temp"
         + File.separator
         + "export"
         + File.separator;
      if (!new File(fileExportFolderPath).exists()) {
         new File(fileExportFolderPath).mkdirs();
      }

      return fileExportFolderPath;
   }

   public static String getExportedFileProps(String svgParam) {
      try {
         String dirPath = getExportFilePath();
         String fileName = UUID.randomUUID().toString().replace("-", "") + ".pdf";
         String filePath = dirPath + fileName;
         String svgString = StringUtil.htmlUnescape(svgParam)
            .replace("font-family:\"Lucida Grande\", \"Lucida Sans Unicode\"", "font-family:&quot;Lucida Grande&quot;, &quot;Lucida Sans Unicode&quot;");
         InputStream inputStream = new ByteArrayInputStream(svgString.getBytes(Charset.forName("UTF-8")));
         Transcoder transcoder = new PDFTranscoder();
         TranscoderInput transcoderInput = new TranscoderInput(inputStream);
         TranscoderOutput transcoderOutput = new TranscoderOutput(new FileOutputStream(new File(filePath)));
         transcoder.transcode(transcoderInput, transcoderOutput);
         return filePath;
      } catch (Exception var9) {
         var9.printStackTrace();
         return null;
      }
   }

   public static JSONObject forceAdminAction(JSONObject requestObj) {
      JSONObject responseObj = new JSONObject();

      try {
         String action = requestObj.optString("ACTION", null);
         ADSMPersUtil.updateSyMParameter("FORCE_ADMIN_POPUP", "false");
         if (action.equalsIgnoreCase("ACCEPT")) {
            ADSSPPersUtil.updateSyMParameter("CUSTOMIZED_HTML_LOGIN_ENABLED", "false");
            responseObj.put("sSTATUS", "adssp.login.admin_page.successfully_migrated_new_gui");
         } else {
            responseObj.put("sSTATUS", "adssp.common.text.success_update");
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return responseObj;
   }
}
