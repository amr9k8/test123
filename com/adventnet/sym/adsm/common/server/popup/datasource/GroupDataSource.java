package com.adventnet.sym.adsm.common.server.popup.datasource;

import com.adventnet.authentication.util.AuthUtil;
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
import com.adventnet.ds.query.UnionQuery;
import com.adventnet.ds.query.UnionQueryImpl;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.QueryUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.ads.fw.popup.FillDataModel;
import com.manageengine.ads.fw.popup.PopupDataModel;
import com.manageengine.ads.fw.popup.PopupReqParams;
import com.manageengine.ads.fw.popup.PopupSelectionConstants;
import com.manageengine.ads.fw.popup.PopupSingleton;
import com.manageengine.ads.fw.popup.datamodel.DataModel;
import com.manageengine.ads.fw.popup.datamodel.PopupTableDataModel;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import org.json.JSONObject;

public class GroupDataSource implements FillDataModel {
   protected Long pdmId = 1L;
   protected PopupDataModel pdmObject = null;
   protected PopupReqParams popupReqParams = null;

   public void init(PopupReqParams popupReqParams) {
      this.popupReqParams = popupReqParams;
      this.pdmId = popupReqParams.getPDMId();
      this.pdmObject = PopupSingleton.getInstance().getPopupSelection(popupReqParams.getPopupId()).getPDM(this.pdmId);
   }

   public void fillTableDataModel(PopupReqParams popupReqParams, DataModel iDataModel) {
      PopupTableDataModel popupTableModel = (PopupTableDataModel)iDataModel;
      this.init(popupReqParams);
      DataSet dataSet = null;
      Connection connection = null;

      try {
         List tableData = new ArrayList();
         int startIndex = popupReqParams.getStartingIndex();
         int numOfObjects = popupReqParams.getRange();
         String domainName = popupReqParams.getDomainName();
         popupTableModel.setIsSingleOrMultiple(this.pdmObject.getIsSingleOrMultiple());
         String grpFilterData = "{ 'DB_COL_NAME':'GROUP_TYPE', 'FILTER_DETAILS':[{'displayValue':'adssp.common.text.all','uniqueValue':'-'}, {'displayValue':'adssp.common.text.security','uniqueValue':'-2147483648'}, {'displayValue':'adssp.reports.adreport.status.distribution','uniqueValue':'0'}] }";
         ArrayList columns = new ArrayList();
         columns.add(new HashMap() {
            {
               this.put("COLUMN_NAME", "DISPLAY_NAME");
               this.put("DISPLAY_NAME", "adssp.admin.configuration.tech_name");
               this.put("IS_UNIQUE_VALUE_COLUMN", "0");
               this.put("IS_UNIQUE_DISPLAY_COLUMN", "1");
               this.put("IS_SORT", "1");
            }
         });
         columns.add(
            new HashMap() {
               {
                  this.put("COLUMN_NAME", "GROUP_TYPE");
                  this.put("DISPLAY_NAME", "adssp.xml.attributedetails.group_type");
                  this.put("IS_UNIQUE_VALUE_COLUMN", "0");
                  this.put("IS_UNIQUE_DISPLAY_COLUMN", "0");
                  this.put("IS_SORT", "0");
                  this.put(
                     "FILTER",
                     "{ 'DB_COL_NAME':'GROUP_TYPE', 'FILTER_DETAILS':[{'displayValue':'adssp.common.text.all','uniqueValue':'-'}, {'displayValue':'adssp.common.text.security','uniqueValue':'-2147483648'}, {'displayValue':'adssp.reports.adreport.status.distribution','uniqueValue':'0'}] }"
                  );
               }
            }
         );
         columns.add(new HashMap() {
            {
               this.put("COLUMN_NAME", "OU_NAME");
               this.put("DISPLAY_NAME", "adssp.common.text.location");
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
               this.put("COLUMN_NAME", "DISPLAY_NAME");
               this.put("DISPLAY_NAME", "adssp.admin.configuration.tech_name");
               this.put("IS_UNIQUE_VALUE_COLUMN", "0");
               this.put("IS_UNIQUE_DISPLAY_COLUMN", "1");
               this.put("IS_SORT", "1");
            }
         });
         List<Properties> domainList = new ArrayList<>();
         Properties domProp = new Properties();
         domProp.put("DOMAIN_NAME", domainName);
         domainList.add(domProp);
         if (popupReqParams.isForestDomainsOnly() && popupReqParams.getAllDomains()) {
            String rootDomainNamingcontext = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "ROOT_DOMAIN_NAMING_CONTEXT");
            domainList = DomainHandler.getForestDomains(rootDomainNamingcontext, AuthUtil.getUserCredential().getLoginId());
         }

         if (ADMPRoleHandler.isAdminUser(AuthUtil.getUserCredential().getLoginId())) {
            Query finalQuery = this.getGroupQuery(domainList, columns, popupReqParams, false);
            finalQuery.setRange(new Range(startIndex, numOfObjects));
            RelationalAPI relationalAPI = RelationalAPI.getInstance();
            connection = relationalAPI.getConnection();
            dataSet = relationalAPI.executeQuery(finalQuery, connection);

            while (dataSet.next()) {
               ArrayList tableRow = new ArrayList();
               String columnName = (String)popupTableModel.getUniqueColumnMap().get("COLUMN_NAME");
               tableRow.add((String)dataSet.getValue(columnName));
               columnName = (String)popupTableModel.getUniqueDisplayColumnMap().get("COLUMN_NAME");
               String uniqueDisplayColumnValue = (String)dataSet.getValue(columnName);
               tableRow.add(uniqueDisplayColumnValue);

               for (int index = 0; index < columns.size(); index++) {
                  HashMap mapDetails = (HashMap)columns.get(index);
                  columnName = (String)mapDetails.get("COLUMN_NAME");
                  String columnValue = (String)dataSet.getValue(columnName);
                  if (columnName.equalsIgnoreCase("GROUP_TYPE")) {
                     int bitopt = Integer.parseInt(columnValue);
                     columnValue = "adssp.reports.adreport.status.distribution";
                     if ((bitopt & -2147483648) == Integer.MIN_VALUE) {
                        columnValue = "adssp.common.text.security";
                     }
                  }

                  if (columnName.equalsIgnoreCase("DISTINGUISHED_NAME") || columnName.equalsIgnoreCase("DN_STRING")) {
                     columnValue = StrUtil.getCanonicalName(columnValue);
                  }

                  tableRow.add(columnValue);
               }

               tableRow.add("{'DOMAIN_NAME':'" + (String)dataSet.getValue("DOMAIN_NAME") + "'}");
               tableData.add(tableRow);
            }

            if (!dataSet.isClosed()) {
               dataSet.close();
               dataSet = null;
            }

            popupTableModel.setTableData(tableData);
            int size = 0;
            Query countQuery = this.getGroupQuery(domainList, columns, popupReqParams, true);
            dataSet = relationalAPI.executeQuery(countQuery, connection);

            while (dataSet.next()) {
               size += dataSet.getValue(1);
            }

            popupTableModel.setTotalResultCount(size);
         } else {
            popupTableModel.setTableData(new ArrayList());
            popupTableModel.setTotalResultCount(0);
         }
      } catch (Exception var31) {
         var31.printStackTrace();
      } finally {
         try {
            if (dataSet != null) {
               dataSet.close();
            }

            if (connection != null) {
               connection.close();
            }
         } catch (Exception var30) {
            var30.printStackTrace();
         }
      }
   }

   public void fillTreeDataModel(PopupReqParams popupreqparams, DataModel idataModel) {
   }

   public void fillAddRemoveDataModel(PopupReqParams popupreqparams, DataModel idataModel) {
   }

   protected Criteria getCriteria(ArrayList columns, String tableName, PopupReqParams popupReqParams) {
      Criteria crit = null;

      try {
         if (this.pdmObject.getMenuItemList().contains(PopupSelectionConstants.SEARCH)) {
            Criteria columnSearchCriteria = null;
            String searchText = popupReqParams.getSearchTxt();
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

               if (crit == null) {
                  crit = columnSearchCriteria;
               } else {
                  crit = crit.and(columnSearchCriteria);
               }
            }
         }

         if (popupReqParams != null) {
            JSONObject colFilterJson = popupReqParams.getColFilterJson();
            if (colFilterJson.length() != 0) {
               Criteria colCrit = null;
               Iterator colFilterItr = colFilterJson.keys();

               while (colFilterItr.hasNext()) {
                  String colName = (String)colFilterItr.next();
                  String colVal = colFilterJson.optString(colName, null);
                  if (colName != null && !colName.equals("") && colVal != null) {
                     Criteria c = null;
                     if (!colVal.equals("-")) {
                        c = new Criteria(Column.getColumn(tableName, colName), new String[]{"1", "2", "4", "8", "16", "32"}, 8);
                        if (!colVal.equals("0") && !colVal.equals("-")) {
                           c = c.negate();
                        }

                        if (colCrit == null) {
                           colCrit = c;
                        } else {
                           colCrit = colCrit.or(c);
                        }
                     }
                  }
               }

               if (crit == null) {
                  crit = colCrit;
               } else {
                  crit = crit.and(colCrit);
               }
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return crit;
   }

   public Query getGroupQuery(List<Properties> domainList, ArrayList columns, PopupReqParams popupReqParams, Boolean isCountQuery) {
      Query finalQuery = null;

      try {
         Criteria c = null;
         UnionQuery unionQuery = null;
         SelectQuery prevQuery = null;
         SortColumn sortColumn = null;

         for (Properties domainProp : domainList) {
            String domainName = domainProp.get("DOMAIN_NAME").toString();
            String table = CommonUtil.getDomainGroupTableName(domainName);
            Criteria colFilterCrit = this.getCriteria(columns, table, popupReqParams);
            SelectQuery sq = new SelectQueryImpl(new Table(table));
            sq.setCriteria(colFilterCrit);
            if (isCountQuery) {
               Column countColumn = new Column(null, "*");
               sq.addSelectColumn(countColumn.count());
            } else {
               sq.addSelectColumns(new ArrayList<>(Arrays.asList(Column.getColumn(table, "OBJECT_GUID"), Column.getColumn(table, "DOMAIN_NAME"))));

               for (int index = 0; index < columns.size(); index++) {
                  HashMap mapDetails = (HashMap)columns.get(index);
                  if (!sq.getSelectColumns().contains(Column.getColumn(table, (String)mapDetails.get("COLUMN_NAME")))) {
                     sq.addSelectColumn(Column.getColumn(table, (String)mapDetails.get("COLUMN_NAME")));
                     if (mapDetails.containsKey("IS_SORT") && "1".equals((String)mapDetails.get("IS_SORT"))) {
                        sortColumn = new SortColumn(table, (String)mapDetails.get("COLUMN_NAME"), true);
                        sq.addSortColumn(sortColumn);
                     }
                  }
               }
            }

            if (unionQuery != null) {
               unionQuery.union(sq, false);
            } else if (prevQuery != null) {
               unionQuery = new UnionQueryImpl(prevQuery, sq, false);
            }

            prevQuery = sq;
         }

         if (unionQuery != null && sortColumn != null) {
            unionQuery.addSortColumn(sortColumn);
         }

         finalQuery = (Query)(unionQuery != null ? unionQuery : prevQuery);
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      return finalQuery;
   }

   public void fillCustomDataModel(PopupReqParams popupreqparams, DataModel idataModel) {
   }
}
