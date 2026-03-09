package com.manageengine.idmf.fw.audit;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMAuditHandler {
   private static Logger logger = Logger.getLogger(IDMAuditHandler.class.getName());

   public static Criteria constructSearchCriteria(JSONArray searchArr) throws Exception {
      return constructSearchCriteria(null, searchArr);
   }

   public static Criteria constructSearchCriteria(String baseTableName, JSONArray searchArr) throws Exception {
      Criteria searchCri = null;

      for (int index = 0; index < searchArr.length(); index++) {
         Criteria subCri = null;
         JSONObject searchObj = searchArr.getJSONObject(index);
         String tableName = searchObj.optString("TABLE_NAME", baseTableName);
         String columnName = searchObj.getString("COLUMN_NAME");
         String searchVal = searchObj.getString("SEARCH_VALUE").toLowerCase().trim();
         subCri = new Criteria(Column.getColumn(tableName, columnName), searchVal, 12, false);
         searchCri = searchCri == null ? subCri : searchCri.and(subCri);
      }

      return searchCri;
   }
}
