package com.manageengine.ads.fw.common.reports.consumer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.reports.adapter.ReportsConsumerAdapter;
import com.manageengine.ads.fw.common.reports.util.ReportsFactory;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ReportsConsumer {
   private static final Logger LOGGER = Logger.getLogger(ReportsConsumer.class.getName());
   private static final ReportsConsumerAdapter REPORTS_CONSUMER_ADAPTER;

   public static JSONObject getReportCriteriaFromReportUK(String... reportsUniqueKeys) throws Exception {
      SelectQuery selectQuery = ReportsUtil.getReportsTableSelectQuery(Boolean.FALSE);
      if (reportsUniqueKeys != null && reportsUniqueKeys.length > 0) {
         selectQuery.setCriteria(new Criteria(Column.getColumn("FwReports", "UNIQUE_KEY"), reportsUniqueKeys, 8));
         return getReportCriteriaJSON(selectQuery, "UNIQUE_KEY");
      } else {
         throw new UnsupportedOperationException("Need to pass at least one report unique_key");
      }
   }

   public static JSONObject getReportCriteriaFromReportID(Long... reportIDs) throws Exception {
      SelectQuery selectQuery = ReportsUtil.getReportsTableSelectQuery(Boolean.FALSE);
      if (reportIDs != null && reportIDs.length > 0) {
         selectQuery.setCriteria(new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportIDs, 8));
         return getReportCriteriaJSON(selectQuery, "REPORT_ID");
      } else {
         throw new UnsupportedOperationException("Need to pass at least one report id");
      }
   }

   private static JSONObject getReportCriteriaJSON(SelectQuery selectQuery, String keyColumn) throws Exception {
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "UNIQUE_KEY"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "CRITERIA"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "REPORT_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "CRITERIA_LEVEL"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "GROUP_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "CATEGORY_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_ID"));
      if (REPORTS_CONSUMER_ADAPTER != null) {
         REPORTS_CONSUMER_ADAPTER.modifyReportsQueryToGetCriteria(selectQuery);
      }

      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      return getReportCriteriaJSONFromDO(dataObject, keyColumn);
   }

   public static JSONObject getReportCriteriaJSONFromDO(DataObject dataObject, String keyColumn) throws Exception {
      Iterator<?> reportsTableRows = dataObject.getRows("FwReports");
      JSONObject reportCriteriaJSON = new JSONObject();

      while (reportsTableRows.hasNext()) {
         Row reportsRow = (Row)reportsTableRows.next();
         Object criteria = reportsRow.get("CRITERIA");
         if (REPORTS_CONSUMER_ADAPTER != null) {
            criteria = REPORTS_CONSUMER_ADAPTER.modifyReportCriteria(dataObject, reportsRow, criteria);
         }

         reportCriteriaJSON.put(String.valueOf(reportsRow.get(keyColumn)), criteria);
      }

      return reportCriteriaJSON;
   }

   public static DataObject getReportsDOFromReportUK(Join[] joins, List<Column> columnList, String... reportUniqueKeys) throws Exception {
      SelectQuery selectQuery = ReportsUtil.getReportsTableSelectQuery(Boolean.FALSE);
      if (joins != null) {
         for (Join join : joins) {
            selectQuery.addJoin(join);
         }
      }

      if (columnList != null && !columnList.isEmpty()) {
         selectQuery.addSelectColumns(columnList);
      }

      Column reportUniqueKeyColumn = Column.getColumn("FwReports", "UNIQUE_KEY");
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      selectQuery.addSelectColumn(reportUniqueKeyColumn);
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "CRITERIA"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "REPORT_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "GROUP_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "CATEGORY_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_ID"));
      if (reportUniqueKeys != null && reportUniqueKeys.length > 0) {
         selectQuery.setCriteria(new Criteria(reportUniqueKeyColumn, reportUniqueKeys, 8));
         return DBHandler.getPersistenceObject().get(selectQuery);
      } else {
         throw new UnsupportedOperationException("Need to pass at least one report unique_key");
      }
   }

   public static JSONObject getCriteriaColumnVsReqColumnFromReportsTable(String criteriaColumnName, String requiredColumnName, Object... criteriaColumnValues) throws DataAccessException, IllegalArgumentException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReports"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", criteriaColumnName));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", requiredColumnName));
      if (!criteriaColumnName.equals("REPORT_ID")) {
         selectQuery.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      }

      if (criteriaColumnValues != null && criteriaColumnValues.length > 0) {
         selectQuery.setCriteria(new Criteria(Column.getColumn("FwReports", criteriaColumnName), criteriaColumnValues, 8));
      }

      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      JSONObject resultPair = new JSONObject();
      Iterator<?> reportsTableRows = dataObject.getRows("FwReports");

      while (reportsTableRows.hasNext()) {
         Row reportsRow = (Row)reportsTableRows.next();
         resultPair.put(String.valueOf(reportsRow.get(criteriaColumnName)), reportsRow.get(requiredColumnName));
      }

      return resultPair;
   }

   public static DataObject getMappedFieldsDOForReportIds(Long[] reportIds, List<Column> selectColumnList) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsVsADSFields"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReportsVsADSFields", "REPORT_ID"), reportIds, 8));
      if (selectColumnList != null && !selectColumnList.isEmpty()) {
         selectQuery.addSelectColumns(selectColumnList);
      } else {
         ReportsUtil.selectReportsVsFieldsColumns(selectQuery);
      }

      return DBHandler.getPersistenceObject().get(selectQuery);
   }

   static {
      ReportsConsumerAdapter reportsConsumerAdapter = null;

      try {
         reportsConsumerAdapter = ReportsFactory.getInstance().getReportsConsumerAdapter();
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "Exception while getting reports consumer adapter : ", (Throwable)var5);
      } finally {
         REPORTS_CONSUMER_ADAPTER = reportsConsumerAdapter;
      }
   }
}
