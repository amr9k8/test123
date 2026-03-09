package com.manageengine.ads.fw.common.compliance.export.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.export.design.ComplianceAnalyzerItextDesign;
import com.manageengine.ads.fw.common.compliance.reporter.constants.ComplianceConstants;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceUtils;
import com.manageengine.ads.fw.common.export.ExportData;
import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.export.adapter.ExportPasswordAdapter;
import com.manageengine.ads.fw.common.export.compliance.ComplianceExportDataList;
import com.manageengine.ads.fw.common.export.itext.ExportItem;
import com.manageengine.ads.fw.common.export.itext.datasource.DataSource;
import com.manageengine.ads.fw.common.export.itext.datasource.ListDataSource;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URLEncoder;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.ValueAxis;
import org.jfree.chart.block.ColumnArrangement;
import org.jfree.chart.block.FlowArrangement;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.chart.title.LegendTitle;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.ui.HorizontalAlignment;
import org.jfree.ui.RectangleEdge;
import org.jfree.ui.VerticalAlignment;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public abstract class ComplianceExportData extends ExportData {
   protected ZipOutputStream zipOutputStream = null;
   private int exportMode;
   private boolean isSameproduct;
   protected HashMap<Long, JSONObject> reportGroupCriteriaMap = new HashMap<>();
   private TimeZone timezone = TimeZone.getDefault();
   protected ADSResourceBundle resourceBundle;
   private Locale locale = I18NUtil.getDefaultLocale();
   private long exportedEntries = 0L;
   public ArrayList<File> documentsToBeZipped = new ArrayList<>();
   protected String scheduleName = null;
   protected static final String COMMA_DELIMITER = ",";
   protected static final String HYPHEN_DELIMITER = " - ";
   protected static final String UNDER_SCORE_DELIMITER = "_";
   protected static final String CSV_DATA_PARAM = "data";
   protected static final String DOT_DELIMITER = ".";
   protected JSONObject scheduleExportData = new JSONObject();
   private JSONObject exportData = new JSONObject();
   protected ExportAdapter exportAdapter;
   protected boolean isAnalyzerCompliance = false;
   protected List<ExportItem> exportItemList = new ArrayList<>();
   private boolean isScheduled;
   private String exportFolder;
   protected JSONArray overviewGeneratedGroups = new JSONArray();
   private static final Logger LOGGER = Logger.getLogger(ComplianceExportData.class.getName());
   private ArrayList<JSONObject> exportGroupData = new ArrayList<>();
   private boolean isMultiTabRequest = false;

   public ArrayList<JSONObject> getExportGroupData() {
      return this.exportGroupData;
   }

   protected void setExportMode(int exportMode) {
      this.exportMode = exportMode;
   }

   protected int getExportMode() {
      return this.exportMode;
   }

   public boolean isMultiTabRequest() {
      return this.isMultiTabRequest;
   }

   public String getExportFolder() {
      return this.exportFolder;
   }

   public String getUserExportFolder() {
      return System.getProperty("server.home")
         + File.separator
         + ObjectFactory.getServiceProperty("ads.files.path", null)
         + File.separator
         + this.getUserId()
         + File.separator;
   }

   public void setExportFolder(String folder) {
      this.exportFolder = folder;
   }

   public void setMultiTabRequest(boolean multiTabRequest) {
      this.isMultiTabRequest = multiTabRequest;
   }

   protected TimeZone getTimeZone() {
      return this.timezone;
   }

   protected void setTimeZone(TimeZone timeZone) {
      this.timezone = timeZone;
   }

   protected void setScheduleExportData(JSONObject scheduleExportData) {
      this.scheduleExportData = scheduleExportData;
   }

   public Locale getLocale() {
      return this.locale;
   }

   public void setLocale(Locale locale) {
      this.locale = locale;
   }

   public String getExportFileName() {
      return this.getExportFileName(this.getExportName());
   }

   public String getExportFileName(String exportName) {
      return this.formatFileName(exportName + "_" + this.getDateTimefromSeconds(this.getStartedTime()));
   }

   protected String formatFileName(String text) {
      return text.replaceAll("[\\[\\]\\\\~#%&*{}/:<>?,|\"' '-]", "_").replaceAll("_+", "_");
   }

   protected String getDateTimefromSeconds(Long milliseconds) {
      Date date = new Date(milliseconds);
      DateFormat formatter = TimeUtil.getUserLocaleDateFormatter(
         PersonalizeUtil.getDateTimeFormat(this.getUserId(), this.getLocale(), this.getTimeZone().toString()).optString("TIME_FORMAT", "yyyy-MM-dd HH:mm:ss")
      );
      formatter.setTimeZone(this.getTimeZone());
      return formatter.format(date);
   }

   public void updateExportedEntries(int exportedEntries) throws Exception {
      this.exportedEntries += exportedEntries;
      this.exportAdapter.updateExportedEntries(this.getExportId(), this.exportedEntries);
   }

   public boolean isScheduled() {
      return this.isScheduled;
   }

   public void setScheduled(boolean scheduled) {
      this.isScheduled = scheduled;
   }

   public JSONObject getScheduleExportData() {
      return this.scheduleExportData;
   }

   @Override
   public List<ExportItem> getExportItems() {
      return this.exportItemList;
   }

   @Override
   public void init(Long exportId, JSONObject exportDetails) throws Exception {
      this.setExportId(exportId);
      this.setUserId(exportDetails.getLong("USER_ID"));
      this.setStartedTime(System.currentTimeMillis());
      LOGGER.log(Level.INFO, "Compliance Export Started for Export ID {0} for User {1}", new Object[]{this.getExportId(), this.getUserId()});
      this.setLocale(UserHandler.getUserAdapter().getLocale(this.getUserId()));
      this.resourceBundle = I18N.getInstance().getBundle(this.getLocale());
      this.setType(exportDetails.getString("EXPORT_TYPE"));
      this.exportAdapter = ObjectFactory.getInstance().getExportAdapter();
      if (exportDetails.has("IS_SCHEDULED")) {
         this.setScheduled(exportDetails.getBoolean("IS_SCHEDULED"));
         this.scheduleName = exportDetails.getString("EXPORT_NAME");
      }

      if ((!exportDetails.has("IS_SCHEDULED") || !exportDetails.getBoolean("IS_SCHEDULED")) && exportDetails.has("TIME_ZONE")) {
         JSONObject personalizeSettings = PersonalizeUtil.getDateTimeFormat(exportDetails.optLong("USER_ID"), this.getLocale());
         String timeZone = personalizeSettings.optString("TIME_ZONE_STRING", null);
         timeZone = timeZone.equals("auto") ? exportDetails.optString("TIME_ZONE", null) : timeZone;
         this.setTimeZone(TimeZone.getTimeZone(timeZone));
      }

      if (exportDetails.has("SCHEDULE_EXPORT_DATA")) {
         this.setScheduleExportData(exportDetails.getJSONObject("SCHEDULE_EXPORT_DATA"));
      }
   }

   protected void createZipForIndividualReports(boolean isOverViewExport) throws Exception {
      boolean isSingleFileExport = Boolean.parseBoolean(CommonUtil.getProductParamValue("COMPLIANCE_SINGLE_FILE_EXPORT"));
      JSONObject exportData = this.getExportData();
      if (!this.isSameproduct) {
         this.exportAdapter.updateTotalEntries(this.getExportId(), exportData.length() + (isOverViewExport ? 1 : 0));
      }

      Iterator<String> itr = exportData.keys();

      while (itr.hasNext()) {
         Properties params = new Properties();
         Long productId = Long.parseLong(itr.next());
         JSONObject requestJSON = new JSONObject();
         requestJSON.put("PRODUCT_ID", productId);
         requestJSON.put("EXPORT_ID", this.getExportId());
         JSONObject reportObject = exportData.optJSONObject(productId.toString());
         requestJSON.put("DATE", reportObject.optJSONObject("DATE"));
         requestJSON.put("FORMAT", this.getType());
         requestJSON.put("LOCALE", this.getLocale());
         requestJSON.put("USER_ID", this.getUserId());
         JSONArray reportList = reportObject.optJSONArray("REPORT_LIST");
         if (this.isSameproduct) {
            this.exportAdapter.updateTotalEntries(this.getExportId(), (isSingleFileExport ? 1 : reportList.length()) + (isOverViewExport ? 1 : 0));
         }

         JSONArray newReportList = new JSONArray();

         for (int i = 0; i < reportList.length(); i++) {
            JSONObject report = reportList.getJSONObject(i);
            Long componentId = report.getLong("COMPONENT_ID");
            JSONObject criteriaObject = this.getReportGroupCriteriaMap().get(componentId);
            if (criteriaObject != null) {
               JSONArray criteriaArray = criteriaObject.getJSONArray("CRITERIA_LIST");

               for (int j = 0; j < criteriaArray.length(); j++) {
                  JSONObject reportCriteriaObject = criteriaArray.getJSONObject(j);
                  if (reportCriteriaObject.length() > 0) {
                     report.put("REPORT_CRITERIA", reportCriteriaObject);
                     newReportList.put(new JSONObject(report, JSONUtil.getJSONKeys(report)));
                  }
               }
            }
         }

         if (newReportList.length() > 0) {
            requestJSON.put("TIME_ZONE", this.getTimeZone().getID());
            requestJSON.put("REPORT_LIST", newReportList);
            if (reportObject.has("SELECTED_COMPONENT") && ComplianceHandler.hasChildComponents(productId)) {
               requestJSON.put("SELECTED_COMPONENT", reportObject.getLong("SELECTED_COMPONENT"));
            }

            requestJSON.put("IS_SCHEDULED", this.isScheduled());
            params.put("request", URLEncoder.encode(requestJSON.toString()));
            params.put("EXPORT_OPERATION", "EXPORT_REPORT");
            params.put("includeHeaders", "true");

            try {
               ComplianceHandler.getComplianceData(productId, "COMPLIANCE_EXPORT", requestJSON, params, this.getOutputStream());
            } catch (Exception var18) {
               throw BaseStatusCode.getBaseStatusCode(7428);
            }
         }
      }

      ComplianceHandler.trackExportStatus(this, this.exportAdapter);
   }

   private HashMap<Long, JSONObject> getReportGroupCriteriaMap() {
      return this.reportGroupCriteriaMap;
   }

   public JSONObject getExportData() {
      return this.exportData;
   }

   public boolean isSameProduct() {
      return this.isSameproduct;
   }

   protected void setSameProduct(boolean isSameproduct) {
      this.isSameproduct = isSameproduct;
   }

   protected void setReportOverviewExportData() throws Exception {
      ArrayList<JSONObject> reportGroupList = this.getExportGroupData();
      long startTime = System.currentTimeMillis();

      while (reportGroupList.size() > 0) {
         int j = 0;

         while (j < reportGroupList.size()) {
            JSONObject jsonObject = reportGroupList.get(j);
            boolean isMultipleRequest = jsonObject.optBoolean("IS_MULTIPLE_REQUEST", false);
            Long componentId = jsonObject.getLong("COMPONENT_ID");
            JSONObject criteriaObject = this.getReportGroupCriteriaMap().get(componentId);
            if (criteriaObject != null) {
               JSONArray criteriaNameArray = criteriaObject.getJSONArray("CRITERIA_NAME");
               JSONArray criteriaArray = criteriaObject.getJSONArray("CRITERIA_LIST");
               String groupName = jsonObject.optString("GROUP_NAME");
               if (this.resourceBundle != null) {
                  groupName = this.resourceBundle.getString(groupName);
               }

               groupName = groupName.replaceAll("[\\[\\]\\\\~#%&*{}/:<>?|\"-]", "_");
               jsonObject.put("TIME_ZONE", this.getTimeZone().getID());
               jsonObject.put("GET_EXPORT_OVERVIEW_DATA", true);
               jsonObject.put("IS_SCHEDULED", this.isScheduled());
               if ((this.isScheduled() || this.isMultiTabRequest()) && isMultipleRequest) {
                  for (int i = 0; i < criteriaArray.length() && criteriaNameArray.length() > 0; i++) {
                     JSONObject reportCriteria = criteriaArray.getJSONObject(i);
                     jsonObject.put("REPORT_CRITERIA", reportCriteria);
                     String criteriaStringForExport = this.resourceBundle.getString("ads.compliance.export.criteria")
                        + " "
                        + criteriaNameArray.optString(i, null);
                     this.generateGroupExport(
                        jsonObject,
                        groupName,
                        startTime,
                        criteriaStringForExport,
                        this.getLocale(),
                        i == criteriaArray.length() - 1 && reportGroupList.size() == 1
                     );
                  }

                  reportGroupList.remove(jsonObject);
                  startTime = System.currentTimeMillis();
               } else {
                  JSONObject reportCriteria = criteriaArray.getJSONObject(0);
                  if (reportCriteria.length() > 0) {
                     jsonObject.put("REPORT_CRITERIA", reportCriteria);
                     if (this.generateGroupExport(jsonObject, groupName, startTime, null, this.getLocale(), reportGroupList.size() == 1)) {
                        reportGroupList.remove(jsonObject);
                     } else {
                        startTime = System.currentTimeMillis();
                     }
                  } else {
                     reportGroupList.remove(jsonObject);
                  }
               }
            } else {
               reportGroupList.remove(jsonObject);
            }
         }
      }
   }

   protected JSONObject getModifiedCriteria(JSONObject reportCriteria) {
      JSONArray criteriaArray = new JSONArray();
      JSONArray displayNameArray = new JSONArray();
      JSONArray groupArray = reportCriteria.getJSONArray("GROUP_DATA");

      for (int i = 0; i < groupArray.length(); i++) {
         JSONObject groupObject = groupArray.getJSONObject(i);
         JSONArray elementsArray = groupObject.getJSONArray("ELEMENTS");

         for (int j = 0; j < elementsArray.length(); j++) {
            JSONObject element = elementsArray.getJSONObject(j);
            JSONArray selectedElement = new JSONArray();
            String elementId = element.optString("ELEMENT_ID", null);
            selectedElement.put(elementId);
            element.put("CRITERIA_NAME", reportCriteria.optString("CRITERIA_NAME", null));
            Iterator<String> keys = reportCriteria.keys();

            while (keys.hasNext()) {
               String key = keys.next();
               if (!key.equalsIgnoreCase("GROUP_DATA") && !key.equalsIgnoreCase("SELECTED_ELEMENTS") && !key.equalsIgnoreCase("CRITERIA_NAME")) {
                  element.put(key, reportCriteria.get(key));
                  element.put("ADDITIONAL_CRITERIA", true);
               }
            }

            element.put("SELECTED_ELEMENTS", selectedElement);
            criteriaArray.put(element);
            if (element.has("ELEMENT_DISPLAY_NAME")) {
               displayNameArray.put(element.optString("ELEMENT_DISPLAY_NAME", null));
            }
         }
      }

      reportCriteria.remove("GROUP_DATA");
      JSONObject criteriaObject = new JSONObject();
      criteriaObject.put("CRITERIA_LIST", criteriaArray);
      criteriaObject.put("CRITERIA_NAME", displayNameArray);
      return criteriaObject;
   }

   protected boolean generateGroupExport(
      JSONObject jsonObject, String groupName, Long startTime, String criteriaStringForExport, Locale locale, boolean isLastEntry
   ) throws Exception {
      long waitInterval = 3600000L;
      long sleepInterval = 5000L;
      boolean exportFileCanBeGenerated = false;
      jsonObject.put("GENERATE_NOW", true);
      jsonObject.put("IS_SCHEDULED", this.isScheduled());
      if (this.exportData.getJSONObject(String.valueOf(jsonObject.get("PRODUCT_ID"))).has("SELECTED_COMPONENT")
         && ComplianceHandler.hasChildComponents(jsonObject.optLong("PRODUCT_ID", -1L))) {
         jsonObject.put("SELECTED_COMPONENT", this.exportData.getJSONObject(String.valueOf(jsonObject.get("PRODUCT_ID"))).getLong("SELECTED_COMPONENT"));
      }

      JSONObject complianceGroupData = ComplianceHandler.getReportGroupOverviewData(this.getUserId(), jsonObject, locale);
      jsonObject.put("GENERATE_NOW", false);
      if (complianceGroupData == null) {
         return false;
      } else {
         while (!exportFileCanBeGenerated) {
            if (complianceGroupData.has("REPORT_STATUS") && complianceGroupData.has("REPORT_STATUS")) {
               ComplianceConstants.OnDemandReportStatus onDemandReportStatus = ComplianceConstants.OnDemandReportStatus.getOnDemandReportStatus(
                  complianceGroupData.optString("REPORT_STATUS", null)
               );
               if (!onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.RUNNING)
                  && !onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.STARTED)
                  && !onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.NOT_STARTED)) {
                  if (onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.FAILED)) {
                     return false;
                  }

                  exportFileCanBeGenerated = true;
               } else {
                  exportFileCanBeGenerated = false;
                  if (startTime + 3600000L < System.currentTimeMillis()) {
                     return false;
                  }

                  try {
                     Thread.sleep(5000L);
                     complianceGroupData = ComplianceHandler.getReportGroupOverviewData(this.getUserId(), jsonObject, locale);
                  } catch (InterruptedException var27) {
                     LOGGER.log(Level.SEVERE, "Exception occurred during compliance Export : ondemand report", (Throwable)var27);
                     return false;
                  }
               }
            } else {
               exportFileCanBeGenerated = true;
            }
         }

         if (exportFileCanBeGenerated) {
            if (this.isSameProduct() && complianceGroupData.has("EXPORT_PASSWORD")) {
               this.setPassword(complianceGroupData.optString("EXPORT_PASSWORD", null));
            } else {
               ExportPasswordAdapter passwordAdapter = (ExportPasswordAdapter)ObjectFactory.getInstance().getImpl("EXPORT_PASSWORD_IMPL_CLASS", true);
               if (passwordAdapter != null) {
                  this.setPassword(passwordAdapter.getPassword(this.getUserId()));
               }
            }

            boolean isSourceDataAvailable = false;
            int lastSourceDataIndex = -1;
            JSONArray groupDataArray = complianceGroupData.optJSONArray("RESPONSE_DATA");
            if (groupDataArray != null && groupDataArray.length() > 0) {
               JSONArray dataList = new JSONArray();

               for (int i = 0; i < groupDataArray.length(); i++) {
                  JSONObject dataObject = new JSONObject();
                  JSONObject reportObject = groupDataArray.optJSONObject(i);
                  if (reportObject != null) {
                     String reportName = reportObject.optString("EXPORT_REPORT_NAME");
                     if (this.resourceBundle != null) {
                        reportName = this.resourceBundle.getString(reportName);
                     }

                     String count = "0";
                     if (reportObject.has("COUNT")) {
                        count = reportObject.opt("COUNT").toString();
                     }

                     if (reportObject.optBoolean("HAS_SOURCE_DATA", false)) {
                        isSourceDataAvailable = true;
                        lastSourceDataIndex = i;
                        dataObject.put("SOURCE_DATA", reportObject.opt("SOURCE_DATA"));
                        dataObject.put("SOURCE_DATA_HEADERS", reportObject.opt("SOURCE_DATA_HEADERS"));
                     }

                     if (this.getType().equals("pdf")) {
                        dataObject.put("REPORT_NAME", reportName);
                        dataObject.put(this.resourceBundle.getString("ads.compliance.report_name"), reportName);
                        dataObject.put("COUNT", count);
                        dataObject.put(this.resourceBundle.getString("ads.compliance.graph.count"), count);
                        dataList.put(dataObject);
                        dataObject.put("HAS_SOURCE_DATA", reportObject.optBoolean("HAS_SOURCE_DATA", false));
                     } else {
                        if (i == 0) {
                           dataList.put(
                              new JSONObject()
                                 .put(
                                    "data",
                                    this.resourceBundle.getString("ads.compliance.report_name")
                                       + ","
                                       + this.resourceBundle.getString("ads.compliance.graph.count")
                                 )
                           );
                        }

                        dataList.put(new JSONObject().put("data", reportName + "," + count));
                     }
                  }
               }

               if (dataList.length() > 0) {
                  String criteria = criteriaStringForExport != null ? "\n" + criteriaStringForExport : "";
                  if (this.getType().equals("pdf")) {
                     BufferedImage imageFile = this.createBarChart(dataList);
                     DataSource dataSource = new ListDataSource();
                     ExportItem graphexportItem = new ExportItem();
                     ComplianceExportDataList complianceExportDataList = new ComplianceExportDataList(new JSONArray().put(imageFile));
                     dataSource.init(0, this.getExportId(), complianceExportDataList);
                     graphexportItem.setDataSource(dataSource);
                     graphexportItem.setTitle(groupName + criteria);
                     graphexportItem.setType("ITEM_IMAGE");
                     graphexportItem.setParams(new JSONObject().put("TITLE_LINK", groupName));
                     this.overviewGeneratedGroups.put(groupName);
                     this.exportItemList.add(graphexportItem);
                  }

                  DataSource tableDataSource = new ListDataSource();
                  ComplianceExportDataList complianceExportDataList = new ComplianceExportDataList(dataList);
                  tableDataSource.init(0, this.getExportId(), complianceExportDataList);
                  JSONObject tableParams = new JSONObject();
                  JSONObject headers = new JSONObject();
                  headers.put("1", this.resourceBundle.getString("ads.compliance.report_name"));
                  headers.put("2", this.resourceBundle.getString("ads.compliance.graph.count"));
                  tableParams.put("headers", headers);
                  tableParams.put("tableType", "linear");
                  tableParams.put("i18nTableHeaders", false);
                  tableParams.put("addPageBreak", !isLastEntry && !isSourceDataAvailable);
                  ExportItem exportTableItem = new ExportItem();
                  exportTableItem.setDataSource(tableDataSource);
                  if (this.getType().equals("csv")) {
                     exportTableItem.setTitle(groupName + criteria);
                  } else {
                     exportTableItem.setTitle(null);
                  }

                  exportTableItem.setType("ITEM_TABLE");
                  exportTableItem.setParams(tableParams);
                  this.exportItemList.add(exportTableItem);
                  if (isSourceDataAvailable) {
                     JSONArray origDataList = dataList;

                     for (int k = 0; k < origDataList.length(); k++) {
                        if (origDataList.getJSONObject(k).optBoolean("HAS_SOURCE_DATA", false)) {
                           boolean isLastReportContainsSourceData = lastSourceDataIndex == k;
                           String reportNamex = origDataList.getJSONObject(k).getString("REPORT_NAME");
                           dataList = origDataList.getJSONObject(k).getJSONArray("SOURCE_DATA");
                           tableDataSource = new ListDataSource();
                           complianceExportDataList = new ComplianceExportDataList(dataList);
                           tableDataSource.init(0, this.getExportId(), complianceExportDataList);
                           tableParams = new JSONObject();
                           headers = origDataList.getJSONObject(k).getJSONObject("SOURCE_DATA_HEADERS");
                           tableParams.put("headers", headers);
                           tableParams.put("tableType", "linear");
                           tableParams.put("addPageBreak", !isLastEntry && isLastReportContainsSourceData);
                           exportTableItem = new ExportItem();
                           exportTableItem.setDataSource(tableDataSource);
                           if (this.getType().equals("csv")) {
                              exportTableItem.setTitle(groupName + criteria);
                           } else {
                              exportTableItem.setTitle(reportNamex);
                           }

                           exportTableItem.setType("ITEM_TABLE");
                           exportTableItem.setParams(tableParams);
                           this.exportItemList.add(exportTableItem);
                        }
                     }
                  }
               }
            }
         }

         return true;
      }
   }

   private BufferedImage createBarChart(JSONArray dataList) {
      BufferedImage img = null;

      try {
         DefaultCategoryDataset dataset = new DefaultCategoryDataset();
         boolean isDataExists = false;

         for (int i = 0; i < dataList.length(); i++) {
            JSONObject data = dataList.getJSONObject(i);
            String reportName = data.get("REPORT_NAME").toString();
            String count = data.get("COUNT").toString();

            try {
               Integer value = Integer.valueOf(count);
               if (value > 0 && !isDataExists) {
                  isDataExists = true;
               }

               dataset.setValue(value, reportName, "");
            } catch (Exception var13) {
               Double value = Double.valueOf(count);
               if (value > 0.0 && !isDataExists) {
                  isDataExists = true;
               }

               dataset.setValue(value, reportName, "");
            }
         }

         JFreeChart jfreechart = ChartFactory.createBarChart(
            "",
            this.resourceBundle.getString("ads.common.tab_name.reports"),
            this.resourceBundle.getString("ads.compliance.graph.count"),
            dataset,
            PlotOrientation.VERTICAL,
            true,
            true,
            false
         );
         if (!isDataExists) {
            CategoryPlot plot = jfreechart.getCategoryPlot();
            ValueAxis range = plot.getRangeAxis();
            range.setVisible(false);
         }

         CategoryPlot plot = jfreechart.getCategoryPlot();
         BarRenderer renderer = (BarRenderer)plot.getRenderer();
         renderer.setBarPainter(new StandardBarPainter());
         plot.setBackgroundPaint(Color.WHITE);
         plot.setDomainGridlinePaint(Color.LIGHT_GRAY);
         plot.setRangeGridlinePaint(Color.LIGHT_GRAY);
         plot.getDomainAxis().setTickLabelsVisible(false);
         plot.getDomainAxis().setLabelFont(new Font(ComplianceAnalyzerItextDesign.defaultFont, 0, 17));
         plot.getRangeAxis().setLabelFont(new Font(ComplianceAnalyzerItextDesign.defaultFont, 0, 17));
         BarRenderer br = (BarRenderer)plot.getRenderer();
         br.setMaximumBarWidth(0.1);
         jfreechart.removeLegend();
         FlowArrangement hlayout = new FlowArrangement(HorizontalAlignment.LEFT, VerticalAlignment.CENTER, 20.0, 0.0);
         LegendTitle legend = new LegendTitle(plot, hlayout, new ColumnArrangement());
         legend.setPosition(RectangleEdge.BOTTOM);
         legend.setItemFont(new Font(ComplianceAnalyzerItextDesign.defaultFont, 0, 16));
         jfreechart.addLegend(legend);
         HashMap renderingHints = new HashMap();
         renderingHints.put(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
         renderingHints.put(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
         renderingHints.put(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         renderingHints.put(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
         renderingHints.put(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
         jfreechart.setRenderingHints(new RenderingHints(renderingHints));
         img = new BufferedImage(800, 560, 1);
         Graphics2D g2 = img.createGraphics();
         g2.setRenderingHints(renderingHints);
         jfreechart.draw(g2, new java.awt.geom.Rectangle2D.Double(0.0, 0.0, 800.0, 560.0));
         g2.dispose();
         return img;
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occurred while generating image for Export", (Throwable)var14);
         return img;
      }
   }

   protected void populateReportExportData(JSONObject requestObject, int exportMode, boolean isAnalysisSupported) throws Exception {
      ComplianceUtils.preProcessJSONForDataRequest(requestObject);
      ArrayList<Long> runningProductIdsList = ComplianceUtils.getRunningProductIdsOfAllReports();
      if (runningProductIdsList.size() == 1 && CommonUtil.isSameProduct(runningProductIdsList.get(0))) {
         this.setSameProduct(true);
      }

      Long[] runningProductIdsArray = runningProductIdsList.toArray(new Long[runningProductIdsList.size()]);
      Criteria runningProductCriteria = new Criteria(Column.getColumn("ComplianceReportGroup", "PRODUCT_ID"), runningProductIdsArray, 8);
      Criteria reportCriteria = null;
      String exportName = null;
      DataObject dataObject = null;
      switch (exportMode) {
         case 0:
         case 4:
         case 7:
            if (!requestObject.has("LAYOUT_ID")) {
               throw BaseStatusCode.getBaseStatusCode(7427);
            }

            long layoutId = requestObject.getLong("LAYOUT_ID");
            reportCriteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0);
            break;
         case 1:
         case 5:
            if (requestObject.has("TAB_IDS")) {
               JSONArray tabIdsArray = new JSONArray(String.valueOf(requestObject.get("TAB_IDS")));
               Long[] tabIds = JSONUtil.toLongArray(tabIdsArray);
               Criteria criteria2 = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), tabIds, 8);
               if (requestObject.has("REPORT_IDS")) {
                  JSONArray reportIdsArray = new JSONArray(String.valueOf(requestObject.get("REPORT_IDS")));
                  Long[] reportIds = JSONUtil.toLongArray(reportIdsArray);
                  criteria2 = criteria2.or(new Criteria(Column.getColumn("ComplianceReportDetails", "REPORT_ID"), reportIds, 8));
               }

               reportCriteria = criteria2;
            } else {
               if (!requestObject.has("TAB_ID")) {
                  throw BaseStatusCode.getBaseStatusCode(7427);
               }

               long tabId = requestObject.getLong("TAB_ID");
               reportCriteria = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), tabId, 0);
            }
            break;
         case 2:
            if (!requestObject.has("CONTAINER_ID")) {
               throw BaseStatusCode.getBaseStatusCode(7427);
            }

            long groupId = requestObject.getLong("CONTAINER_ID");
            reportCriteria = new Criteria(Column.getColumn("ADSContainerVsComponent", "CONTAINER_ID"), groupId, 0);
            break;
         case 3:
         case 6:
         default:
            if (requestObject.has("REPORT_IDS")) {
               JSONArray reportIdsArray = new JSONArray(String.valueOf(requestObject.get("REPORT_IDS")));
               Long[] reportIds = JSONUtil.toLongArray(reportIdsArray);
               reportCriteria = new Criteria(Column.getColumn("ComplianceReportDetails", "REPORT_ID"), reportIds, 8);
            } else {
               if (!requestObject.has("REPORT_ID")) {
                  throw BaseStatusCode.getBaseStatusCode(7427);
               }

               Long reportId = requestObject.getLong("REPORT_ID");
               reportCriteria = new Criteria(Column.getColumn("ComplianceReportDetails", "REPORT_ID"), reportId, 0);
            }
      }

      if (requestObject.has("LAYOUT_ID")) {
         reportCriteria = reportCriteria.and(new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), requestObject.getLong("LAYOUT_ID"), 0));
      }

      dataObject = ComplianceUtils.getReportDO(reportCriteria.and(runningProductCriteria));
      if (dataObject != null) {
         try {
            exportName = this.getExportReportData(dataObject, requestObject, exportMode);
         } catch (DataAccessException var16) {
            LOGGER.log(Level.SEVERE, "Exception occurred during compliance Export", (Throwable)var16);
            throw BaseStatusCode.getBaseStatusCode(7429);
         }

         if (!isAnalysisSupported && exportName == null) {
            for (Long productId : ComplianceUtils.getProductIdsInTab(reportCriteria, false).get("productIdsForReport")) {
               if (!ComplianceUtils.isProductIntegrated(productId)) {
                  throw BaseStatusCode.getBaseStatusCode(1000);
               }

               if (!runningProductIdsList.contains(productId)) {
                  throw BaseStatusCode.getBaseStatusCode(1001);
               }

               if (!ComplianceHandler.isFeatureSupportedByProduct(productId, true, false)) {
                  throw BaseStatusCode.getBaseStatusCode(1002);
               }
            }

            throw BaseStatusCode.getBaseStatusCode(7427);
         } else {
            try {
               exportName = this.resourceBundle.getString(exportName);
               if (!isAnalysisSupported) {
                  this.setExportName(exportName);
                  this.exportAdapter.setExportName(this.getExportId(), this.getExportFileName() + ".zip");
               }
            } catch (Exception var15) {
               LOGGER.log(Level.SEVERE, "Exception occurred during compliance Export setting Export Name", (Throwable)var15);
            }
         }
      } else {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   private String getExportReportData(DataObject dataObject, JSONObject requestJSON, int exportMode) throws Exception {
      JSONArray reportArray = null;
      String exportName = null;
      HashSet<Long> workingProductIdsSet = new HashSet<>();
      if (dataObject != null && dataObject.size("ComplianceReportDetails") > 0 && dataObject.size("ComplianceReportGroup") > 0) {
         Iterator<Row> reportGroupRowIterator = dataObject.getRows("ComplianceReportGroup");
         if (exportMode != 3 && !this.isSameProduct()) {
            requestJSON.remove("REPORT_CRITERIA");
            if (requestJSON.has("criteria")) {
               JSONObject criteriaJSON = requestJSON.getJSONObject("criteria");
               criteriaJSON.remove("REPORT_CRITERIA");
            }

            this.setMultiTabRequest(true);
         }

         while (reportGroupRowIterator.hasNext()) {
            Row reportGroupRow = reportGroupRowIterator.next();
            long productId = (Long)reportGroupRow.get("PRODUCT_ID");
            if (!workingProductIdsSet.contains(productId)) {
               if (!ComplianceUtils.isProductIntegrated(productId)) {
                  throw BaseStatusCode.getBaseStatusCode(1000);
               }

               if (!ComplianceUtils.isProductRunning(productId)) {
                  throw BaseStatusCode.getBaseStatusCode(1001);
               }
            }

            workingProductIdsSet.add(productId);
            Long componentId = (Long)reportGroupRow.get("COMPONENT_ID");
            String scheduledExportType = (String)reportGroupRow.get("SCHEDULED_EXPORT_CRITERIA_TYPE");
            boolean isMultipleRequest = "MULTIPLE_REQUEST".equalsIgnoreCase(scheduledExportType);
            Row reportComponentRow = dataObject.getRow(
               "ADSModuleVsComponent", new Criteria(Column.getColumn("ADSModuleVsComponent", "COMPONENT_ID"), componentId, 0)
            );
            String groupName = (String)reportComponentRow.get("COMPONENT_NAME");
            if (exportMode != 3) {
               reportArray = new JSONArray();
               requestJSON.put("COMPONENT_ID", componentId);
            }

            if (exportName == null) {
               if (exportMode == 2) {
                  exportName = groupName;
               } else if (exportMode == 1 || exportMode == 5) {
                  Row tabRow = dataObject.getRow("ADSLayout");
                  exportName = (String)tabRow.get("LAYOUT_NAME");
               } else if (exportMode == 0 || exportMode == 4) {
                  Row tabRow = dataObject.getRow("ADSLayout");
                  exportName = (String)tabRow.get("LAYOUT_NAME");
               }
            }

            groupName = this.resourceBundle.getString(groupName);
            Iterator<Row> reportRows = dataObject.getRows(
               "ComplianceReportDetails", new Criteria(Column.getColumn("ComplianceReportDetails", "COMPONENT_ID"), componentId, 0)
            );

            while (reportRows.hasNext()) {
               Row reportRow = reportRows.next();
               if (exportName == null && exportMode == 3) {
                  exportName = this.resourceBundle.getString((String)reportRow.get("REPORT_NAME"));
               }

               Long reportId = (Long)reportRow.get("REPORT_ID");
               requestJSON.put("REPORT_ID", reportId);
               this.addReportData(requestJSON, reportArray, reportRow, productId, componentId, isMultipleRequest);
            }

            if (exportMode != 3) {
               JSONObject reportGroupJSON = new JSONObject();
               reportGroupJSON.put("PRODUCT_ID", productId);
               reportGroupJSON.put("GROUP_ID", componentId);
               reportGroupJSON.put("COMPONENT_ID", componentId);
               reportGroupJSON.put("LAYOUT_ID", requestJSON.optLong("LAYOUT_ID"));
               reportGroupJSON.put("IS_GRAPH_FORMAT_REQUIRED", false);
               reportGroupJSON.put("GROUP_NAME", groupName);
               reportGroupJSON.put("IS_MULTIPLE_REQUEST", isMultipleRequest);
               reportGroupJSON.put("IS_SCHEDULED", this.isScheduled());
               if (requestJSON.has("criteria")) {
                  reportGroupJSON.put("criteria", new JSONObject(String.valueOf(requestJSON.get("criteria"))));
               }

               reportGroupJSON.put("REPORT_LIST", reportArray);
               reportGroupJSON.put("UNIQUE_ID", requestJSON.get("UNIQUE_ID"));
               if (requestJSON.has("ADDITIONAL_PARAMS")) {
                  reportGroupJSON.put("ADDITIONAL_PARAMS", requestJSON.get("ADDITIONAL_PARAMS"));
               }

               this.exportGroupData.add(reportGroupJSON);
            }
         }
      }

      this.exportAdapter.updateTotalEntries(this.getExportId(), this.getExportData().length());
      return exportName;
   }

   private boolean addReportData(JSONObject requestJSON, JSONArray reportGroupArray, Row reportRow, Long productId, Long componentId, boolean isMultipleRequest) throws JSONException, BaseStatusCode {
      boolean reportAddedToExportData = false;
      JSONObject report = new JSONObject();
      Long reportId = (Long)reportRow.get("REPORT_ID");
      report.put("REPORT_ID", reportId);
      report.put("PRODUCT_REPORT_NAME", reportRow.get("PRODUCT_REPORT_NAME").toString());
      String reportName = (String)reportRow.get("REPORT_NAME");
      String var32 = this.resourceBundle.getString(reportName);
      report.put("REPORT_NAME", var32);
      report.put("EXPORT_REPORT_NAME", reportName);
      report.put("COMPONENT_ID", componentId);
      JSONObject reportCriteria = null;
      if (!this.reportGroupCriteriaMap.containsKey(componentId)) {
         JSONObject reportCriteriaRequestJSON = new JSONObject();
         reportCriteriaRequestJSON.put("LAYOUT_ID", requestJSON.get("LAYOUT_ID"));
         if (requestJSON.has("TAB_ID")) {
            reportCriteriaRequestJSON.put("TAB_ID", requestJSON.get("TAB_ID"));
         } else if (requestJSON.has("CONTAINER_ID")) {
            reportCriteriaRequestJSON.put("CONTAINER_ID", requestJSON.get("CONTAINER_ID"));
         }

         if (requestJSON.has("REPORT_ID")) {
            reportCriteriaRequestJSON.put("REPORT_ID", requestJSON.get("REPORT_ID"));
         }

         if (requestJSON.has("REPORT_CRITERIA")) {
            reportCriteriaRequestJSON.put("REPORT_CRITERIA", requestJSON.getJSONObject("REPORT_CRITERIA"));
         }

         if (requestJSON.has("SELECTED_COMPONENT") && ComplianceHandler.hasChildComponents(productId)) {
            boolean forceFetchFromProduct = false;
            reportCriteria = ComplianceUtils.getReportCriteria(productId, reportCriteriaRequestJSON, false);
            if (reportCriteria.has("SELECTED_ELEMENTS")) {
               JSONArray selectedElements = reportCriteria.getJSONArray("SELECTED_ELEMENTS");

               for (int i = 0; i < selectedElements.length(); i++) {
                  if (new Long(String.valueOf(selectedElements.get(i))).equals(requestJSON.getLong("SELECTED_COMPONENT"))) {
                     forceFetchFromProduct = true;
                     reportCriteriaRequestJSON.put("SELECTED_COMPONENT", requestJSON.getLong("SELECTED_COMPONENT"));
                     break;
                  }
               }
            }

            reportCriteria = forceFetchFromProduct ? ComplianceUtils.getReportCriteria(productId, reportCriteriaRequestJSON, true) : new JSONObject();
         } else {
            reportCriteria = ComplianceUtils.getReportCriteria(productId, reportCriteriaRequestJSON, false);
         }

         if (requestJSON.has("REPORT_CRITERIA") && !this.isScheduled()) {
            JSONObject reportCriteriaWithoutAdditionalCriteria = requestJSON.getJSONObject("REPORT_CRITERIA");
            if (!JSONUtil.isNullOrEmpty(reportCriteriaWithoutAdditionalCriteria.optJSONArray("SELECTED_ELEMENTS"))
               || !JSONUtil.isNullOrEmpty(reportCriteriaWithoutAdditionalCriteria.optJSONArray("SELECTED_GROUPS"))) {
               reportCriteria.put("SELECTED_ELEMENTS", reportCriteriaWithoutAdditionalCriteria.optJSONArray("SELECTED_ELEMENTS"));
               reportCriteria.put("SELECTED_GROUPS", reportCriteriaWithoutAdditionalCriteria.optJSONArray("SELECTED_GROUPS"));
            }

            reportCriteria = JSONUtil.appendJSON(reportCriteria, reportCriteriaWithoutAdditionalCriteria);
         } else {
            requestJSON.remove("REPORT_CRITERIA");
         }
      }

      report.put("PRODUCT_ID", productId);
      report.put("IS_MULTIPLE_REQUEST", isMultipleRequest);
      report.put("IS_SCHEDULED", this.isScheduled());
      JSONObject reportJSONObject = null;
      JSONArray reportArray = null;
      JSONObject exportData = this.getExportData();
      if (exportData.has(productId.toString())) {
         reportJSONObject = exportData.optJSONObject(productId.toString());
         reportArray = reportJSONObject.optJSONArray("REPORT_LIST");
      } else {
         reportArray = new JSONArray();
         reportJSONObject = new JSONObject();
         if (requestJSON.has("DATE")) {
            reportJSONObject.put("DATE", requestJSON.optJSONObject("DATE"));
         }
      }

      if (requestJSON.has("SELECTED_COMPONENT") && ComplianceHandler.hasChildComponents(productId)) {
         reportJSONObject.put("SELECTED_COMPONENT", requestJSON.getLong("SELECTED_COMPONENT"));
      }

      if (isMultipleRequest
         && (this.isScheduled() || this.isMultiTabRequest())
         && !this.reportGroupCriteriaMap.containsKey(componentId)
         && reportCriteria != null
         && reportCriteria.has("GROUP_DATA")) {
         JSONArray criteriaArray = new JSONArray();
         JSONArray displayNameArray = new JSONArray();
         JSONArray groupArray = reportCriteria.getJSONArray("GROUP_DATA");

         for (int ix = 0; ix < groupArray.length(); ix++) {
            JSONObject groupObject = groupArray.getJSONObject(ix);
            JSONArray elementsArray = groupObject.getJSONArray("ELEMENTS");

            for (int j = 0; j < elementsArray.length(); j++) {
               JSONObject element = elementsArray.getJSONObject(j);
               JSONArray selectedElement = new JSONArray();
               String elementId = element.optString("ELEMENT_ID", null);
               selectedElement.put(elementId);
               element.put("CRITERIA_NAME", reportCriteria.optString("CRITERIA_NAME", null));
               Iterator<String> keys = reportCriteria.keys();

               while (keys.hasNext()) {
                  String key = keys.next();
                  if (!key.equalsIgnoreCase("GROUP_DATA") && !key.equalsIgnoreCase("SELECTED_ELEMENTS") && !key.equalsIgnoreCase("CRITERIA_NAME")) {
                     element.put(key, reportCriteria.get(key));
                     element.put("ADDITIONAL_CRITERIA", true);
                  }
               }

               element.put("SELECTED_ELEMENTS", selectedElement);
               criteriaArray.put(element);
               if (element.has("ELEMENT_DISPLAY_NAME")) {
                  displayNameArray.put(element.optString("ELEMENT_DISPLAY_NAME", null));
               }
            }
         }

         reportCriteria.remove("GROUP_DATA");
         JSONObject criteriaObject = new JSONObject();
         criteriaObject.put("CRITERIA_LIST", criteriaArray);
         criteriaObject.put("CRITERIA_NAME", displayNameArray);
         this.reportGroupCriteriaMap.put(componentId, criteriaObject);
      } else if (!this.reportGroupCriteriaMap.containsKey(componentId)) {
         JSONArray criteriaArray = new JSONArray();
         JSONArray selectedElementName = new JSONArray();
         if ((this.isScheduled() || this.isMultiTabRequest()) && reportCriteria != null && reportCriteria.has("GROUP_DATA")) {
            JSONArray groupArray = reportCriteria.getJSONArray("GROUP_DATA");
            JSONArray selectedElement = new JSONArray();

            for (int ix = 0; ix < groupArray.length(); ix++) {
               JSONObject groupObject = groupArray.getJSONObject(ix);
               JSONArray elementsArray = groupObject.getJSONArray("ELEMENTS");

               for (int j = 0; j < elementsArray.length(); j++) {
                  JSONObject element = elementsArray.getJSONObject(j);
                  if (element.has("ELEMENT_ID")) {
                     String elementId = element.get("ELEMENT_ID").toString();
                     selectedElement.put(elementId);
                  }

                  if (element.has("ELEMENT_DISPLAY_NAME")) {
                     selectedElementName.put(element.optString("ELEMENT_DISPLAY_NAME", null));
                  }
               }
            }

            reportCriteria.put("SELECTED_ELEMENTS", selectedElement);
         } else if (reportCriteria.has("GROUP_DATA") && reportCriteria.has("SELECTED_ELEMENTS")) {
            JSONArray groupArray = reportCriteria.getJSONArray("GROUP_DATA");
            JSONArray selectedElement = reportCriteria.getJSONArray("GROUP_DATA");
            new ArrayList();
            if (selectedElement.length() > 0) {
               try {
                  String[] selectedElements = JSONUtil.getStringArray(selectedElement);
                  ArrayList<String> selectedElementsList = new ArrayList<>(Arrays.asList(selectedElements));

                  for (int ix = 0; ix < groupArray.length(); ix++) {
                     JSONObject groupObject = groupArray.getJSONObject(ix);
                     JSONArray elementsArray = groupObject.getJSONArray("ELEMENTS");

                     for (int j = 0; j < elementsArray.length(); j++) {
                        JSONObject elementx = elementsArray.getJSONObject(j);
                        String elementId = String.valueOf(elementx.get("ELEMENT_ID"));
                        if (selectedElementsList.contains(elementId)) {
                           Iterator keys = elementx.keys();

                           while (keys.hasNext()) {
                              String key = (String)keys.next();
                              if (!key.equalsIgnoreCase("ELEMENT_ID")
                                 && !key.equalsIgnoreCase("ELEMENT_BACKUP_ID")
                                 && !key.equalsIgnoreCase("ELEMENT_DISPLAY_NAME")) {
                                 reportCriteria.put(key, elementx.get(key));
                              }
                           }
                        }
                     }
                  }
               } catch (Exception var30) {
                  LOGGER.log(Level.SEVERE, "Exception occurred while setting criteria from UI to individual reports", (Throwable)var30);
               }
            }
         }

         reportCriteria.remove("GROUP_DATA");
         criteriaArray.put(reportCriteria);
         JSONObject criteriaObject = new JSONObject();
         criteriaObject.put("CRITERIA_LIST", criteriaArray);
         criteriaObject.put("CRITERIA_NAME", selectedElementName);
         this.reportGroupCriteriaMap.put(componentId, criteriaObject);
      }

      if (requestJSON.has("ADDITIONAL_PARAMS")) {
         report.put("ADDITIONAL_PARAMS", requestJSON.get("ADDITIONAL_PARAMS"));
      }

      if (reportArray != null) {
         reportArray.put(report);
         reportJSONObject.put("REPORT_LIST", reportArray);
         exportData.put(productId.toString(), reportJSONObject);
      }

      if (reportGroupArray != null) {
         reportGroupArray.put(report);
         reportAddedToExportData = true;
      } else {
         reportAddedToExportData = false;
      }

      return reportAddedToExportData;
   }

   @Override
   public boolean completeModuleExport() {
      try {
         this.updateExportedEntries(1);
         if (!this.isSameProduct() && this.getExportMode() != 4 && this.getExportMode() != 6) {
            ComplianceHandler.postExportProcess(this);
         }

         if (this.isScheduled()) {
            if (this.getType().equals("csv")) {
               this.getOutputStream().close();
               this.setOutputStream(null);
            }

            LOGGER.log(Level.INFO, "Compliance Schedule Export Completed, Going to Send Mail.");
            ComplianceHandler.saveHistoryAndSendMail(this);
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred during Compliance Export : Post process", (Throwable)var2);
      }

      return true;
   }
}
