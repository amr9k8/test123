package com.manageengine.ads.fw.common.export;

import com.lowagie.text.PageSize;
import com.lowagie.text.Rectangle;
import com.manageengine.ads.fw.common.export.adapter.ExportPasswordAdapter;
import com.manageengine.ads.fw.common.export.itext.ExportItem;
import com.manageengine.ads.fw.common.export.itext.design.DefaultITextDesign;
import com.manageengine.ads.fw.common.export.itext.design.ITextDesign;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import java.awt.Color;
import java.io.File;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public abstract class ExportData {
   protected static final String TO_TIME = "ads.export.toTime";
   protected static final String FROM_TIME = "ads.export.fromTime";
   protected static final String GENERATION_TIME = "ads.export.genTime";
   protected static final String TOTAL_NO_OF_LOGS = "ads.export.total_no_of_logs";
   private String exportModule;
   private long exportId;
   private String type;
   private String exportName;
   private long userId;
   private long startedTime;
   protected String generationTime;
   private String password;
   private String outFileName;
   private JSONObject dateInfo;
   private OutputStream outputStream;
   private boolean isExportcomplete = false;
   private boolean isupdateExportEntries = true;
   private ITextDesign design;
   private long totalEntries;
   private boolean isSeparateFilesRequired = false;
   protected Rectangle page;
   private Boolean isMultiReportExport = false;

   public void init(Long exportId, JSONObject exportDetails) throws Exception {
      this.setExportId(exportId);
      this.setUserId(exportDetails.optLong("USER_ID"));
      this.setStartedTime(System.currentTimeMillis());
      this.setType(exportDetails.optString("EXPORT_TYPE", "pdf"));
      this.setExportName(exportDetails.optString("EXPORT_NAME"));
      this.setExportModule(exportDetails.optString("EXPORT_MODULE"));
      if (exportDetails.has("DATE") && exportDetails.get("DATE") instanceof JSONObject) {
         this.setDateInfo(exportDetails.getJSONObject("DATE"));
      } else {
         this.setDateInfo(new JSONObject(exportDetails.optString("DATE", new JSONObject().toString())));
      }

      ExportPasswordAdapter passwordAdapter = (ExportPasswordAdapter)ObjectFactory.getInstance().getImpl("EXPORT_PASSWORD_IMPL_CLASS");
      if (passwordAdapter != null) {
         String exportPassword = passwordAdapter.getPassword(this.getUserId());
         if (exportPassword != null) {
            this.setPassword(exportPassword);
         }
      }

      List<ExportItem> exportItems = this.getExportItems();
      long totalEntries = 0L;

      for (ExportItem exportItem : exportItems) {
         totalEntries += exportItem.getDataSource().getTotalCount();
      }

      this.setTotalEntries(totalEntries);
      ObjectFactory.getInstance().getExportAdapter().updateTotalEntries(exportId, totalEntries);
   }

   public JSONObject getIndexPageParams() throws Exception {
      JSONObject indexParams = this.getIndexParams();
      indexParams.put("ads.export.print_side_header_footer", ObjectFactory.getServiceProperty("ads.export.print_side_header_footer"));
      return indexParams;
   }

   public JSONObject getIndexParams() throws Exception {
      JSONObject indexParams = new JSONObject();
      if ("pdf".equalsIgnoreCase(this.getType())) {
         JSONObject exportDetails = ObjectFactory.getInstance().getExportAdapter().getExportParams(this.getExportId());
         String dateTimeFormat = PersonalizeUtil.getDateTimeFormat(this.getUserId()).optString("TIME_FORMAT", "HH:mm:ss dd-MM-yyyy");
         SimpleDateFormat dateFormat = TimeUtil.getUserLocaleDateFormatter(dateTimeFormat);
         if (exportDetails.has("TIMEZONE")) {
            dateFormat.setTimeZone(TimeZone.getTimeZone(exportDetails.getString("TIMEZONE")));
         }

         this.generationTime = dateFormat.format(new Date());
         String baseImageUrl = System.getProperty("server.home")
            + File.separator
            + ObjectFactory.getServiceProperty("ads.export.base_image_url", "export/images/baseImage.jpg")
               .replace("\\", File.separator)
               .replace("/", File.separator);
         JSONArray tableValues = new JSONArray();
         ADSResourceBundle resourceBundle = I18N.getInstance().getBundle();
         tableValues.put(
            new JSONObject()
               .put(
                  resourceBundle.handleGetObject("ads.export.fromTime").toString(),
                  dateFormat.format(new Date(this.getExportUnixTime("startTime", "startDate")))
               )
         );
         tableValues.put(
            new JSONObject()
               .put(resourceBundle.handleGetObject("ads.export.toTime").toString(), dateFormat.format(new Date(this.getExportUnixTime("endTime", "endDate"))))
         );
         tableValues.put(new JSONObject().put(resourceBundle.handleGetObject("ads.export.genTime").toString(), this.generationTime));
         tableValues.put(new JSONObject().put(resourceBundle.handleGetObject("ads.export.total_no_of_logs").toString(), this.getTotalEntries()));
         indexParams.put("indexImagePath", baseImageUrl);
         indexParams.put("reportName", this.getExportName());
         indexParams.put("tableValues", tableValues);
      }

      return indexParams;
   }

   public abstract List<ExportItem> getExportItems() throws Exception;

   public long getTotalEntries() {
      return this.totalEntries;
   }

   public void setTotalEntries(long totalEntries) {
      this.totalEntries = totalEntries;
   }

   public ITextDesign getDesign() {
      if (this.design == null) {
         this.design = new DefaultITextDesign();
      }

      return this.design;
   }

   public void setDesign(ITextDesign design) {
      this.design = design;
   }

   public boolean completeModuleExport() {
      return false;
   }

   public boolean isPasswordProtected() {
      return this.password != null;
   }

   public void setOutputStream(OutputStream outputStream) {
      this.outputStream = outputStream;
   }

   public OutputStream getOutputStream() {
      return this.outputStream;
   }

   public void setExportcomplete(boolean isExportcomplete) {
      this.isExportcomplete = isExportcomplete;
   }

   public boolean isExportcomplete() {
      return this.isExportcomplete;
   }

   public String getExportModule() {
      return this.exportModule;
   }

   public void setExportModule(String exportModule) {
      this.exportModule = exportModule;
   }

   public long getExportId() {
      return this.exportId;
   }

   public void setExportId(long exportId) {
      this.exportId = exportId;
   }

   public boolean isupdateExportEntries() {
      return this.isupdateExportEntries;
   }

   public void setupdateExportEntries(boolean isupdateExportEntries) {
      this.isupdateExportEntries = isupdateExportEntries;
   }

   public String getType() {
      return this.type;
   }

   public void setIsMultiReportExport(Boolean isMultiReportExport) {
      this.isMultiReportExport = isMultiReportExport;
   }

   public Boolean getIsMultiReportExport() {
      return this.isMultiReportExport;
   }

   public void setType(String type) {
      this.type = type.equalsIgnoreCase("pdf") ? "pdf" : "csv";
   }

   public String getExportName() {
      return this.exportName;
   }

   public void setExportName(String exportName) {
      this.exportName = exportName.replaceAll("[\\[\\]\\\\~#%&*{}/:<>?|\"-'']", "_");
   }

   public long getUserId() {
      return this.userId;
   }

   public void setUserId(long userId) {
      this.userId = userId;
   }

   public long getStartedTime() {
      if (this.startedTime == 0L) {
         this.startedTime = System.currentTimeMillis();
      }

      return this.startedTime;
   }

   public void setStartedTime(long startedTime) {
      this.startedTime = startedTime;
   }

   public String getPassword() {
      return this.password;
   }

   public void setPassword(String password) {
      this.password = password;
   }

   public String getOutFileName() {
      return this.outFileName;
   }

   public void setOutFileName(String outFileName) {
      this.outFileName = outFileName;
   }

   public JSONObject getDateInfo() {
      return this.dateInfo;
   }

   public Long getExportUnixTime(String... timeKeys) throws JSONException {
      Long time = 0L;

      for (int i = 0; timeKeys.length > i; i++) {
         if (this.dateInfo.has(timeKeys[i]) && this.dateInfo.get(timeKeys[i]) instanceof Long) {
            time = this.dateInfo.getLong(timeKeys[i]);
            break;
         }
      }

      return time;
   }

   public void setDateInfo(JSONObject dateInfo) {
      this.dateInfo = dateInfo;
   }

   public void setBackgroundPageColor(Color color) {
      this.page = new Rectangle(PageSize.A4);
      this.page.setBackgroundColor(color);
   }

   public Rectangle getPage() {
      if (this.page == null) {
         this.page = new Rectangle(PageSize.A4);
         this.page.setBackgroundColor(Color.WHITE);
      }

      return this.page;
   }

   public void setSeparateFilesRequired(boolean isSeparateFilesRequired) {
      this.isSeparateFilesRequired = isSeparateFilesRequired;
   }

   public boolean isSeparateFilesRequired() {
      return this.isSeparateFilesRequired;
   }
}
