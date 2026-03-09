package com.manageengine.ads.fw.common.incident.export;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.export.ExportData;
import com.manageengine.ads.fw.common.export.ExportManager;
import com.manageengine.ads.fw.common.export.itext.ExportDataList;
import com.manageengine.ads.fw.common.export.itext.ExportItem;
import com.manageengine.ads.fw.common.export.itext.datasource.DataSource;
import com.manageengine.ads.fw.common.export.itext.datasource.ListDataSource;
import com.manageengine.ads.fw.common.export.itext.design.DefaultITextDesign;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.incident.adapter.IncidentAdapterFactory;
import com.manageengine.ads.fw.common.incident.constants.IncidentTableNameConstants;
import com.manageengine.ads.fw.common.incident.export.design.IncidentITextDesign;
import com.manageengine.ads.fw.common.incident.export.handler.IncidentTabDetailsExportHandler;
import com.manageengine.ads.fw.common.incident.util.IncidentDBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IncidentTabExportData extends ExportData {
   public TimeZone timeZone;
   public String dateTimeFormat;
   public Long incidentId;
   public String incidentName;
   public JSONObject incidentProfileDetails;
   public String tabName;
   public Locale locale;
   List<ExportItem> exportItems;

   @Override
   public void init(Long exportId, JSONObject exportDetails) throws Exception {
      this.setUserId(exportDetails.optLong("USER_ID"));
      this.incidentId = exportDetails.getLong("INCIDENT_ID");
      this.timeZone = TimeZone.getTimeZone(exportDetails.optString("TIMEZONE", TimeZone.getDefault().getID()));
      this.dateTimeFormat = PersonalizeUtil.getDateTimeFormat(this.getUserId()).optString("TIME_FORMAT", "HH:mm:ss dd-MM-yyyy");
      Object localeObject = exportDetails.opt("LOCALE");
      if (localeObject != null && localeObject instanceof Locale) {
         this.locale = (Locale)localeObject;
      } else if (localeObject != null && localeObject instanceof String) {
         String[] localeString = ((String)localeObject).split(",");
         if (localeString.length == 2) {
            this.locale = new Locale(localeString[0], localeString[1]);
         }
      }

      if (this.locale == null) {
         this.locale = Locale.getDefault();
      }

      this.setIncidentProfileDetails(this.incidentId, this.getUserId());
      exportDetails.put("INCIDENT_ID", this.incidentId);
      exportDetails.put("EXPORT_NAME", this.incidentName);
      this.setExportName(this.incidentName.length() > 200 ? this.incidentName.substring(0, 200) : this.incidentName);
      if (this.getDesign().equals(new DefaultITextDesign()) && "pdf".equals(this.getType())) {
         this.setDesign(new IncidentITextDesign());
      }

      super.init(exportId, exportDetails);
   }

   @Override
   public JSONObject getIndexParams() throws Exception {
      JSONObject indexParams = new JSONObject();
      String baseImageUrl = System.getProperty("server.home")
         + File.separator
         + ObjectFactory.getServiceProperty("ads.export.base_image_url", "export/images/baseImage.jpg")
            .replace("\\", File.separator)
            .replace("/", File.separator);
      ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle(this.getUserId());
      JSONArray tableValues = new JSONArray();
      tableValues.put(
         new JSONObject()
            .put(
               adsResourceBundle.getString("ads.export.genTime"),
               TimeUtil.getMillisAsUserLocaleDateString(System.currentTimeMillis(), this.dateTimeFormat, this.timeZone)
            )
      );
      tableValues.put(
         new JSONObject().put(adsResourceBundle.getString("ads.incident.created_time"), this.incidentProfileDetails.optString("ads.incident.created_time"))
      );
      indexParams.put("tableValues", tableValues);
      indexParams.put("indexImagePath", baseImageUrl);
      indexParams.put("reportName", this.incidentName);
      return indexParams;
   }

   private void setIncidentProfileDetails(Long incidentId, Long userId) throws Exception {
      this.incidentProfileDetails = new JSONObject();
      ADSResourceBundle resourceBundle = null;

      try {
         resourceBundle = I18N.getInstance().getBundle(this.locale);
      } catch (Exception var22) {
         throw BaseStatusCode.getBaseStatusCode(1003);
      }

      Criteria criteria = new Criteria(Column.getColumn("ADSIncidents", "INCIDENT_ID"), incidentId, 0);
      if (!UserHandler.isAdmin(userId)) {
         criteria = criteria.and(new Criteria(Column.getColumn("ADSIncidentVsUser", "ASSIGN_TO"), userId, 0));
      }

      DataObject dataObject = DBHandler.getPersistenceObject().get(IncidentDBUtil.getIncidentSelectQuery(null, criteria));
      Row incidentRow = dataObject.getFirstRow("ADSIncidents");
      this.incidentName = incidentRow.get("INCIDENT_NAME").toString();
      this.incidentProfileDetails.put("ads.incident.name", this.incidentName);
      Object description = incidentRow.get("INCIDENT_DESCRIPTION");
      this.incidentProfileDetails.put("ads.incident.description", description == null ? "-" : description.toString());
      this.incidentProfileDetails.put("ads.incident.created_by", incidentRow.get("CREATED_BY").toString());
      Long createdTime = (Long)incidentRow.get("CREATED_TIME");
      this.incidentProfileDetails.put("ads.incident.created_time", TimeUtil.getMillisAsUserLocaleDateString(createdTime, this.dateTimeFormat, this.timeZone));
      Long closedTime = (Long)incidentRow.get("CLOSED_TIME");
      this.incidentProfileDetails
         .put(
            "ads.incident.closed_time",
            closedTime != null && closedTime != -1L ? TimeUtil.getMillisAsUserLocaleDateString(closedTime, this.dateTimeFormat, this.timeZone) : "-"
         );
      Long dueDate = (Long)incidentRow.get("DUE_DATE");
      this.incidentProfileDetails
         .put(
            "ads.incident.due_date",
            dueDate != null && dueDate != -1L ? TimeUtil.getMillisAsUserLocaleDateString(dueDate, this.dateTimeFormat, this.timeZone) : "-"
         );
      Long age = (closedTime != null && closedTime != -1L ? closedTime : System.currentTimeMillis()) - createdTime;
      String ageStr = "";
      long ageDays = TimeUnit.MILLISECONDS.toDays(age);
      long ageHours = TimeUnit.MILLISECONDS.toHours(age) % 24L;
      long ageMins = TimeUnit.MILLISECONDS.toMinutes(age) % 60L;
      if (ageDays > 0L) {
         ageStr = ageStr + ageDays + " " + resourceBundle.getString("ads.common.text.days") + "  ";
      }

      if (ageHours > 0L) {
         ageStr = ageStr + ageHours + " " + resourceBundle.getString("ads.common.text.hours") + "  ";
      }

      if (ageMins > 0L) {
         ageStr = ageStr + ageMins + " " + resourceBundle.getString("ads.common.text.minutes") + "  ";
      }

      this.incidentProfileDetails.put("ads.incident.age", ageStr);
      Object severityId = incidentRow.get("SEVERITY_ID");
      if (severityId != null) {
         String incidentSeverity = resourceBundle.getString(dataObject.getFirstRow("ADSIncidentSeverity").get("SEVERITY").toString());
         this.incidentProfileDetails.put("ads.incident.severity", incidentSeverity);
      }

      Object statusId = incidentRow.get("STATUS_ID");
      if (statusId != null) {
         String incidentStatus = resourceBundle.getString(dataObject.getFirstRow("ADSIncidentStatus").get("STATUS").toString());
         this.incidentProfileDetails.put("ads.incident.incident_status", incidentStatus);
      }

      String incidentAssignee = resourceBundle.getString("ads.incident.unassigned");
      if (dataObject.containsTable("ADSIncidentVsUser")) {
         incidentAssignee = dataObject.getFirstRow("ADSIncidentVsUser").get("USER_NAME").toString();
      }

      this.incidentProfileDetails.put("ads.incident.incident_assignee", incidentAssignee);
   }

   public List<ExportItem> fetchExportItem() throws Exception {
      ADSResourceBundle resourceBundle = null;
      ZipOutputStream zipOutputStream = null;
      String outputFileName = this.getExportFileName(this.incidentName);
      String type = this.getType();
      if ("csv".equals(this.getType()) && this.isPasswordProtected()) {
         type = "zip";
      }

      this.setOutFileName(outputFileName + "." + type);

      try {
         resourceBundle = I18N.getInstance().getBundle(this.locale);
      } catch (Exception var21) {
         throw BaseStatusCode.getBaseStatusCode(1003);
      }

      List<ExportItem> exportItems = new ArrayList<>();
      JSONObject additionalParams = new JSONObject();
      additionalParams.put("INCIDENT_ID", this.incidentId);
      additionalParams.put("TIMEZONE", this.timeZone);
      additionalParams.put("EXPORT_TYPE", this.getType());
      additionalParams.put("USER_ID", this.getUserId());
      additionalParams.put("EXPORT_ID", this.getExportId());
      additionalParams.put("LOCALE", this.locale);
      JSONArray tabArr = this.getAvailableTabs();

      for (int i = 0; i < tabArr.length(); i++) {
         JSONObject tabDet = tabArr.optJSONObject(i);
         String tabName = tabDet.optString("TAB_NAME");
         String className = tabDet.optString("TAB_DATA_HANDLER_CLASS");
         ExportItem tabExportItem = new ExportItem();
         DataSource tabDataSource = new ListDataSource();
         ExportDataList tabDataList = (ExportDataList)new WhitelistedReflectionHandler()
            .forName(
               IncidentTableNameConstants.ADSIncidentTabSecurityConstants.ALLOWED_TAB_HANDLER_CLASS,
               IncidentTableNameConstants.ADSIncidentTabSecurityConstants.ALLOWED_TAB_HANDLER_INTERFACE,
               className
            )
            .newInstance();
         tabDataList.setExportParams(additionalParams.put("TAB", tabName));
         tabDataSource.init(1, this.getExportId(), tabDataList);
         JSONArray list = ((ListDataSource)tabDataSource).getList();
         JSONObject details = list.getJSONObject(0);
         if (details.has("EVIDENCE")) {
            JSONArray evidence = details.getJSONArray("EVIDENCE");
            JSONArray childExportData = new JSONArray();
            if (IncidentAdapterFactory.getIncidentUtilAdapter().isIncidentWorkbenchExportAvailable()) {
               for (int j = 0; j < evidence.length(); j++) {
                  JSONObject evidenceData = evidence.getJSONObject(j);
                  if (evidenceData.optString("LOG_OBTAINED_FROM").equals("WORKBENCH")) {
                     evidenceData.put("EXPORT_TYPE", this.getType());
                     evidenceData.put("IS_CHILD_EXPORT", true);
                     childExportData.put(evidenceData);
                  }
               }
            }

            ObjectFactory.getInstance().getExportAdapter().updateTotalEntries(this.getExportId(), evidence.length());
            if (childExportData.length() > 0) {
               ObjectFactory.getInstance().getExportAdapter().updateExportStatus(this.getExportId(), "EXPORTING");
               this.setIsMultiReportExport(Boolean.TRUE);
               this.setOutFileName(outputFileName + ".zip");
               zipOutputStream = ObjectFactory.getInstance()
                  .getExportAdapter()
                  .getZipChildExportHandler(this.getUserId(), this.getExportId(), childExportData, this.getOutFileName(), this.getPassword());
            }
         }

         JSONArray additionalData = details.optJSONArray("ADDITIONAL_DATA");
         if (additionalData != null) {
            for (int jx = 0; jx < additionalData.length(); jx++) {
               JSONObject temp = additionalData.getJSONObject(jx);
               this.incidentProfileDetails.put(temp.optString("KEY"), temp.optString("VALUE", null));
            }
         }

         if (tabDataSource.getTotalCount() > 0L) {
            tabExportItem.setDataSource(tabDataSource);
            tabExportItem.setParams(tabDataList.getExportParams());
            tabExportItem.setIndexNeeded(false);
            tabExportItem.setType("data");
            exportItems.add(tabExportItem);
         }
      }

      ExportItem exportItem = new ExportItem();
      DataSource dataSource = new ListDataSource();
      dataSource.init(1, this.getExportId(), new IncidentTabDetailsExportHandler(this.incidentProfileDetails, this.getType(), this.locale));
      exportItem.setDataSource(dataSource);
      exportItem.setIndexNeeded(false);
      exportItem.setTitle(resourceBundle.getString("ads.incident.export.details.title"));
      exportItem.setType("details");
      exportItems.add(0, exportItem);
      if (zipOutputStream != null) {
         zipOutputStream.closeEntry();
         zipOutputStream.putNextEntry(ExportManager.getZipParams("Overview." + this.getType(), this.getPassword()));
         this.setOutputStream(zipOutputStream);
      }

      return exportItems;
   }

   @Override
   public List<ExportItem> getExportItems() throws Exception {
      if (this.exportItems == null) {
         this.exportItems = this.fetchExportItem();
      }

      return this.exportItems;
   }

   protected JSONArray getAvailableTabs() throws DataAccessException, JSONException {
      JSONArray tabList = new JSONArray();
      SortColumn sortColumn = new SortColumn(Column.getColumn("ADSIncidentUITabDetails", "PRIORITY"), true);
      DataObject dataObject = IncidentDBUtil.getEntireTableDO("ADSIncidentUITabDetails", null, sortColumn);
      if (dataObject != null && !dataObject.isEmpty()) {
         Iterator it = dataObject.getRows("ADSIncidentUITabDetails");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            JSONObject temp = new JSONObject();
            temp.put("TAB_NAME", row.get("TAB_NAME").toString());
            temp.put("TAB_DATA_HANDLER_CLASS", row.get("TAB_DATA_HANDLER_CLASS"));
            tabList.put(temp);
         }
      }

      return tabList;
   }

   @Override
   public boolean completeModuleExport() {
      return false;
   }

   public String getExportFileName(String exportName) {
      SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss");
      String outputFileName = ObjectFactory.getServiceProperty("ads.export.output_dir", "")
         + "_"
         + this.getExportModule()
         + "_"
         + dateFormat.format(new Date(this.getStartedTime()))
         + "_!"
         + UUID.randomUUID();
      return this.formatFileName(outputFileName);
   }

   public String formatFileName(String text) {
      return text.replaceAll("[\\[\\]\\\\~#%&*{}/:<>?,|\"' '-]", "_").replaceAll("_+", "_");
   }
}
