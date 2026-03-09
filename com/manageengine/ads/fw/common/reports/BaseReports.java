package com.manageengine.ads.fw.common.reports;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.reports.util.ComparisonRange;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import java.util.TimeZone;

public class BaseReports {
   private long startTime;
   private long endTime;
   private TimeZone timeZone;
   protected Long reportId;
   protected Long viewTabId;
   protected Long reportTypeId = null;
   protected Long viewTypeId = null;
   protected String reportType = null;
   protected String viewType = null;
   protected String reportName = null;
   protected String displayName = null;
   protected boolean isPredefined = true;
   protected boolean isVisible = true;
   protected Integer criteriaLevel = null;
   protected boolean isRedirectionAllowed = true;
   protected Long limit = null;
   protected String criteria = null;
   protected String indexType = null;
   private boolean isComparisionEnabled;
   private ComparisonRange comparisonRange;
   protected boolean showPercentage = true;

   public BaseReports(Long reportId) throws Exception {
      this.reportId = reportId;
      this.init();
   }

   public BaseReports(Long reportId, String viewType) throws Exception {
      this.reportId = reportId;
      this.viewType = viewType;
      this.init();
   }

   public BaseReports(Long reportId, Long viewTabId) throws Exception {
      this.reportId = reportId;
      this.viewTabId = viewTabId;
      this.init();
   }

   private void init() throws Exception {
      SelectQuery reportsSelectQuery = ReportsUtil.getReportsTableSelectQuery(false);
      ReportsUtil.selectReportsColumns(reportsSelectQuery);
      ReportsUtil.selectReportsTypesColumns(reportsSelectQuery);
      reportsSelectQuery.setCriteria(new Criteria(Column.getColumn("FwReports", "REPORT_ID"), this.reportId, 0));
      DataObject dobj = DBHandler.getPersistenceLiteObject().get(reportsSelectQuery);
      Row row = dobj.getFirstRow("FwReports");
      this.reportName = (String)row.get("REPORT_NAME");
      this.displayName = (String)row.get("DISPLAY_NAME");
      if (this.displayName == null) {
         this.displayName = this.reportName;
      }

      this.indexType = (String)row.get("INDEX_TYPE");
      this.criteria = (String)row.get("CRITERIA");
      this.criteriaLevel = (Integer)row.get("CRITERIA_LEVEL");
      this.isVisible = (Boolean)row.get("IS_VISIBLE");
      this.isPredefined = (Boolean)row.get("IS_PREDEFINED");
      this.isRedirectionAllowed = (Boolean)row.get("IS_REDIRECTION_ALLOWED");
      this.isComparisionEnabled = row.getColumns().contains("IS_COMPARISON_ENABLED") && (Boolean)row.get("IS_COMPARISON_ENABLED");
      if (this.isComparisionEnabled) {
         this.comparisonRange = ComparisonRange.getComparisonRange(
            (Integer)(row.getColumns().contains("COMPARISON_RANGE") ? row.get("COMPARISON_RANGE") : ComparisonRange.AUTO)
         );
      }

      this.reportTypeId = (Long)row.get("REPORT_TYPE_ID");
      Row reportTypeRow = dobj.getFirstRow("FwReportsTypes");
      this.reportType = (String)reportTypeRow.get("REPORT_TYPE");
      if (this.viewTabId != null) {
         SelectQuery viewsSelectQuery = new SelectQueryImpl(Table.getTable("FwReportsViews"));
         viewsSelectQuery.addSortColumn(new SortColumn(Column.getColumn("FwReportsViews", "PRIORITY"), true));
         Criteria crit = new Criteria(Column.getColumn("FwReportsViews", "REPORT_ID"), this.reportId, 0);
         crit = crit.and(new Criteria(Column.getColumn("FwReportsViews", "IS_ENABLED"), Boolean.TRUE, 0));
         crit = crit.and(new Criteria(Column.getColumn("FwReportsViews", "VIEW_ID"), this.viewTabId, 0));
         viewsSelectQuery.setCriteria(crit);
         viewsSelectQuery.addJoin(new Join("FwReportsViews", "FwReportsViewsTypes", new String[]{"VIEW_TYPE_ID"}, new String[]{"VIEW_TYPE_ID"}, 2));
         ReportsUtil.selectReportsViewsColumns(viewsSelectQuery);
         ReportsUtil.selectReportsViewsTypesColumns(viewsSelectQuery);
         DataObject viewDO = DBHandler.getPersistenceLiteObject().get(viewsSelectQuery);
         if (!viewDO.isEmpty()) {
            Row viewsRow = viewDO.getFirstRow("FwReportsViews");
            this.limit = (Long)viewsRow.get("LIMIT");
            this.showPercentage = (Boolean)viewsRow.get("SHOW_PERCENTAGE");
            Row viewTypesRow = viewDO.getFirstRow("FwReportsViewsTypes");
            this.viewTypeId = (Long)viewTypesRow.get("VIEW_TYPE_ID");
            this.viewType = (String)viewTypesRow.get("VIEW_TYPE");
         }
      }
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

   public Long getTimeInterval() {
      return this.endTime - this.startTime;
   }

   public TimeZone getTimeZone() {
      return this.timeZone;
   }

   public void setTimeZone(TimeZone timeZone) {
      this.timeZone = timeZone;
   }

   public Integer getCriteriaLevel() {
      return this.criteriaLevel;
   }

   public void setCriteriaLevel(Integer criteriaLevel) {
      this.criteriaLevel = criteriaLevel;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public String getReportName() {
      return this.reportName;
   }

   public Long getReportTypeId() {
      return this.reportTypeId;
   }

   public Long getViewTypeId() {
      return this.viewTypeId;
   }

   public String getReportType() {
      return this.reportType;
   }

   public String getViewType() {
      return this.viewType;
   }

   public String getCriteria() {
      return this.criteria;
   }

   public boolean isPredefined() {
      return this.isPredefined;
   }

   public boolean isVisible() {
      return this.isVisible;
   }

   public Long getReportId() {
      return this.reportId;
   }

   public Long getViewTabId() {
      return this.viewTabId;
   }

   public void setRedirectionAllowed(boolean redirectionAllowed) {
      this.isRedirectionAllowed = redirectionAllowed;
   }

   public boolean isRedirectionAllowed() {
      return this.isRedirectionAllowed;
   }

   public Long getLimit() {
      return this.limit;
   }

   public boolean isComparisionEnabled() {
      return this.isComparisionEnabled;
   }

   public void setComparisionEnabled(boolean comparisionEnabled) {
      this.isComparisionEnabled = comparisionEnabled;
   }

   public ComparisonRange getComparisonRange() {
      return this.comparisonRange;
   }

   public void setComparisonRange(ComparisonRange comparisonRange) {
      this.comparisonRange = comparisonRange;
   }

   public boolean showPercentage() {
      return this.showPercentage;
   }

   public void setShowPercentage(boolean showPercentage) {
      this.showPercentage = showPercentage;
   }

   public String getIndexType() {
      return this.indexType;
   }
}
