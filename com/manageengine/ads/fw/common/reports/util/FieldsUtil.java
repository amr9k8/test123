package com.manageengine.ads.fw.common.reports.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.reports.ReportValueInfo;
import com.manageengine.ads.fw.common.reports.ReportsFieldInfo;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.SingleKeyMultiValHolder;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class FieldsUtil {
   private static ReportsFieldInfo reportsFieldInfo;
   private static ReportValueInfo reportsValueInfo;
   private static boolean isUserFields;

   public static ReportsFieldInfo getReportsFieldInfoClass() {
      return reportsFieldInfo;
   }

   public static ReportValueInfo getReportsValueInfoClass() {
      return reportsValueInfo;
   }

   public static List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> getRowFields(Long viewTabId) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsViewsRows"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsRows", "*"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsRowValues", "ROW_VALUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsRowValues", "ROW_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsRowValues", "FIELD_VALUE"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsRowValues", "DISPLAY_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsRowValues", "COLOR_STYLE"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsRowValues", "ICON_STYLE"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsRowValues", "PRIORITY"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsRowValues", "REDIRECTING_REPORT"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "FIELD_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "DISPLAY_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "IS_PREDEFINED"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "FIELD_TYPE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "RUN_TIME_TYPE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsFieldConfig", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFieldTypes", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFieldRunTimeTypes", "*"));
      selectQuery.addJoin(new Join("FwReportsViewsRows", "ADSFields", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 2));
      selectQuery.addJoin(new Join("FwReportsViewsRows", "FwReportsViewsRowValues", new String[]{"ROW_ID"}, new String[]{"ROW_ID"}, 1));
      selectQuery.addJoin(new Join("FwReportsViewsRows", "FwReportsFieldConfig", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      selectQuery.addJoin(new Join("ADSFields", "ADSFieldTypes", new String[]{"FIELD_TYPE_ID"}, new String[]{"FIELD_TYPE_ID"}, 1));
      selectQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1));
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReportsViewsRows", "VIEW_ID"), viewTabId, 0));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("FwReportsViewsRows", "PRIORITY"), true));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("FwReportsViewsRowValues", "PRIORITY"), true));
      DataObject dobj = DBHandler.getPersistenceObject().get(selectQuery);
      List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> rowFields = new ArrayList<>();
      Iterator<?> it = dobj.getRows("FwReportsViewsRows");

      while (it.hasNext()) {
         Row row = (Row)it.next();
         SingleKeyMultiValHolder<ReportsFieldInfo, ReportsFieldInfo> rowField = new SingleKeyMultiValHolder<>();
         ReportsFieldInfo fieldInfo = (ReportsFieldInfo)reportsFieldInfo.getClass().newInstance();
         setADSFieldDetails(fieldInfo, dobj, row);
         fieldInfo.setSortType(row.getColumns().contains("SORT_BY") ? (String)row.get("SORT_BY") : null);
         fieldInfo.setSize(row.getColumns().contains("SIZE") ? (Integer)row.get("SIZE") : -1);
         if (row.get("DISPLAY_NAME") != null) {
            fieldInfo.setDisplayName((String)row.get("DISPLAY_NAME"));
         }

         setReportsFieldConfigDetails(fieldInfo, dobj);
         rowField.setKey(fieldInfo);
         if (dobj.size("FwReportsViewsRowValues") > 0) {
            Iterator<?> itr = dobj.getRows("FwReportsViewsRowValues", row);
            Object[] redirectingReport = DBUtil.getValuesFromDO(dobj, "FwReportsViewsRowValues", "REDIRECTING_REPORT");
            Long[] reportIds = null;
            if (redirectingReport.length != 0) {
               reportIds = ReportsUtil.getReportIds(redirectingReport);
            }

            for (int i = 0; itr.hasNext(); i++) {
               Row rowValue = (Row)itr.next();
               ReportsFieldInfo rowValueInfo = (ReportsFieldInfo)reportsFieldInfo.getClass().newInstance();
               rowValueInfo.setFieldKey((String)rowValue.get("FIELD_VALUE"));
               rowValueInfo.setDisplayName((String)rowValue.get("DISPLAY_NAME"));
               rowValueInfo.setIconStyle(rowValue.getColumns().contains("ICON_STYLE") ? (String)rowValue.get("ICON_STYLE") : null);
               rowValueInfo.setColorStyle(rowValue.getColumns().contains("COLOR_STYLE") ? (String)rowValue.get("COLOR_STYLE") : null);
               if (reportIds != null) {
                  rowValueInfo.setRedirectingReportID(reportIds[i]);
               }

               rowField.addValue(rowValueInfo);
            }
         }

         rowFields.add(rowField);
      }

      return rowFields;
   }

   public static void setADSFieldDetails(ReportsFieldInfo fieldInfo, DataObject dObj, Row reportsViewsRows) throws DataAccessException {
      Row adsFieldRow = dObj.getRow("ADSFields", reportsViewsRows);
      Row adsFieldTypesRow = dObj.getRow("ADSFieldTypes", adsFieldRow);
      Row adsFieldRunTimeTypesRow = dObj.getRow("ADSFieldRunTimeTypes", adsFieldRow);
      fieldInfo.setFieldId((Long)adsFieldRow.get("FIELD_ID"));
      fieldInfo.setFieldKey((String)adsFieldRow.get("NAME"));
      fieldInfo.setDisplayName((String)adsFieldRow.get("DISPLAY_NAME"));
      fieldInfo.setPredefined((Boolean)adsFieldRow.get("IS_PREDEFINED"));
      fieldInfo.setFieldTypeClientID((Integer)adsFieldTypesRow.get("FIELD_TYPE_CLIENT_ID"));
      fieldInfo.setRunTimeTypeClientID((Integer)adsFieldRunTimeTypesRow.get("RUN_TIME_TYPE_CLIENT_ID"));
   }

   public static void setReportsFieldConfigDetails(ReportsFieldInfo fieldInfo, DataObject dObj) throws DataAccessException {
      if (dObj.containsTable("FwReportsFieldConfig")) {
         Row fieldConfigRow = dObj.getRow("FwReportsFieldConfig", new Criteria(Column.getColumn("FwReportsFieldConfig", "FIELD_ID"), fieldInfo.getFieldId(), 0));
         if (fieldConfigRow != null) {
            fieldInfo.setClickable((Boolean)fieldConfigRow.get("IS_CLICKABLE"));
            fieldInfo.setAggregatable((Boolean)fieldConfigRow.get("IS_AGGREGATABLE"));
            fieldInfo.setSortable((Boolean)fieldConfigRow.get("IS_SORTABLE"));
            fieldInfo.setFilterable((Boolean)fieldConfigRow.get("IS_FILTERABLE"));
         }
      }
   }

   public static List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> getColumnFields(Long viewTabId) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsViewsColumns"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsColumns", "*"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsColumnValues", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "FIELD_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "IS_PREDEFINED"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "FIELD_TYPE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "RUN_TIME_TYPE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsFieldConfig", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFieldTypes", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFieldRunTimeTypes", "*"));
      selectQuery.addJoin(new Join("FwReportsViewsColumns", "ADSFields", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 2));
      selectQuery.addJoin(new Join("FwReportsViewsColumns", "FwReportsViewsColumnValues", new String[]{"COLUMN_ID"}, new String[]{"COLUMN_ID"}, 1));
      selectQuery.addJoin(new Join("FwReportsViewsColumns", "FwReportsFieldConfig", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      selectQuery.addJoin(new Join("ADSFields", "ADSFieldTypes", new String[]{"FIELD_TYPE_ID"}, new String[]{"FIELD_TYPE_ID"}, 1));
      selectQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1));
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReportsViewsColumns", "VIEW_ID"), viewTabId, 0));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("FwReportsViewsColumns", "PRIORITY"), true));
      DataObject dobj = DBHandler.getPersistenceObject().get(selectQuery);
      List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> columnFields = new ArrayList<>();
      if (!dobj.isEmpty()) {
         Iterator<?> itr = dobj.getRows("FwReportsViewsColumns");

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            SingleKeyMultiValHolder<ReportsFieldInfo, ReportsFieldInfo> columnField = new SingleKeyMultiValHolder<>();
            ReportsFieldInfo fieldInfo = (ReportsFieldInfo)reportsFieldInfo.getClass().newInstance();
            setADSFieldDetails(fieldInfo, dobj, row);
            fieldInfo.setSortType(row.getColumns().contains("SORT_BY") ? (String)row.get("SORT_BY") : null);
            fieldInfo.setSize(row.getColumns().contains("SIZE") ? (Integer)row.get("SIZE") : -1);
            setReportsFieldConfigDetails(fieldInfo, dobj);
            columnField.setKey(fieldInfo);
            if (dobj.size("FwReportsViewsColumnValues") > 0) {
               Iterator<?> it = dobj.getRows("FwReportsViewsColumnValues");

               while (it.hasNext()) {
                  row = (Row)it.next();
                  ReportsFieldInfo columnValueInfo = (ReportsFieldInfo)reportsFieldInfo.getClass().newInstance();
                  columnValueInfo.setFieldKey((String)row.get("COLUMN_VALUE_NAME"));
                  columnValueInfo.setDisplayName((String)row.get("DISPLAY_NAME"));
                  columnValueInfo.setColorCode((String)row.get("COLOR_CODE"));
                  if (row.getColumns().contains("DISPLAY_NAME")) {
                     columnValueInfo.setDisplayName((String)row.get("DISPLAY_NAME"));
                  }

                  columnField.addValue(columnValueInfo);
               }
            }

            columnFields.add(columnField);
         }
      }

      return columnFields;
   }

   public static List<? extends ReportsFieldInfo> getDataFields(Long viewTabId) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsViewsData"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsData", "DATA_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsData", "FIELD_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsData", "VIEW_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsData", "PRIORITY"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsData", "TYPE"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsViewsData", "DISPLAY_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "FIELD_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "FIELD_TYPE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "IS_PREDEFINED"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "RUN_TIME_TYPE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFieldRunTimeTypes", "RUN_TIME_TYPE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFieldRunTimeTypes", "RUN_TIME_TYPE_CLIENT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFieldTypes", "FIELD_TYPE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFieldTypes", "FIELD_TYPE_CLIENT_ID"));
      selectQuery.addJoin(new Join("FwReportsViewsData", "ADSFields", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 2));
      selectQuery.addJoin(new Join("FwReportsViewsData", "FwReportsFieldConfig", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      selectQuery.addJoin(new Join("ADSFields", "ADSFieldTypes", new String[]{"FIELD_TYPE_ID"}, new String[]{"FIELD_TYPE_ID"}, 2));
      selectQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1));
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReportsViewsData", "VIEW_ID"), viewTabId, 0));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("FwReportsViewsData", "PRIORITY"), true));
      DataObject dobj = DBHandler.getPersistenceObject().get(selectQuery);
      List<ReportsFieldInfo> rowFields = new ArrayList<>();
      Iterator<?> it = dobj.getRows("ADSFields");

      while (it.hasNext()) {
         Row row = (Row)it.next();
         Row AdsFieldTypeRow = dobj.getRow("ADSFieldTypes", row);
         Row adsFieldRunTimeTypesRow = dobj.getRow("ADSFieldRunTimeTypes", row);
         Row reportsViewsDataRow = dobj.getRow("FwReportsViewsData", row);
         ReportsFieldInfo fieldInfo = (ReportsFieldInfo)reportsFieldInfo.getClass().newInstance();
         fieldInfo.setFieldKey((String)row.get("NAME"));
         fieldInfo.setAggregationType(reportsViewsDataRow.get("TYPE").toString());
         fieldInfo.setDisplayName(reportsViewsDataRow.get("DISPLAY_NAME").toString());
         fieldInfo.setPredefined((Boolean)row.get("IS_PREDEFINED"));
         fieldInfo.setFieldTypeClientID((Integer)AdsFieldTypeRow.get("FIELD_TYPE_CLIENT_ID"));
         fieldInfo.setRunTimeTypeClientID((Integer)adsFieldRunTimeTypesRow.get("RUN_TIME_TYPE_CLIENT_ID"));
         setReportsFieldConfigDetails(fieldInfo, dobj);
         rowFields.add(fieldInfo);
      }

      return rowFields;
   }

   public static List<? extends ReportsFieldInfo> getDataFieldsWithDataRep(Long viewTabId) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsViewsData"));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.addJoin(new Join("FwReportsViewsData", "ADSFields", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 2));
      selectQuery.addJoin(new Join("FwReportsViewsData", "FwReportsViewsDataRep", new String[]{"DATA_ID"}, new String[]{"DATA_ID"}, 1));
      selectQuery.addJoin(new Join("FwReportsViewsData", "FwReportsFieldConfig", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      selectQuery.addJoin(new Join("ADSFields", "ADSFieldTypes", new String[]{"FIELD_TYPE_ID"}, new String[]{"FIELD_TYPE_ID"}, 1));
      selectQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1));
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReportsViewsData", "VIEW_ID"), viewTabId, 0));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("FwReportsViewsData", "PRIORITY"), true));
      DataObject dobj = DBHandler.getPersistenceObject().get(selectQuery);
      List<ReportsFieldInfo> dataFields = new ArrayList<>();
      if (dobj != null && !dobj.isEmpty()) {
         Iterator<?> it = dobj.getRows("ADSFields");

         while (it.hasNext()) {
            Row adsFieldRow = (Row)it.next();
            Row reportsViewsDataRow = dobj.getRow("FwReportsViewsData", adsFieldRow);
            ReportsFieldInfo fieldInfo = (ReportsFieldInfo)reportsFieldInfo.getClass().newInstance();
            setADSFieldDetails(fieldInfo, dobj, adsFieldRow);
            fieldInfo.setAggregationType(reportsViewsDataRow.get("TYPE").toString());
            fieldInfo.setDisplayName(reportsViewsDataRow.get("DISPLAY_NAME").toString());
            if (dobj.size("FwReportsViewsDataRep") > 0) {
               Iterator<?> itr = dobj.getRows("FwReportsViewsDataRep", reportsViewsDataRow);
               ArrayList<ReportValueInfo> dataFieldRepValues = new ArrayList<>();

               while (itr.hasNext()) {
                  Row row = (Row)itr.next();
                  ReportValueInfo valueInfo = (ReportValueInfo)reportsValueInfo.getClass().newInstance();
                  valueInfo.setFieldValue((String)row.get("FIELD_VALUE"));
                  valueInfo.setDisplayName((String)row.get("DISPLAY_NAME"));
                  valueInfo.setImagePath((String)row.get("IMAGE"));
                  valueInfo.setConditonType((String)row.get("CONDITION_TYPE"));
                  dataFieldRepValues.add(valueInfo);
               }

               fieldInfo.setReportViewDataRep(dataFieldRepValues);
            }

            setReportsFieldConfigDetails(fieldInfo, dobj);
            dataFields.add(fieldInfo);
         }
      }

      return dataFields;
   }

   public static List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> getTableFields(Long reportId) throws Exception {
      boolean isUserBasedColumnSet = false;
      DataObject userFieldsDObj = null;
      Criteria userFieldCrit = null;
      if (isUserFields) {
         SelectQuery userFieldQuery = new SelectQueryImpl(Table.getTable("FwReportsUserFields"));
         userFieldQuery.addSelectColumn(Column.getColumn("FwReportsUserFields", "*"));
         Criteria var15 = new Criteria(Column.getColumn("FwReportsUserFields", "USER_ID"), UserHandler.getUserId(), 0);
         userFieldCrit = var15.and(new Criteria(Column.getColumn("FwReportsVsADSFields", "REPORT_ID"), reportId, 0));
         userFieldQuery.setCriteria(userFieldCrit);
         userFieldQuery.addJoin(new Join("FwReportsUserFields", "FwReportsVsADSFields", new String[]{"MAPPING_ID"}, new String[]{"UNIQUE_ID"}, 2));
         userFieldsDObj = DBHandler.getPersistenceObject().get(userFieldQuery);
      }

      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSFields"));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.addJoin(new Join("ADSFields", "ADSFieldTypes", new String[]{"FIELD_TYPE_ID"}, new String[]{"FIELD_TYPE_ID"}, 1));
      selectQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1));
      selectQuery.addJoin(new Join("ADSFields", "FwReportsVsADSFields", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 2));
      selectQuery.addJoin(new Join("FwReportsVsADSFields", "FwReportsFieldConfig", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReportsVsADSFields", "REPORT_ID"), reportId, 0));
      if (userFieldsDObj != null && userFieldsDObj.size("FwReportsUserFields") > 0) {
         selectQuery.addJoin(new Join("FwReportsVsADSFields", "FwReportsUserFields", new String[]{"UNIQUE_ID"}, new String[]{"MAPPING_ID"}, 2));
         selectQuery.setCriteria(userFieldCrit);
         selectQuery.addSortColumn(new SortColumn(Column.getColumn("FwReportsUserFields", "PRIORITY"), true));
         isUserBasedColumnSet = true;
      } else {
         selectQuery.addSortColumn(new SortColumn(Column.getColumn("FwReportsVsADSFields", "PRIORITY"), true));
      }

      DataObject dobj = DBHandler.getPersistenceObject().get(selectQuery);
      List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> fields = new ArrayList<>();
      Iterator<?> itReportsVsFields = dobj.getRows("FwReportsVsADSFields");

      while (itReportsVsFields.hasNext()) {
         SingleKeyMultiValHolder<ReportsFieldInfo, ReportsFieldInfo> rowfield = new SingleKeyMultiValHolder<>();
         ReportsFieldInfo fieldInfo = (ReportsFieldInfo)reportsFieldInfo.getClass().newInstance();
         Row reportsVsFieldsrow = (Row)itReportsVsFields.next();
         fieldInfo.setEnabled((Boolean)reportsVsFieldsrow.get("IS_ENABLED"));
         fieldInfo.setExcludedInExport((Boolean)reportsVsFieldsrow.get("IS_EXCLUDED_IN_EXPORT"));
         fieldInfo.setCustomExpression((String)reportsVsFieldsrow.get("CUSTOMEXPRESSION"));
         fieldInfo.setSearchable((Boolean)reportsVsFieldsrow.get("IS_SEARCHABLE"));
         fieldInfo.setAggregatable((Boolean)reportsVsFieldsrow.get("IS_AGGREGATABLE"));
         fieldInfo.setSortable((Boolean)reportsVsFieldsrow.get("IS_SORTABLE"));
         fieldInfo.setFilterable((Boolean)reportsVsFieldsrow.get("IS_FILTERABLE"));
         fieldInfo.setMandatory((Boolean)reportsVsFieldsrow.get("IS_MANDATORY"));
         fieldInfo.setHidden((Boolean)reportsVsFieldsrow.get("IS_HIDDEN"));
         fieldInfo.shouldDataBeFetchedAlways((Boolean)reportsVsFieldsrow.get("FETCH_ALWAYS"));
         Row adsFieldsrow = dobj.getRow("ADSFields", reportsVsFieldsrow);
         Row adsFieldTypesRow = dobj.getRow("ADSFieldTypes", adsFieldsrow);
         Row adsFieldRunTimeTypesRow = dobj.getRow("ADSFieldRunTimeTypes", adsFieldsrow);
         fieldInfo.setFieldId((Long)adsFieldsrow.get("FIELD_ID"));
         fieldInfo.setFieldKey((String)adsFieldsrow.get("NAME"));
         fieldInfo.setPredefined((Boolean)adsFieldsrow.get("IS_PREDEFINED"));
         fieldInfo.setFieldTypeClientID((Integer)adsFieldTypesRow.get("FIELD_TYPE_CLIENT_ID"));
         fieldInfo.setRunTimeTypeClientID((Integer)adsFieldRunTimeTypesRow.get("RUN_TIME_TYPE_CLIENT_ID"));
         if (fieldInfo.isPredefined()) {
            fieldInfo.setDisplayName((String)reportsVsFieldsrow.get("DISPLAY_NAME"));
         } else {
            fieldInfo.setDisplayName((String)adsFieldsrow.get("DISPLAY_NAME"));
         }

         setReportsFieldConfigDetails(fieldInfo, dobj);
         if (isUserBasedColumnSet) {
            Row userFieldRow = userFieldsDObj.getRow(
               "FwReportsUserFields", new Criteria(Column.getColumn("FwReportsUserFields", "MAPPING_ID"), reportsVsFieldsrow.get("UNIQUE_ID"), 0)
            );
            fieldInfo.setEnabled((Boolean)userFieldRow.get("IS_ENABLED"));
         }

         rowfield.setKey(fieldInfo);
         fields.add(rowfield);
      }

      return fields;
   }

   public static Long getRunTimeTypeId(DataObject runTimeTypeDataObject, String runTimeType) throws Exception {
      Criteria runTimeTypeCriteria = new Criteria(Column.getColumn("ADSFieldRunTimeTypes", "RUN_TIME_TYPE"), runTimeType, 0);
      Row runTimeTypeRow = runTimeTypeDataObject.getRow("ADSFieldRunTimeTypes", runTimeTypeCriteria);
      Long stringRunTimeTypeId;
      if (runTimeTypeRow != null) {
         stringRunTimeTypeId = (Long)runTimeTypeRow.get("RUN_TIME_TYPE_ID");
      } else {
         stringRunTimeTypeId = getRunTimeTypeId(runTimeType);
      }

      return stringRunTimeTypeId;
   }

   public static Long getRunTimeTypeId(String runTimeType) {
      Criteria runTimeTypeCriteria = new Criteria(Column.getColumn("ADSFieldRunTimeTypes", "RUN_TIME_TYPE"), runTimeType, 0);
      Row runTimeTypeRow = DBUtil.getFirstRow("ADSFieldRunTimeTypes", runTimeTypeCriteria);
      return (Long)(runTimeTypeRow != null ? runTimeTypeRow.get("RUN_TIME_TYPE_ID") : null);
   }

   public static Long getFieldTypeId(DataObject fieldTypeDataObject, String fieldType) throws Exception {
      Criteria fieldTypeCriteria = new Criteria(Column.getColumn("ADSFieldTypes", "FIELD_TYPE"), fieldType, 0);
      Row fieldTypeRow = fieldTypeDataObject.getRow("ADSFieldTypes", fieldTypeCriteria);
      if (fieldTypeRow != null) {
         Long stringFieldTypeId = (Long)fieldTypeRow.get("FIELD_TYPE_ID");
         return stringFieldTypeId;
      } else {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSFieldTypes"));
         selectQuery.addSelectColumn(Column.getColumn("ADSFieldTypes", "*"));
         selectQuery.setCriteria(fieldTypeCriteria);
         DataObject fieldTypeDbDataObject = DBHandler.getPersistenceObject().get(selectQuery);
         fieldTypeRow = fieldTypeDbDataObject.getRow("ADSFieldTypes");
         return (Long)fieldTypeRow.get("FIELD_TYPE_ID");
      }
   }

   public static Row getFieldConfigRow(Long fieldId) {
      try {
         String[] joinColumns = new String[]{"FIELD_ID"};
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsFieldConfig"));
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         selectQuery.addJoin(new Join("FwReportsFieldConfig", "ADSFields", joinColumns, joinColumns, 1));
         selectQuery.setCriteria(new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldId, 0));
         DataObject fieldConfigDobj = DBHandler.getPersistenceObject().get(selectQuery);
         return fieldConfigDobj.getRow("FwReportsFieldConfig");
      } catch (DataAccessException var4) {
         return null;
      }
   }

   static {
      try {
         isUserFields = Boolean.valueOf(ObjectFactory.getServiceProperty("ads.report.fields.is_user_based", "false"));
         reportsFieldInfo = ReportsFactory.getInstance().getReportsFieldInfoHandlerClass();
         reportsValueInfo = ReportsFactory.getInstance().getReportsValueInfoHandlerClass();
         if (reportsFieldInfo == null) {
            reportsFieldInfo = new ReportsFieldInfo();
         }

         if (reportsValueInfo == null) {
            reportsValueInfo = new ReportValueInfo();
         }
      } catch (Exception var1) {
         reportsFieldInfo = new ReportsFieldInfo();
         reportsValueInfo = new ReportValueInfo();
      }
   }
}
