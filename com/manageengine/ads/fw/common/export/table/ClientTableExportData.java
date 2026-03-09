package com.manageengine.ads.fw.common.export.table;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.export.ExportData;
import com.manageengine.ads.fw.common.export.itext.ExportDataList;
import com.manageengine.ads.fw.common.export.itext.ExportItem;
import com.manageengine.ads.fw.common.export.itext.datasource.DataSource;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.TimeZone;
import java.util.AbstractMap.SimpleEntry;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public abstract class ClientTableExportData extends ExportData implements ExportDataList {
   private static final Logger LOGGER = Logger.getLogger(ClientTableExportData.class.getName());
   private Long startTime;
   private Long endTime;
   private JSONObject exportDetails;
   private TimeZone timeZone;
   private String dateFormat;
   private Locale locale;
   protected int offset;
   protected boolean isScheduled = false;
   protected List<ExportItem> exportItems = new ArrayList<>();
   protected List<Entry<String, String>> structure;
   public ClientTableDataAdapter tableDataAdapter;

   public List<Entry<String, String>> formatStructure(JSONArray arr) throws JSONException {
      List<Entry<String, String>> structure = new LinkedList<>();

      for (int i = 0; i < arr.length(); i++) {
         JSONObject obj = arr.getJSONObject(i);
         if (obj.getBoolean("IS_EXPORTABLE")) {
            structure.add(new SimpleEntry<>(obj.getString("COLUMN_TABLENAME") + "_" + obj.getString("COLUMNNAME"), obj.getString("DISPLAY_NAME")));
         }
      }

      return structure;
   }

   public void preInit(Long exportId, JSONObject exportDetails) {
      this.locale = new Locale("en", "US");
      this.dateFormat = "yyyy/MM/dd HH:mm:ss";

      try {
         this.locale = I18N.getInstance().getBundle(exportDetails.getLong("USER_ID")).getLocale();
         this.dateFormat = PersonalizeUtil.getDateTimeFormat(exportDetails.optLong("USER_ID"), this.getLocale()).getString("TIME_FORMAT");
      } catch (Exception var4) {
         LOGGER.info("Could not get Locale");
      }
   }

   @Override
   public void init(Long exportId, JSONObject exportDetails) throws Exception {
      this.offset = 1;
      this.startTime = 0L;
      this.endTime = 0L;
      this.structure = null;
      this.tableDataAdapter = null;
      this.setExportId(exportId);
      this.preInit(exportId, exportDetails);
      this.setExportDetails(exportDetails);
      this.setScheduled(exportDetails.optBoolean("IS_SCHEDULED", false));

      try {
         BaseClientTableRequestHandler tableRequestHandler = new BaseClientTableRequestHandler(exportDetails, this.locale);
         TableUniqueIdentifier tableIdentifier = tableRequestHandler.getTableIdentifier();
         this.structure = this.formatStructure(ClientTableStructureHandler.getColumnDefinition(tableIdentifier));
         exportDetails.putOpt("STRUCTURE", this.structure);
      } catch (BaseStatusCode var5) {
         LOGGER.info("Cannot initialize TableExportData");
      }

      if (exportDetails.get("DATE") instanceof JSONObject) {
         this.setDateInfo(exportDetails.getJSONObject("DATE"));
      } else {
         this.setDateInfo(new JSONObject(exportDetails.optString("DATE")));
      }

      this.setInterval();
      String tZone = exportDetails.optString("TIME_ZONE");
      if (!tZone.isEmpty()) {
         this.setTimeZone(TimeZone.getTimeZone(tZone));
      } else {
         this.setTimeZone(TimeZone.getDefault());
      }

      this.setType(exportDetails.optString("EXPORT_TYPE", "pdf").toLowerCase());
      this.initializeDataAdapter();
      this.setExportItems();
      super.init(exportId, exportDetails);
   }

   private void setExportItems() {
      try {
         DataSource dataSource = (DataSource)ObjectFactory.getInstance().getImpl("EXPORT_DATA_SOURCE_IMPL_CLASS", true);
         dataSource.init(0, this.getExportId(), this);
         ExportItem exportItem = new ExportItem();
         exportItem.setDataSource(dataSource);
         exportItem.setTitle(this.getTitle());
         exportItem.setType("ITEM_TABLE");
         exportItem.setParams(this.getExportHeaders());
         this.exportItems.add(exportItem);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while setting export items", (Throwable)var3);
      }
   }

   protected void initializeDataAdapter() {
      try {
         BaseClientTableRequestHandler tableRequestHandler = this.loadRequestHandler(this.getExportDetails(), this.locale);
         this.tableDataAdapter = this.loadAdapter(null, tableRequestHandler);
         this.selectColumnsForTable(null, tableRequestHandler, this.tableDataAdapter);
         this.addSortColumnsForTable(null, tableRequestHandler, this.tableDataAdapter);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         this.addCriteriaForTable(null, tableRequestHandler, this.tableDataAdapter, responseBuilder);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while initializing Data Adapters", (Throwable)var3);
      }
   }

   @Override
   public List<ExportItem> getExportItems() {
      return this.exportItems;
   }

   public JSONObject getExportHeaders() throws Exception {
      JSONObject params = new JSONObject();
      JSONObject headers = new JSONObject();

      for (int i = 0; i < this.structure.size(); i++) {
         headers.put(String.valueOf(i + 1), this.structure.get(i).getValue());
      }

      params.put("headers", headers);
      if (this.structure.size() <= 6 && !this.structure.contains("MESSAGE")) {
         params.put("tableType", "linear");
      } else {
         params.put("tableType", "bilinear");
      }

      return params;
   }

   @Override
   public JSONObject getIndexParams() throws Exception {
      JSONObject jsonObject = new JSONObject();
      if ("pdf".equalsIgnoreCase(this.getType())) {
         SimpleDateFormat dateFormatter = TimeUtil.getLocaleDateFormatter(this.getDateFormat(), this.getLocale());
         jsonObject = this.getMainPageParams(
            this.getExportName(),
            dateFormatter.format(new Date(this.startTime)),
            dateFormatter.format(new Date(this.endTime)),
            dateFormatter.format(new Date(System.currentTimeMillis()))
         );
      }

      return jsonObject;
   }

   public JSONObject getMainPageParams(String exportName, String startTime, String endTime, String genTime) throws Exception {
      JSONObject indexParams = new JSONObject();
      String baseImageUrl = System.getProperty("server.home")
         + File.separator
         + ObjectFactory.getServiceProperty("ads.export.base_image_url", "export/images/baseImage.jpg")
            .replace("\\", File.separator)
            .replace("/", File.separator);
      JSONArray tableValues = new JSONArray();
      ResourceBundle bundle = I18N.getInstance().getBundle(this.locale);
      tableValues.put(new JSONObject().put(bundle.getString("ads.export.fromTime"), startTime));
      tableValues.put(new JSONObject().put(bundle.getString("ads.export.toTime"), endTime));
      tableValues.put(new JSONObject().put(bundle.getString("ads.export.genTime"), genTime));
      indexParams.put("indexImagePath", baseImageUrl);
      indexParams.put("reportName", exportName);
      indexParams.put("tableValues", tableValues);
      return indexParams;
   }

   public void setInterval() {
      try {
         this.setStartTime(this.getDateInfo().optLong("startDate"));
         this.setEndTime(this.getDateInfo().getLong("endDate"));
      } catch (JSONException var2) {
         LOGGER.log(Level.SEVERE, "Exception while setting interval", (Throwable)var2);
      }
   }

   public boolean isScheduled() {
      return this.isScheduled;
   }

   public void setScheduled(boolean scheduled) {
      this.isScheduled = scheduled;
   }

   @Override
   public JSONObject getExportParams() {
      return null;
   }

   @Override
   public void setExportParams(JSONObject jsonObject) {
   }

   @Override
   public long getTotalCount() {
      return 0L;
   }

   @Override
   public void setTotalCount(long i) {
   }

   public int getOffset() {
      return this.offset;
   }

   public void setOffset(int offset) {
      this.offset = offset;
   }

   public Long getStartTime() {
      return this.startTime;
   }

   public void setStartTime(Long startTime) {
      this.startTime = startTime;
   }

   public Long getEndTime() {
      return this.endTime;
   }

   public void setEndTime(Long endTime) {
      this.endTime = endTime;
   }

   protected JSONObject getExportDetails() {
      return this.exportDetails;
   }

   public void setExportDetails(JSONObject exportDetails) {
      this.exportDetails = exportDetails;
   }

   public TimeZone getTimeZone() {
      return this.timeZone;
   }

   public void setTimeZone(TimeZone timeZone) {
      this.timeZone = timeZone;
   }

   public String getDateFormat() {
      return this.dateFormat;
   }

   public void setDateFormat(String dateFormat) {
      this.dateFormat = dateFormat;
   }

   public Locale getLocale() {
      return this.locale;
   }

   public void setLocale(Locale locale) {
      this.locale = locale;
   }

   public String getTitle() {
      return this.getExportName();
   }

   public abstract BaseClientTableRequestHandler loadRequestHandler(JSONObject var1, Locale var2) throws BaseStatusCode;

   public abstract ClientTableDataAdapter loadAdapter(ClientRequestHandler var1, BaseClientTableRequestHandler var2) throws BaseStatusCode;

   public abstract void selectColumnsForTable(ClientRequestHandler var1, BaseClientTableRequestHandler var2, ClientTableDataAdapter var3) throws BaseStatusCode, JSONException;

   public void addSortColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
   }

   public void addCriteriaForTable(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) throws JSONException, BaseStatusCode {
   }
}
