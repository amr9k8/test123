package com.adventnet.sym.adsm.common.server.popup.datamodel;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.popup.SelectionTableModel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import javax.swing.event.TableModelListener;
import org.json.JSONObject;

public class PopupTableDataModel implements DataModel, SelectionTableModel {
   private List tableData;
   private ArrayList columns = new ArrayList();
   private int totalResultCount = 0;
   private HashMap uniqueColumnMap = new HashMap();
   private HashMap uniqueDisplayColumnMap = new HashMap();
   private Integer isSingle = 1;

   @Override
   public int getColumnCount() {
      int cnt = this.columns.size();
      if (!this.uniqueColumnMap.isEmpty()) {
         cnt++;
      }

      if (!this.uniqueDisplayColumnMap.isEmpty()) {
         cnt++;
      }

      return cnt;
   }

   @Override
   public int getHeaderColumnCount() {
      return this.columns.size();
   }

   @Override
   public String getColumnName(int arg0) {
      HashMap mapDetails = (HashMap)this.columns.get(arg0);
      return (String)mapDetails.get("DISPLAY_NAME");
   }

   @Override
   public JSONObject getColFilter(int colIndex) {
      JSONObject filterObj = null;

      try {
         HashMap mapDetails = (HashMap)this.columns.get(colIndex);
         if (!mapDetails.containsKey("FILTER")) {
            return null;
         }

         filterObj = new JSONObject(mapDetails.get("FILTER").toString());
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return filterObj;
   }

   @Override
   public int getRowCount() {
      return this.tableData.size();
   }

   @Override
   public Object getValueAt(int arg0, int arg1) {
      ArrayList row = (ArrayList)this.tableData.get(arg0);
      return row.get(arg1);
   }

   public void setTableData(List tableData) {
      this.tableData = tableData;
   }

   public void setColumnList(ArrayList columnList) {
      this.columns = columnList;
   }

   public List getTableData() {
      return this.tableData;
   }

   public ArrayList getColumnList() {
      return this.columns;
   }

   @Override
   public void setIsSingleOrMultiple(Integer isSingle) {
      this.isSingle = isSingle;
   }

   @Override
   public Integer getIsSingleOrMultiple() {
      return this.isSingle;
   }

   public void setUniqueColumnMap(HashMap map) {
      this.uniqueColumnMap = map;
   }

   public HashMap getUniqueColumnMap() {
      return this.uniqueColumnMap;
   }

   public void setUniqueDisplayColumnMap(HashMap map) {
      this.uniqueDisplayColumnMap = map;
   }

   public HashMap getUniqueDisplayColumnMap() {
      return this.uniqueDisplayColumnMap;
   }

   public void setTotalResultCount(int resultCount) {
      this.totalResultCount = resultCount;
   }

   @Override
   public int getTotalResultCount() {
      return this.totalResultCount;
   }

   @Override
   public void addTableModelListener(TableModelListener tablemodellistener) {
   }

   @Override
   public Class getColumnClass(int arg0) {
      return null;
   }

   @Override
   public boolean isCellEditable(int arg0, int arg1) {
      return false;
   }

   @Override
   public void removeTableModelListener(TableModelListener tablemodellistener) {
   }

   @Override
   public void setValueAt(Object obj, int i, int j) {
   }

   public void initModel(Properties prop) {
   }

   public void setTableDataWithDO(DataObject dataObj, String tableName) {
      try {
         this.tableData = new ArrayList();
         Iterator it = dataObj.getRows(tableName);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            ArrayList tableRow = new ArrayList();
            String columnName = (String)this.uniqueColumnMap.get("COLUMN_NAME");
            tableRow.add(r.get(columnName));
            columnName = (String)this.uniqueDisplayColumnMap.get("COLUMN_NAME");
            String uniqueDisplayColumnValue = (String)r.get(columnName);
            tableRow.add(uniqueDisplayColumnValue);

            for (int index = 0; index < this.columns.size(); index++) {
               HashMap mapDetails = (HashMap)this.columns.get(index);
               columnName = (String)mapDetails.get("COLUMN_NAME");
               tableRow.add(r.get(columnName));
            }

            this.tableData.add(tableRow);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public void setUniqueIdAndValueInTableDataWithDO(DataObject dataObj, String tableName) {
      try {
         this.tableData = new ArrayList();
         Iterator it = dataObj.getRows(tableName);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            ArrayList tableRow = new ArrayList();
            String columnName = (String)this.uniqueColumnMap.get("COLUMN_NAME");
            tableRow.add(r.get(columnName));
            columnName = (String)this.uniqueDisplayColumnMap.get("COLUMN_NAME");
            String uniqueDisplayColumnValue = (String)r.get(columnName);
            tableRow.add(uniqueDisplayColumnValue);
            this.tableData.add(tableRow);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }
}
