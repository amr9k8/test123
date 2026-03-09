package com.manageengine.ads.fw.common.table.datasource;

import com.adventnet.ds.query.Column;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.converter.DataConverter;
import com.manageengine.ads.fw.common.table.converter.RowDataTransformer;
import com.manageengine.ads.fw.common.table.handler.ClientTableDBHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class ClientDBDataFormatter extends ClientAbstractFormatter<Column> {
   private static ClientDBDataFormatter instence = null;
   private static final Logger LOGGER = Logger.getLogger(ClientDBDataFormatter.class.getName());

   public static ClientDBDataFormatter getInstance() {
      if (instence == null) {
         instence = new ClientDBDataFormatter();
      }

      return instence;
   }

   protected boolean checkAndAddtransformerCache(String transformerKey, Column data, Long transformerID) {
      HashMap<String, Long> cacheMap = (HashMap<String, Long>)CacheHandler.get("COLUMN_TRANSFORMER_CACHE");
      if (cacheMap == null) {
         cacheMap = new HashMap<>();
      }

      String cacheKey = transformerKey + data.getTableAlias() + data.getColumnName();
      if (!cacheMap.containsKey(cacheKey)) {
         cacheMap.put(cacheKey, transformerID);
         CacheHandler.put("COLUMN_TRANSFORMER_CACHE", cacheMap);
      }

      return true;
   }

   protected Column getNewColumn(JSONObject singleObject) throws JSONException {
      return this.getAdvancedColumnConf(singleObject);
   }

   @Override
   protected boolean isValidColumn(JSONObject singleObject) throws JSONException {
      return !singleObject.isNull("COLUMN_TABLENAME")
         && !singleObject.optString("COLUMN_TABLENAME").isEmpty()
         && !singleObject.isNull("COLUMNNAME")
         && !singleObject.optString("COLUMNNAME").isEmpty();
   }

   @Override
   protected void fillDependentColumns(Long transformID, ArrayList<Column> columnList) throws BaseStatusCode {
      DataConverter<Column, Object> transformer = RowDataTransformer.getTransformer(transformID);
      Object[] columns = transformer.getArguments();
      if (columns != null) {
         for (Object col : columns) {
            if (col != null && col instanceof Column) {
               Column depdntCol = (Column)col;
               if (!columnList.contains(depdntCol)) {
                  columnList.add(depdntCol);
               }
            }
         }
      }
   }

   protected DataConverter<Column, Object> getTransformer(Column data, String uniqueID) {
      HashMap<String, Long> cacheMap = (HashMap<String, Long>)CacheHandler.get("COLUMN_TRANSFORMER_CACHE");
      Long transformer = null;
      if (cacheMap != null) {
         transformer = cacheMap.get(uniqueID + data.getTableAlias() + data.getColumnName());
      }

      if (transformer != null) {
         try {
            return RowDataTransformer.getTransformer(transformer);
         } catch (BaseStatusCode var6) {
            LOGGER.log(Level.INFO, "Exception in convertion method collection : {0}", var6.getMessage());
         }
      }

      return null;
   }

   protected String getCustomResultKeyName(Column key) {
      if (key.getTableAlias() == null) {
         key = key.getColumn();
      }

      return key.getTableAlias() + "_" + key.getColumnName();
   }

   protected boolean verifySkipListAndAllowedList(Column column, ArrayList<Column> skipList, ArrayList<Column> allowdList) {
      return (skipList == null || !skipList.contains(column)) && (allowdList == null || allowdList.contains(column));
   }

   private Column getAdvancedColumnConf(JSONObject columnProp) {
      try {
         return ClientTableDBHandler.getColumnObj(columnProp);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error while getting advanced conf :: ", (Throwable)var3);
         return null;
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected Object getNewColumn(JSONObject var1) throws JSONException {
      return this.getNewColumn(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected boolean checkAndAddtransformerCache(String var1, Object var2, Long var3) {
      return this.checkAndAddtransformerCache(var1, (Column)var2, var3);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected boolean verifySkipListAndAllowedList(Object var1, ArrayList var2, ArrayList var3) {
      return this.verifySkipListAndAllowedList((Column)var1, var2, var3);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected String getCustomResultKeyName(Object var1) {
      return this.getCustomResultKeyName((Column)var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected DataConverter getTransformer(Object var1, String var2) {
      return this.getTransformer((Column)var1, var2);
   }
}
