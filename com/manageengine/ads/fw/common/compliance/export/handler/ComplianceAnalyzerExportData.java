package com.manageengine.ads.fw.common.compliance.export.handler;

import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.analyzer.ComplianceAnalyzerHandler;
import com.manageengine.ads.fw.common.compliance.analyzer.constants.ComplianceAnalyzerConstants;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceData;
import com.manageengine.ads.fw.common.compliance.analyzer.db.ComplianceDBUtil;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceSchedulerUtil;
import com.manageengine.ads.fw.common.compliance.common.ComplianceUtil;
import com.manageengine.ads.fw.common.compliance.export.design.ComplianceAnalyzerItextDesign;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.export.adapter.ExportPasswordAdapter;
import com.manageengine.ads.fw.common.export.compliance.ComplianceExportDataList;
import com.manageengine.ads.fw.common.export.itext.ExportItem;
import com.manageengine.ads.fw.common.export.itext.datasource.DataSource;
import com.manageengine.ads.fw.common.export.itext.datasource.ListDataSource;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D.Double;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FilenameUtils;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartRenderingInfo;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.CenterTextMode;
import org.jfree.chart.plot.RingPlot;
import org.jfree.chart.title.LegendTitle;
import org.jfree.data.general.DefaultPieDataset;
import org.jfree.ui.RectangleEdge;
import org.jfree.ui.RectangleInsets;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceAnalyzerExportData extends ComplianceExportData {
   private JSONArray selectedSources;
   private Long policyID;
   private String layoutDescription;
   private String layoutName;
   private static final Logger LOGGER = Logger.getLogger(ComplianceAnalyzerExportData.class.getName());
   private boolean isCustomCompliance = false;
   private JSONArray selectedSourcesDisplayNames;
   private Long lastAnalyzedTime;
   private ComplianceData complianceData;
   private static final String CHART_TOTAL = "CHART_TOTAL";
   private static final String PERCENTAGE_DELIMITER = "%";
   private String[] statusKeyPriorityList = new String[]{
      ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getDisplayText(),
      ComplianceAnalyzerConstants.ResponseStatusCode.ATTENTION.getDisplayText(),
      ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getDisplayText(),
      ComplianceAnalyzerConstants.ResponseStatusCode.MANUAL_VERIFICATION.getDisplayText(),
      ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getDisplayText()
   };

   @Override
   public void init(Long exportId, JSONObject requestObject) throws Exception {
      super.init(exportId, requestObject);
      this.setExportMode(requestObject.optInt("EXPORT_MODE", 7));
      this.policyID = requestObject.getLong("POLICY_ID");
      if (requestObject.has("IS_PREDEFINED")) {
         this.isCustomCompliance = !requestObject.optBoolean("IS_PREDEFINED");
      } else {
         this.isCustomCompliance = !ComplianceDBUtil.isPredefinedCompliance(this.policyID);
      }

      this.complianceData = new ComplianceData(this.policyID, this.isCustomCompliance);
      Row layoutRow = this.complianceData.getDataObject().getFirstRow("ADSLayout");
      Row policyRow = this.complianceData.getDataObject().getFirstRow("CompliancePolicy");
      this.isAnalyzerCompliance = !(Boolean)policyRow.get("IS_SECURITY_POSTURE") && ComplianceUtil.isAnalysisSupported(policyRow, null, this.getUserId(), null);
      this.layoutName = (String)layoutRow.get("LAYOUT_NAME");
      Long layoutId = (Long)layoutRow.get("LAYOUT_ID");
      this.layoutDescription = (String)layoutRow.get("DESCRIPTION");
      requestObject.put("LAYOUT_ID", layoutId);
      if (this.isScheduled() && requestObject.has("EXPORT_NAME")) {
         this.setExportName(this.resourceBundle.getString(this.layoutName) + " " + this.scheduleName);
      } else {
         this.setExportName(
            (!this.isAnalyzerCompliance ? this.resourceBundle.getString("ads.compliance.security_posture") + " - " : "")
               + this.resourceBundle.getString(this.layoutName)
         );
      }

      this.setExportFolder(ObjectFactory.getServiceProperty("compliance_analyzer_export_dir", "Compliance Analyzer\\"));
      if (this.isAnalyzerCompliance) {
         this.exportAdapter
            .setExportName(
               exportId, this.isScheduled() ? this.getExportName() : this.getExportFileName() + "." + (this.getExportMode() == 6 ? this.getType() : "zip")
            );
      } else {
         this.exportAdapter.setExportName(exportId, this.getExportName());
      }

      if (this.isAnalyzerCompliance) {
         JSONObject criteriaJson = requestObject.optJSONObject("criteria");
         JSONObject dateJson;
         if (criteriaJson != null && criteriaJson.has("DATE")) {
            dateJson = criteriaJson.getJSONObject("DATE");
         } else {
            dateJson = requestObject.optJSONObject("DATE");
            requestObject.put("criteria", new JSONObject().put("DATE", dateJson));
         }

         this.setDateInfo(dateJson);
      }

      if (!this.isAnalyzerCompliance) {
         String selectedSourceFromClient = requestObject.optString("SELECTED_SOURCE", null);
         JSONArray configuredSourcesArray = this.complianceData
            .getSelectedSourceDataForClient()
            .optJSONArray("SOURCE_DATA")
            .getJSONObject(0)
            .getJSONArray("ELEMENTS");
         this.selectedSources = new JSONArray();
         this.selectedSourcesDisplayNames = new JSONArray();
         if (selectedSourceFromClient != null) {
            this.selectedSources.put(selectedSourceFromClient);

            for (int i = 0; i < configuredSourcesArray.length(); i++) {
               if (configuredSourcesArray.getJSONObject(i).get("ELEMENT_ID").toString().equalsIgnoreCase(selectedSourceFromClient)) {
                  this.selectedSourcesDisplayNames.put(configuredSourcesArray.getJSONObject(i).get("ELEMENT_DISPLAY_NAME").toString());
                  break;
               }
            }
         } else {
            for (int ix = 0; ix < configuredSourcesArray.length(); ix++) {
               this.selectedSources.put(configuredSourcesArray.getJSONObject(ix).get("ELEMENT_ID").toString());
               this.selectedSourcesDisplayNames.put(configuredSourcesArray.getJSONObject(ix).get("ELEMENT_DISPLAY_NAME").toString());
            }
         }
      }

      if (this.isScheduled() || requestObject.has("RUN_ANALYSIS") && requestObject.getBoolean("RUN_ANALYSIS")) {
         try {
            this.exportAdapter.updateExportStatus(exportId, "STARTED");
            if (!ComplianceSchedulerUtil.initiateAnalysisInSequence(
                  this.policyID, this.isCustomCompliance, this.selectedSources != null ? this.selectedSources : null, this.getExportId()
               )
               || !ComplianceSchedulerUtil.waitTillAnalysisCompletes(this.policyID, this.isCustomCompliance)) {
               LOGGER.log(Level.SEVERE, "There is some problem in running analysis for Policy {0}", this.policyID);
               this.exportAdapter.updateExportStatus(exportId, "STOPPED");
               return;
            }

            this.lastAnalyzedTime = System.currentTimeMillis();
         } catch (Exception var9) {
            LOGGER.log(Level.SEVERE, "Exception while Running Analysis schedules", (Throwable)var9);
         }
      } else if (ComplianceSchedulerUtil.isAnalysisRunning(this.policyID, false)) {
         this.exportAdapter.updateExportStatus(exportId, "STARTED");
         ComplianceSchedulerUtil.waitTillAnalysisCompletes(this.policyID, false);
      } else {
         this.lastAnalyzedTime = (Long)ComplianceSchedulerUtil.getScheduleDetails(this.policyID.longValue(), false)
            .get(ComplianceAnalyzerConstants.RequestConstants.LAST_EXECUTED_TIME);
      }

      ComplianceHandler.setExportLoadingMessage(exportId, null);
      this.setupdateExportEntries(false);
      this.setDesign(new ComplianceAnalyzerItextDesign(this.getLocale()));
      this.populateComplianceActExportData();
      ExportPasswordAdapter passwordAdapter = (ExportPasswordAdapter)ObjectFactory.getInstance().getImpl("EXPORT_PASSWORD_IMPL_CLASS");
      if (passwordAdapter != null) {
         String exportPassword = passwordAdapter.getPassword(this.getUserId());
         if (exportPassword != null) {
            this.setPassword(exportPassword);
         }
      }

      if (this.isAnalyzerCompliance) {
         this.populateReportExportData(requestObject, 4, true);
      }

      this.setStartedTime(System.currentTimeMillis());
      this.exportAdapter.updateTotalEntries(this.getExportId(), this.isAnalyzerCompliance ? 1L : this.selectedSources.length());
      this.exportAdapter.updateExportStatus(this.getExportId(), "EXPORTING", this.getExportName(), this.getStartedTime());
      boolean isZipNeededForCSV = "csv".equalsIgnoreCase(this.getType()) && this.isPasswordProtected();
      if (!this.isAnalyzerCompliance || 7 != this.getExportMode() && !isZipNeededForCSV) {
         if (!this.isAnalyzerCompliance && isZipNeededForCSV) {
            this.setOutFileName(this.getExportFolder() + this.getExportFileName() + "." + "zip");
         } else {
            this.setOutFileName(this.getExportFolder() + this.getExportFileName() + "." + this.getType());
            this.setOutputStream(ObjectFactory.getInstance().getFileAdapter().writeFile(this.getUserId(), this.getOutFileName()));
         }
      } else {
         if (this.isAnalyzerCompliance) {
            this.createZipForIndividualReports(true);
         }

         this.setOutFileName(
            this.getExportFolder()
               + this.getExportFileName(this.resourceBundle.getString(this.layoutName) + "_" + this.resourceBundle.getString("ads.complance.overview"))
               + "."
               + this.getType()
         );
      }

      if (this.isAnalyzerCompliance) {
         this.setReportOverviewExportData();
      }

      this.setBackgroundPageColor(ComplianceAnalyzerItextDesign.BACKGROUND_COLOR);
   }

   private void populateExportItems(String source, String sourceDisplayName) throws Exception {
      boolean isSummaryExport = this.getExportMode() == 6;
      if (source != null) {
         this.complianceData.setSelectedSourceFilter(new JSONArray().put(source));
      }

      JSONArray actList = ComplianceAnalyzerHandler.getComplianceAnalyzerActResults(
         this.complianceData, new ResponseBuilder(), this.resourceBundle, this.getExportMode() == 6, true, true
      );
      JSONObject chartData = this.getChartDetails(actList);
      boolean isPdfExport = this.getType().equalsIgnoreCase("pdf");
      if (isPdfExport) {
         JSONObject exportParams = new JSONObject();
         exportParams.put("DESCRIPTION", this.resourceBundle.getString(this.layoutDescription));
         exportParams.put(
            "COMPLIANCE_CHART",
            this.getPieChartImage(
               chartData,
               this.statusKeyPriorityList,
               this.isAnalyzerCompliance
                  ? ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getDisplayText()
                  : ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getDisplayText()
            )
         );
         ExportItem complianceHeaderItem = new ExportItem();
         if (source != null && this.selectedSources.length() > 1) {
            complianceHeaderItem.setTitle(sourceDisplayName);
         }

         complianceHeaderItem.setParams(exportParams);
         complianceHeaderItem.setType("COMPLIANCE_HEADER");
         this.exportItemList.add(complianceHeaderItem);
      } else {
         JSONArray countOverviewDataList = new JSONArray();
         countOverviewDataList.put(
            new JSONObject()
               .put("data", this.resourceBundle.getString("ads.common.text.status") + "," + this.resourceBundle.getString("ads.common.text.percentage"))
         );
         int total = chartData.getInt("CHART_TOTAL");

         for (String key : this.statusKeyPriorityList) {
            countOverviewDataList.put(
               new JSONObject().put("data", this.resourceBundle.getString(key) + "," + Math.round(chartData.optDouble(key, 0.0) / total * 100.0) + " %")
            );
         }

         ExportItem exportItem = new ExportItem();
         exportItem.setTitle(this.getExportName() + (source != null ? " - " + this.escapeCSV(sourceDisplayName) : ""));
         exportItem.setIndexNeeded(false);
         DataSource dataSource = new ListDataSource();
         dataSource.init(0, this.getExportId(), new ComplianceExportDataList(countOverviewDataList));
         exportItem.setDataSource(dataSource);
         this.exportItemList.add(exportItem);
      }

      ArrayList<ExportItem> detailedDataItems = new ArrayList<>();
      JSONArray actOverviewDataList = new JSONArray();
      if (!isPdfExport) {
         actOverviewDataList.put(
            new JSONObject()
               .put(
                  "data",
                  this.resourceBundle.getString(this.isAnalyzerCompliance ? "ads.compliance.compliance_act" : "ads.compliance.rules")
                     + ","
                     + this.resourceBundle.getString("ads.common.text.status")
               )
         );
      }

      for (int index = 0; index < actList.length(); index++) {
         JSONObject actDetails = actList.getJSONObject(index);
         JSONObject actData = actDetails.optJSONObject("ACT_DATA");
         String actName = actDetails.getString("ACT_NAME");
         String actType = actDetails.getString("ACT_TYPE");
         if (source != null) {
            actDetails.put("SELECTED_SOURCE", sourceDisplayName);
         }

         if (isPdfExport) {
            ExportItem complianceTile = new ExportItem();
            complianceTile.setParams(actDetails);
            complianceTile.setType("COMPLIANCE_ACT");
            this.exportItemList.add(complianceTile);
         } else {
            int status = actData.optInt("STATUS_ID", 7);
            actOverviewDataList.put(
               new JSONObject()
                  .put(
                     "data",
                     this.resourceBundle.getString(actName)
                        + ","
                        + this.resourceBundle.getString(ComplianceAnalyzerConstants.ResponseStatusCode.getCode(status).getDisplayText())
                  )
            );
         }

         if ("AUTOMATIC".equalsIgnoreCase(actType) && actData != null) {
            JSONObject resultTypeJson = actData.optJSONObject("RESULT_TYPE");
            JSONArray resultListArray = actData.optJSONArray("RESULT_LIST");
            JSONObject sourceCountDetails = actData.optJSONObject("STATUS_RESULT_TABLE_LIST");
            JSONArray columns = null;
            JSONObject headers = null;
            if (resultTypeJson != null && resultTypeJson.has("COLUMNS")) {
               columns = resultTypeJson.optJSONArray("COLUMNS");
               headers = new JSONObject();

               for (int columnIndex = 0; columnIndex < columns.length(); columnIndex++) {
                  headers.put(String.valueOf(columnIndex + 1), columns.opt(columnIndex));
               }
            }

            if (!isPdfExport
               || isSummaryExport
               || resultListArray == null
               || resultListArray.length() <= 0
               || sourceCountDetails == null
               || sourceCountDetails.optInt("FAILED", 0) <= 0 && sourceCountDetails.optInt("UNABLE_VERIFY", 0) <= 0) {
               if (!isPdfExport) {
                  if (actData.has("STATUS_RESULT_TABLE_LIST")) {
                     JSONObject json = actData.getJSONObject("STATUS_RESULT_TABLE_LIST");
                     JSONArray summaryDataList = new JSONArray();
                     summaryDataList.put(new JSONObject().put("data", this.resourceBundle.getString("ads.compliance.all_source") + "," + json.optInt("ALL", 0)));
                     summaryDataList.put(
                        new JSONObject()
                           .put(
                              "data",
                              this.resourceBundle.getString(ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getDisplayText())
                                 + ","
                                 + json.optInt("UNABLE_VERIFY", 0)
                           )
                     );
                     summaryDataList.put(
                        new JSONObject().put("data", this.resourceBundle.getString("ads.compliance.success_source") + "," + json.optInt("SUCCESS", 0))
                     );
                     summaryDataList.put(
                        new JSONObject().put("data", this.resourceBundle.getString("ads.compliance.failed_source") + "," + json.optInt("FAILED", 0))
                     );
                     ExportItem actResultCountExportItem = new ExportItem();
                     actResultCountExportItem.setTitle(
                        this.resourceBundle.getString(actDetails.optString("ACT_NAME")) + " - " + this.resourceBundle.getString("ads.common.text.summary")
                     );
                     DataSource dataSource = new ListDataSource();
                     dataSource.init(0, this.getExportId(), new ComplianceExportDataList(summaryDataList));
                     actResultCountExportItem.setDataSource(dataSource);
                     actResultCountExportItem.setIndexNeeded(false);
                     detailedDataItems.add(actResultCountExportItem);
                  }

                  if (!isSummaryExport
                     && resultListArray != null
                     && resultListArray.length() > 0
                     && sourceCountDetails != null
                     && sourceCountDetails.optInt("ALL", 0) > 0
                     && columns != null) {
                     JSONArray summaryDataList = new JSONArray();
                     StringBuilder sourceDetailHeader = new StringBuilder();

                     for (int columnIndex = 0; columnIndex < columns.length(); columnIndex++) {
                        sourceDetailHeader.append(
                           this.resourceBundle.getString("ads.compliance.analyzer.column." + columns.getString(columnIndex).toLowerCase())
                        );
                        if (columnIndex + 1 != columns.length()) {
                           sourceDetailHeader.append(",");
                        }
                     }

                     summaryDataList.put(new JSONObject().put("data", sourceDetailHeader.toString()));

                     for (int j = 0; j < resultListArray.length(); j++) {
                        JSONObject sourceDetailJson = resultListArray.getJSONObject(j);
                        StringBuilder sourceDetailData = new StringBuilder();

                        for (int columnIndexx = 0; columnIndexx < columns.length(); columnIndexx++) {
                           String column = columns.getString(columnIndexx);
                           if (column.equalsIgnoreCase("STATUS")) {
                              sourceDetailData.append(
                                 this.escapeCSV(this.resourceBundle.getString(sourceDetailJson.getJSONObject("STATUS").getString("VALUE")))
                              );
                           } else {
                              sourceDetailData.append(this.escapeCSV(sourceDetailJson.getString(column)));
                           }

                           if (columnIndexx + 1 != columns.length()) {
                              sourceDetailData.append(",");
                           }
                        }

                        summaryDataList.put(new JSONObject().put("data", sourceDetailData.toString()));
                     }

                     ExportItem ruleDetails = new ExportItem();
                     ruleDetails.setTitle(
                        this.resourceBundle.getString(actDetails.optString("ACT_NAME"))
                           + " - "
                           + this.resourceBundle.getString("ads.compliance.export.source_details")
                     );
                     DataSource dataSource = new ListDataSource();
                     dataSource.init(0, this.getExportId(), new ComplianceExportDataList(summaryDataList));
                     ruleDetails.setDataSource(dataSource);
                     detailedDataItems.add(ruleDetails);
                  }
               }
            } else {
               JSONObject resultTableParams = new JSONObject();
               resultTableParams.put("headers", headers);
               resultTableParams.put("tableType", "linear");
               resultTableParams.put("I18N_TABLE_HEADER_PREFIX", "ads.compliance.analyzer.column.");
               resultTableParams.put("TITLE_BACKGROUND", false);
               resultTableParams.put("TITLE_LINK", sourceDisplayName + this.resourceBundle.getString(actName));
               resultTableParams.put("CRITERIA_COLUMN_KEY", "STATUS");
               JSONArray criteriaColumnsValues = new JSONArray();
               criteriaColumnsValues.put(ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getDisplayText());
               criteriaColumnsValues.put(ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getDisplayText());
               resultTableParams.put("CRITERIA_COLUMN_VALUES", criteriaColumnsValues);
               resultTableParams.put("CRITERIA_COLUMN_DISPLAY_KEY", "VALUE");
               resultTableParams.put("CRITERIA_COLUMN_PRESENT", true);
               ExportItem resultTableItem = new ExportItem();
               DataSource resultTableDataSource = new ListDataSource();
               ComplianceExportDataList complianceExportDataList = new ComplianceExportDataList(resultListArray);
               resultTableDataSource.init(0, this.getExportId(), complianceExportDataList);
               resultTableItem.setDataSource(resultTableDataSource);
               resultTableItem.setTitle(actName);
               resultTableItem.setType("ITEM_TABLE");
               resultTableItem.setParams(resultTableParams);
               detailedDataItems.add(resultTableItem);
            }
         } else if ("DOCUMENT".equalsIgnoreCase(actType) && !isSummaryExport && actData != null && actData.has("FILE_ID")) {
            Long fileId = actData.getLong("FILE_ID");
            String fileName = actData.getString("FILE_NAME");
            ComplianceHandler.addDocumentToExport(
               fileId,
               this,
               this.formatFileName(this.resourceBundle.getString("ads.compliance.document_uploaded") + "_" + this.resourceBundle.getString(actName))
                  + "."
                  + FilenameUtils.getExtension(fileName)
            );
         } else if ("REPORT".equalsIgnoreCase(actType) && isPdfExport) {
            ExportItem complianceReportItem = new ExportItem();
            complianceReportItem.setType("COMPLIANCE_REPORT");
            JSONArray reportData = actData.getJSONArray("REPORT_DATA");
            DataSource complianceReportDataSource = new ListDataSource();
            ComplianceExportDataList complianceExportDataList = new ComplianceExportDataList(reportData);
            complianceReportDataSource.init(0, this.getExportId(), complianceExportDataList);
            complianceReportItem.setDataSource(complianceReportDataSource);
            JSONObject reportExportParams = new JSONObject();
            reportExportParams.put("OVERVIEW_GROUPS", this.overviewGeneratedGroups);
            reportExportParams.put("TITLE_LINK", sourceDisplayName + this.resourceBundle.getString(actName));
            reportExportParams.put("TITLE", actName);
            reportExportParams.put("TITLE_BACKGROUND", false);
            reportExportParams.put("WARNINGS", actDetails.optJSONArray("WARNINGS"));
            complianceReportItem.setParams(reportExportParams);
            detailedDataItems.add(complianceReportItem);
         }
      }

      if (!isPdfExport) {
         ExportItem overviewExportItem = new ExportItem();
         overviewExportItem.setTitle(
            this.resourceBundle.getString(this.isAnalyzerCompliance ? "ads.compliance.export.acts_overview" : "ads.compliance.export.rules_overview")
         );
         DataSource dataSource = new ListDataSource();
         dataSource.init(0, this.getExportId(), new ComplianceExportDataList(actOverviewDataList));
         overviewExportItem.setDataSource(dataSource);
         this.exportItemList.add(overviewExportItem);
      }

      this.exportItemList.addAll(detailedDataItems);
   }

   private void populateComplianceActExportData() throws Exception {
      if (this.selectedSources != null) {
         for (int i = 0; i < this.selectedSources.length(); i++) {
            String source = this.selectedSources.getString(i);
            String sourceDisplayName = this.selectedSourcesDisplayNames.getString(i);
            this.populateExportItems(source, sourceDisplayName);
         }
      } else {
         this.populateExportItems(null, "");
      }
   }

   private String escapeCSV(String text) {
      return text.replaceAll(",", " | ");
   }

   @Override
   public JSONObject getIndexParams() {
      JSONObject jsonObject = new JSONObject();
      if ("pdf".equalsIgnoreCase(this.getType())) {
         JSONArray tableValues = new JSONArray();
         if (this.isAnalyzerCompliance) {
            tableValues.put(
               new JSONObject()
                  .put(this.resourceBundle.getString("ads.compliance.export.fromTime"), this.getDateTimefromSeconds(this.getDateInfo().getLong("startDate")))
            );
            tableValues.put(
               new JSONObject()
                  .put(this.resourceBundle.getString("ads.compliance.export.toTime"), this.getDateTimefromSeconds(this.getDateInfo().getLong("endDate")))
            );
         }

         tableValues.put(
            new JSONObject().put(this.resourceBundle.getString("ads.compliance.export.last_analysed_time"), this.getDateTimefromSeconds(this.lastAnalyzedTime))
         );
         tableValues.put(
            new JSONObject()
               .put(this.resourceBundle.getString("ads.compliance.export.export_started_time"), this.getDateTimefromSeconds(this.getStartedTime()))
         );
         if (this.scheduleName != null) {
            tableValues.put(new JSONObject().put(this.resourceBundle.getString("ads.compliance.schedule_name"), this.scheduleName));
         }

         jsonObject.put("tableValues", tableValues);
         jsonObject.put("reportName", this.resourceBundle.getString(this.layoutName));
         jsonObject.put("SELECTED_SOURCE", this.selectedSourcesDisplayNames);
         jsonObject.put("indexImagePath", System.getProperty("server.home") + File.separator + ObjectFactory.getServiceProperty("export.main_image", ""));
         return jsonObject;
      } else {
         return jsonObject;
      }
   }

   public JSONObject getChartDetails(JSONArray complianceActs) {
      JSONObject chartDetails = new JSONObject();

      for (int i = 0; i < complianceActs.length(); i++) {
         JSONObject complianceAct = complianceActs.getJSONObject(i).getJSONObject("ACT_DATA");
         if (complianceAct != null) {
            String statusKey = ComplianceAnalyzerConstants.ResponseStatusCode.getCode(complianceAct.optInt("STATUS_ID", 7)).getDisplayText();
            if (!chartDetails.has(statusKey)) {
               chartDetails.put(statusKey, 1L);
            } else {
               chartDetails.put(statusKey, chartDetails.getLong(statusKey) + 1L);
            }
         }
      }

      chartDetails.put("CHART_TOTAL", complianceActs.length());
      return chartDetails;
   }

   private BufferedImage getPieChartImage(JSONObject chartData, String[] chartValueKeys, String chartPercentageCriteria) {
      ComplianceAnalyzerItextDesign complianceDesign = (ComplianceAnalyzerItextDesign)this.getDesign();
      DefaultPieDataset pieDataset = new DefaultPieDataset();
      JFreeChart ringChart = ChartFactory.createRingChart(null, pieDataset, true, true, false);
      ringChart.setBackgroundPaint(ComplianceAnalyzerItextDesign.BACKGROUND_COLOR);
      LegendTitle legend = ringChart.getLegend();
      legend.setBackgroundPaint(ComplianceAnalyzerItextDesign.BACKGROUND_COLOR);
      legend.setPosition(RectangleEdge.RIGHT);
      legend.setPadding(0.0, 15.0, 0.0, 0.0);
      legend.setBorder(0.0, 0.0, 0.0, 0.0);
      legend.setItemFont(complianceDesign.getJavaFont(25));
      legend.setLegendItemGraphicPadding(new RectangleInsets(0.0, 10.0, 0.0, 10.0));
      RingPlot pie = (RingPlot)ringChart.getPlot();
      pie.setSectionDepth(0.17);
      pie.setNoDataMessage(this.resourceBundle.getString("ads.compliance.no_data"));
      double totalActs = chartData.optDouble("CHART_TOTAL", 0.0);
      double chartCriteriaActCount = chartData.optDouble(chartPercentageCriteria, 0.0);

      for (String statusKey : chartValueKeys) {
         if (chartData.has(statusKey)) {
            double statusActValue = chartData.optDouble(statusKey, 0.0);
            String newStatusKey = this.resourceBundle.getString(statusKey) + " - " + Math.round(statusActValue / totalActs * 100.0) + "%";
            pieDataset.setValue(newStatusKey, statusActValue);
            pie.setSectionPaint(newStatusKey, ComplianceAnalyzerItextDesign.getColorForStatus(statusKey));
            pie.setSectionOutlineStroke(newStatusKey, new BasicStroke(2.0F));
            pie.setSectionOutlinePaint(newStatusKey, Color.WHITE);
         }
      }

      pie.setShadowPaint(ComplianceAnalyzerItextDesign.BACKGROUND_COLOR);
      pie.setBackgroundPaint(ComplianceAnalyzerItextDesign.BACKGROUND_COLOR);
      pie.setCenterTextMode(CenterTextMode.FIXED);
      pie.setCenterText((int)Math.round(chartCriteriaActCount / totalActs * 100.0) + "%");
      pie.setCenterTextFont(complianceDesign.getJavaFont(60));
      pie.setLabelGenerator(null);
      pie.setSeparatorsVisible(false);
      pie.setLegendItemShape(new Double(-10.0, -10.0, 20.0, 20.0));
      pie.setOutlineVisible(false);
      BufferedImage img = new BufferedImage(625, 350, 1);
      Graphics2D g2 = img.createGraphics();
      g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      g2.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
      g2.setBackground(ComplianceAnalyzerItextDesign.BACKGROUND_COLOR);
      ringChart.draw(g2, new Double(0.0, 0.0, 625.0, 350.0), new ChartRenderingInfo());
      g2.dispose();
      return img;
   }
}
