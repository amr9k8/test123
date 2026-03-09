package com.manageengine.ads.fw.common.reports;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.reports.util.FieldsUtil;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import com.manageengine.ads.fw.common.reports.util.ViewsUtil;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureHandler;
import com.manageengine.ads.fw.common.util.SingleKeyMultiValHolder;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

public class Reports extends BaseReports {
   protected JSONObject jsonCriteria;
   private int startIndex = 0;
   private int endIndex = 0;
   private boolean isAggregation = false;
   private int aggregationLimit;
   private Long userId;
   private long exportID;
   private List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> columnFields = null;
   protected List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> rowFields = null;
   protected List<? extends ReportsFieldInfo> dataFields = null;
   protected List<Long> multiReportIds = null;
   protected List<String> multiReportDisplayNames = null;
   protected JSONObject adsUITableStructure = null;
   protected JSONObject adsUITableDetails = null;

   public Reports(Long reportId) throws Exception {
      super(reportId);
      this.init();
   }

   public Reports(Long reportId, Long viewTabId) throws Exception {
      super(reportId, viewTabId);
      this.init();
   }

   public Reports(Long reportId, String viewType) throws Exception {
      super(reportId, viewType);
      this.init();
   }

   private void init() throws Exception {
      try {
         this.jsonCriteria = new JSONObject(this.criteria != null ? this.criteria : "");
      } catch (JSONException var3) {
         this.jsonCriteria = new JSONObject();
      }

      if (this.viewType != null) {
         String e = this.viewType;
         switch (e) {
            case "MATRIX":
               this.matrixView();
               break;
            case "SUMMARY":
               this.summaryView();
               break;
            case "TOPLEAST":
               this.topLeastView();
               break;
            default:
               this.customView();
         }
      } else {
         String var4 = this.reportType;
         switch (var4) {
            case "normal":
               this.normalReport();
               break;
            case "summary":
               this.summaryReport();
               break;
            case "multi":
               this.multiReport();
               break;
            case "adstable":
               this.adsTableReport();
               break;
            case "matrix":
               this.matrixReport();
               break;
            default:
               this.customReport();
         }
      }
   }

   public JSONObject getJsonCriteria() {
      return this.jsonCriteria;
   }

   public int getStartIndex() {
      return this.startIndex;
   }

   public void setStartIndex(int startIndex) {
      this.startIndex = startIndex;
   }

   public int getEndIndex() {
      return this.endIndex;
   }

   public void setEndIndex(int endIndex) {
      this.endIndex = endIndex;
   }

   public boolean isAggregation() {
      return this.isAggregation;
   }

   public void setAggregation(boolean aggregation) {
      this.isAggregation = aggregation;
   }

   public int getAggregationLimit() {
      return this.aggregationLimit;
   }

   public void setAggregationLimit(int aggregationLimit) {
      this.aggregationLimit = aggregationLimit;
   }

   public List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> getColumnFields() {
      return this.columnFields;
   }

   public void setColumnFields(List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> columnFields) {
      this.columnFields = columnFields;
   }

   public List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> getRowFields() {
      return this.rowFields;
   }

   public void setRowFields(List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> rowFields) {
      this.rowFields = rowFields;
   }

   public String[] getRowFieldsAsString() {
      String[] fields = new String[this.rowFields.size()];

      for (int i = 0; i < this.rowFields.size(); i++) {
         ReportsFieldInfo fieldInfo = this.rowFields.get(i).getKey();
         fields[i] = fieldInfo.getFieldKey();
      }

      return fields;
   }

   public String[] getDataFieldsAsString() {
      String[] fields = new String[this.dataFields.size()];

      for (int i = 0; i < this.dataFields.size(); i++) {
         ReportsFieldInfo fieldInfo = this.dataFields.get(i);
         fields[i] = fieldInfo.getFieldKey();
      }

      return fields;
   }

   public List<Long> getMultiReportIds() {
      return this.multiReportIds;
   }

   public List<String> getMultiReportDisplayNames() {
      return this.multiReportDisplayNames;
   }

   public void setDataFields(List<? extends ReportsFieldInfo> dataFields) {
      this.dataFields = dataFields;
   }

   public List<? extends ReportsFieldInfo> getDataFields() {
      return this.dataFields;
   }

   protected void normalReport() throws Exception {
      this.rowFields = FieldsUtil.getTableFields(this.reportId);
   }

   protected void matrixReport() throws Exception {
      this.isAggregation = true;
      JSONObject viewTab = ViewsUtil.getViewTabs(this.reportId).getJSONObject(0);
      this.viewTabId = viewTab.getLong("ID");
      this.limit = viewTab.has("LIMIT") ? viewTab.getLong("LIMIT") : null;
      this.viewType = (String)ViewsUtil.getViewTypeDetails(this.viewTabId, "VIEW_TYPE");
      this.rowFields = FieldsUtil.getRowFields(this.viewTabId);
      this.columnFields = FieldsUtil.getColumnFields(this.viewTabId);
   }

   protected void summaryReport() throws Exception {
      this.isAggregation = true;
      JSONObject viewTab = ViewsUtil.getViewTabs(this.reportId).getJSONObject(0);
      this.viewTabId = viewTab.getLong("ID");
      this.limit = viewTab.has("LIMIT") ? viewTab.getLong("LIMIT") : null;
      this.showPercentage = viewTab.getBoolean("SHOW_PERCENTAGE");
      this.viewType = (String)ViewsUtil.getViewTypeDetails(this.viewTabId, "VIEW_TYPE");
      this.rowFields = FieldsUtil.getRowFields(this.viewTabId);
      this.dataFields = FieldsUtil.getDataFields(this.viewTabId);
   }

   protected void multiReport() throws Exception {
      DataObject dobj = DBHandler.getPersistenceObject()
         .get("FwMultiReportMapping", new Criteria(Column.getColumn("FwMultiReportMapping", "REPORT_ID"), this.reportId, 0));
      dobj.sortRows("FwMultiReportMapping", new SortColumn[]{new SortColumn("FwMultiReportMapping", "PRIORITY", true)});
      Iterator<?> it = dobj.getRows("FwMultiReportMapping");
      this.multiReportIds = new ArrayList<>();
      this.multiReportDisplayNames = new ArrayList<>();

      while (it.hasNext()) {
         Row row = (Row)it.next();
         this.multiReportIds.add((Long)row.get("REFERENCE_REPORT_ID"));
         this.multiReportDisplayNames.add((String)row.get("DISPLAY_NAME"));
      }
   }

   protected void adsTableReport() throws Exception {
      this.adsUITableDetails = ReportsUtil.getADSUITableDetails(this.reportId);
      if (this.adsUITableDetails != null) {
         String adsTableName = this.adsUITableDetails.getString("NAME");
         TableUniqueIdentifier uniqueIdentifier = new TableUniqueIdentifier(adsTableName);
         this.adsUITableStructure = ClientTableStructureHandler.getTableStructure(uniqueIdentifier);
      }
   }

   protected void customReport() throws Exception {
   }

   protected void matrixView() throws Exception {
      this.isAggregation = true;
      this.rowFields = FieldsUtil.getRowFields(this.viewTabId);
      this.columnFields = FieldsUtil.getColumnFields(this.viewTabId);
   }

   protected void summaryView() throws Exception {
      this.isAggregation = true;
      this.rowFields = FieldsUtil.getRowFields(this.viewTabId);
      this.dataFields = FieldsUtil.getDataFields(this.viewTabId);
   }

   protected void topLeastView() throws Exception {
      this.isAggregation = true;
   }

   protected void customView() throws Exception {
      this.isAggregation = true;
   }

   public void setUserID(Long userID) {
      this.userId = userID;
   }

   public Long getUserID() {
      return this.userId;
   }
}
