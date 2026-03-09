package com.adventnet.sym.adsm.common.server.popup.datasource;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.model.DirectoryObject;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.DBUtil;
import com.adventnet.sym.adsm.common.server.util.QueryUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.ads.fw.popup.FillDataModel;
import com.manageengine.ads.fw.popup.PopupDataModel;
import com.manageengine.ads.fw.popup.PopupReqParams;
import com.manageengine.ads.fw.popup.PopupSelectionConstants;
import com.manageengine.ads.fw.popup.PopupSingleton;
import com.manageengine.ads.fw.popup.datamodel.DataModel;
import com.manageengine.ads.fw.popup.datamodel.PopupTableDataModel;
import com.manageengine.ads.fw.popup.datamodel.PopupTreeDataModel;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.util.OUUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;

public class OUDataSource implements FillDataModel {
   public static final Logger LOGGER = Logger.getLogger(OUDataSource.class.getName());
   private Long pdmId = 1L;
   private PopupDataModel pdmObject = null;
   private PopupReqParams popupReqParams = null;

   public void init(PopupReqParams popupReqParams) {
      this.popupReqParams = popupReqParams;
      this.pdmId = popupReqParams.getPDMId();
      this.pdmObject = PopupSingleton.getInstance().getPopupSelection(popupReqParams.getPopupId()).getPDM(this.pdmId);
   }

   public void fillTableDataModel(PopupReqParams popupReqParams, DataModel iDataModel) {
      Connection connection = null;
      DataSet dataSet = null;
      PopupTableDataModel popupTableModel = (PopupTableDataModel)iDataModel;
      this.init(popupReqParams);

      try {
         ArrayList columns = new ArrayList();
         columns.add(new HashMap() {
            {
               this.put("COLUMN_NAME", "NAME");
               this.put("DISPLAY_NAME", "adssp.admin.configuration.tech_name");
               this.put("IS_UNIQUE_VALUE_COLUMN", "0");
               this.put("IS_UNIQUE_DISPLAY_COLUMN", "1");
               this.put("IS_SORT", "1");
            }
         });
         columns.add(new HashMap() {
            {
               this.put("COLUMN_NAME", "CANONICAL_NAME");
               this.put("DISPLAY_NAME", "adssp.xml.attributedetails.canonical_name");
               this.put("IS_UNIQUE_VALUE_COLUMN", "0");
               this.put("IS_UNIQUE_DISPLAY_COLUMN", "0");
               this.put("IS_SORT", "0");
            }
         });
         popupTableModel.setColumnList(columns);
         popupTableModel.setUniqueColumnMap(new HashMap() {
            {
               this.put("COLUMN_NAME", "OBJECT_GUID");
               this.put("DISPLAY_NAME", "adssp.common.text.guid");
               this.put("IS_UNIQUE_VALUE_COLUMN", "1");
               this.put("IS_UNIQUE_DISPLAY_COLUMN", "0");
               this.put("IS_SORT", "0");
            }
         });
         popupTableModel.setUniqueDisplayColumnMap(new HashMap() {
            {
               this.put("COLUMN_NAME", "NAME");
               this.put("DISPLAY_NAME", "adssp.admin.configuration.tech_name");
               this.put("IS_UNIQUE_VALUE_COLUMN", "0");
               this.put("IS_UNIQUE_DISPLAY_COLUMN", "1");
               this.put("IS_SORT", "1");
            }
         });
         List tableData = new ArrayList();
         ArrayList column = popupTableModel.getColumnList();
         SelectQuery finalQuery = this.getOUQuery(columns, false);
         int startIndex = popupReqParams.getStartingIndex();
         int numOfObjects = popupReqParams.getRange();
         if (startIndex != -1) {
            finalQuery.setRange(new Range(startIndex, numOfObjects));
         }

         DataObject dataObj = CommonUtil.getPersistence().get(finalQuery);
         Iterator ouIterator = dataObj.getRows("ADSMOUDetails");

         while (ouIterator.hasNext()) {
            Row r = (Row)ouIterator.next();
            if (r != null) {
               ArrayList tableRow = new ArrayList();
               String columnName = (String)popupTableModel.getUniqueColumnMap().get("COLUMN_NAME");
               tableRow.add((String)r.get(columnName));
               columnName = (String)popupTableModel.getUniqueDisplayColumnMap().get("COLUMN_NAME");
               String uniqueDisplayColumnValue = (String)r.get(columnName);
               tableRow.add(uniqueDisplayColumnValue);

               for (int index = 0; index < columns.size(); index++) {
                  HashMap mapDetails = (HashMap)columns.get(index);
                  columnName = (String)mapDetails.get("COLUMN_NAME");
                  String columnValue = (String)r.get(columnName);
                  if (columnName.equalsIgnoreCase("DISTINGUISHED_NAME") || columnName.equalsIgnoreCase("DN_STRING")) {
                     columnValue = StrUtil.getCanonicalName(columnValue);
                  }

                  tableRow.add(columnValue);
               }

               tableData.add(tableRow);
            }
         }

         popupTableModel.setTableData(tableData);
         int totalCount = 0;
         Query countQuery = this.getOUQuery(columns, true);
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = RelationalAPI.getInstance().executeQuery(countQuery, connection);

         while (dataSet.next()) {
            totalCount += dataSet.getValue(1);
         }

         popupTableModel.setTotalResultCount(totalCount);
         popupTableModel.setIsSingleOrMultiple(this.pdmObject.getIsSingleOrMultiple());
      } catch (Exception var24) {
         LOGGER.log(Level.SEVERE, ":: Exception in  the fillTableDataModel::" + var24.getMessage(), (Throwable)var24);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }
   }

   public void fillTreeDataModel(PopupReqParams popupReqParams, DataModel idataModel) {
      this.init(popupReqParams);

      try {
         String domainName = popupReqParams.getDomainName();
         Hashtable domainGenDetails = DomainUtil.getDomainGenDetails("NAME", domainName, new String[]{"OBJECT_GUID"});
         Long loginId = popupReqParams.getLoginId();
         String nodeClicked = popupReqParams.getNodeClicked();
         PopupTreeDataModel treeModel = (PopupTreeDataModel)idataModel;
         DirectoryObject directoryObject = null;
         if (nodeClicked == null || nodeClicked.length() == 0) {
            ArrayList ouList = OUUtil.getOUList(domainName, null);
            directoryObject = DirectorySearchHandler.getDirectoryObject(domainName, loginId, (String)domainGenDetails.get("OBJECT_GUID"), ouList, "true");
            treeModel.setShowRootNode();
         } else if (nodeClicked != null) {
            directoryObject = DirectorySearchHandler.getDirectoryObject(domainName, loginId, nodeClicked, null, "true");
         }

         JSONArray ouGUIDs = popupReqParams.getPrevSelItems();
         ArrayList openNodeGUIDs = new ArrayList();
         if (ouGUIDs != null && ouGUIDs.length() != 0) {
            Criteria crit = null;

            for (int i = 0; i < ouGUIDs.length(); i++) {
               Criteria c = new Criteria(new Column("ADSMOUDetails", "OBJECT_GUID"), ouGUIDs.getString(i), 0, false);
               crit = crit != null ? crit.or(c) : c;
            }

            ArrayList<String> selOUs = OUUtil.getOUList(domainName, crit);

            for (String ouDn : DirectorySearchHandler.getOpenNodes(selOUs)) {
               openNodeGUIDs.add(OUUtil.getOUProp("DISTINGUISHED_NAME", ouDn, "OBJECT_GUID", domainName, loginId));
            }

            if (!openNodeGUIDs.isEmpty()) {
               Properties selectedDomain = DomainHandler.getConfiguredValues(domainName, loginId);

               for (int i = 0; i < openNodeGUIDs.size(); i++) {
                  DirectorySearchHandler.getDirectoryObject(directoryObject, (String)openNodeGUIDs.get(i), selectedDomain, loginId, "true");
               }
            }
         }

         treeModel.setOpenNodes(openNodeGUIDs);
         treeModel.setData(directoryObject);
         treeModel.setIsSingleOrMultiple(this.pdmObject.getIsSingleOrMultiple());
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, ":: Exception in  the fillTreeDataModel::" + var16.getMessage(), (Throwable)var16);
      }
   }

   public void fillAddRemoveDataModel(PopupReqParams popupReqParams, DataModel idataModel) {
   }

   protected Criteria getSearchCriteria(ArrayList columns) {
      Criteria columnSearchCriteria = null;
      String tableName = "ADSMOUDetails";
      if (this.pdmObject.getMenuItemList().contains(PopupSelectionConstants.SEARCH)) {
         String searchText = this.popupReqParams.getSearchTxt();
         if (searchText != null && !searchText.equals("")) {
            searchText = QueryUtil.mickeyCriteriaEscape(searchText);

            for (int index = 0; index < columns.size(); index++) {
               HashMap mapDetails = (HashMap)columns.get(index);
               if (columnSearchCriteria == null) {
                  columnSearchCriteria = new Criteria(Column.getColumn(tableName, (String)mapDetails.get("COLUMN_NAME")), searchText, 12, false);
               } else {
                  columnSearchCriteria = columnSearchCriteria.or(
                     new Criteria(Column.getColumn(tableName, (String)mapDetails.get("COLUMN_NAME")), searchText, 12, false)
                  );
               }
            }
         }
      }

      return columnSearchCriteria;
   }

   private SelectQuery getOUQuery(ArrayList columns, boolean isCountQuery) {
      String tableName = "ADSMOUDetails";
      SelectQuery sq = new SelectQueryImpl(new Table(tableName));

      try {
         String domainName = this.popupReqParams.getDomainName();
         Criteria criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         Criteria searchCriteria = this.getSearchCriteria(columns);
         if (searchCriteria != null) {
            criteria = criteria.and(searchCriteria);
         }

         sq.setCriteria(criteria);
         if (isCountQuery) {
            Column countColumn = Column.getColumn(null, "*");
            sq.addSelectColumn(countColumn.count());
         } else {
            sq.addSelectColumn(Column.getColumn(tableName, "OBJECT_GUID"));

            for (int index = 0; index < columns.size(); index++) {
               HashMap mapDetails = (HashMap)columns.get(index);
               if (!sq.getSelectColumns().contains(Column.getColumn(tableName, (String)mapDetails.get("COLUMN_NAME")))) {
                  sq.addSelectColumn(Column.getColumn(tableName, (String)mapDetails.get("COLUMN_NAME")));
                  if (mapDetails.containsKey("IS_SORT") && "1".equals((String)mapDetails.get("IS_SORT"))) {
                     sq.addSortColumn(new SortColumn(tableName, (String)mapDetails.get("COLUMN_NAME"), true));
                  }
               }
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, ":: Exception in  the getOUQuery::" + var10.getMessage(), (Throwable)var10);
      }

      return sq;
   }

   public void fillCustomDataModel(PopupReqParams popupreqparams, DataModel idataModel) {
   }
}
