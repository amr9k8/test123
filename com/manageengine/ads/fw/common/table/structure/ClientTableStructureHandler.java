package com.manageengine.ads.fw.common.table.structure;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.filter.ADSUITableFilterDataProvider;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ClientTableStructureHandler {
   private static final Logger LOGGER = Logger.getLogger(ClientTableStructureHandler.class.getName());
   public static final String PSEUDO_COLUMNS = "pseudo_columns";
   public static final String ORIGINAL_COLUMNS = "original_columns";
   public static final String COLUMN_PROPERTIES = "column_properties";
   public static final String TABLE_PROPERTIES = "table_properties";
   public static final String COLUMN_DEFINITION = "COLUMNDEFINITION";
   public static final String CUSTOM_COLUMNS = "CUSTOMCOLUMNS";
   public static final String TABLE_NAME = "TABLE_NAME";
   public static final String TABLE_META_PROPERTIES = "TABLE_META_PROPERTIES";
   private static final ReadWriteLock RWLOCK = new ReentrantReadWriteLock(true);
   private static final Long DEFAULT_TIMEOUT = 3600L;
   private static HashMap<String, ClientTableStructureProvider> tableStructureModelContainer = new HashMap<>();

   public static JSONObject getTableStructure(TableUniqueIdentifier tableIdentifier) {
      JSONObject tableStructureJsonObject = new JSONObject();

      try {
         JSONObject structure = getColumnConfigurationFromCache(tableIdentifier);
         ClientTableStructureProvider model = tableStructureModelContainer.get(tableIdentifier.getTableName());
         if (model != null) {
            model.handleStructureModifications(tableIdentifier, structure);
         }

         tableStructureJsonObject.put("TABLE_NAME", tableIdentifier.getTableName());
         getLocaleTranslatedColumns(structure, tableIdentifier.getLocale());
         tableStructureJsonObject.put("structure", structure);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting table data structure", (Throwable)var4);
      }

      return tableStructureJsonObject;
   }

   public static JSONArray getTableFilterStructure(TableUniqueIdentifier tableIdentifier, Long userID, JSONObject request) {
      try {
         request.put("conversionLocale", tableIdentifier.getLocale());
         return ADSUITableFilterDataProvider.getFilters(userID, tableIdentifier.getTableName(), request);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting table filter structure", (Throwable)var4);
         return null;
      }
   }

   public static JSONArray getColumnDefinition(TableUniqueIdentifier tableIdentifier) throws BaseStatusCode {
      JSONObject structure = getColumnConfigurationFromCache(tableIdentifier);
      getLocaleTranslatedColumns(structure, tableIdentifier.getLocale());

      try {
         return !structure.isNull("COLUMNDEFINITION") ? structure.getJSONArray("COLUMNDEFINITION") : null;
      } catch (Exception var3) {
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public static JSONObject getTableProperties(TableUniqueIdentifier tableIdentifier) throws BaseStatusCode {
      new JSONObject();

      try {
         JSONObject tableCache = getTableDetailsFromCache(tableIdentifier);
         return tableCache.getJSONObject("table_properties");
      } catch (JSONException var3) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public static JSONObject getTableMetaJSONObject(TableUniqueIdentifier tableIdentifier) throws BaseStatusCode {
      try {
         JSONObject tableCache = getTableDetailsFromCache(tableIdentifier);
         return tableCache.optJSONObject("TABLE_META_PROPERTIES");
      } catch (Exception var3) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public static void removeTableStructureFromCache(TableUniqueIdentifier tableIdentifier) throws BaseStatusCode {
      Map<String, String> tableStructureCache = (HashMap)CacheHandler.get("TABLESTRUCTURE_CACHE", false, true);
      if (tableStructureCache != null) {
         tableStructureCache.remove(tableIdentifier.getUniqueId());
         CacheHandler.put("TABLESTRUCTURE_CACHE", tableStructureCache, DEFAULT_TIMEOUT, true, true);
      }
   }

   public static void removeTableStructureFromCache(String uniqueID) throws BaseStatusCode {
      Map<String, String> tableStructureCache = (HashMap)CacheHandler.get("TABLESTRUCTURE_CACHE", false, true);
      if (tableStructureCache != null) {
         tableStructureCache.remove(uniqueID);
         CacheHandler.put("TABLESTRUCTURE_CACHE", tableStructureCache, DEFAULT_TIMEOUT, true, true);
      }
   }

   public static void clearAllCache() {
      Map<String, String> tableStructureCache = (HashMap)CacheHandler.get("TABLESTRUCTURE_CACHE", false, true);
      if (tableStructureCache != null) {
         tableStructureCache.clear();
         CacheHandler.put("TABLESTRUCTURE_CACHE", tableStructureCache, DEFAULT_TIMEOUT, true, true);
      }
   }

   public static String getStructureHandler(TableUniqueIdentifier tableIdentifier) {
      try {
         Criteria parent = new Criteria(Column.getColumn("ADSUITableDetails", "NAME"), tableIdentifier.getTableName(), 0);
         SelectQueryImpl tableDetailsQuery = new SelectQueryImpl(Table.getTable("ADSUITableDetails"));
         tableDetailsQuery.addSelectColumn(Column.getColumn(null, "*"));
         tableDetailsQuery.setCriteria(parent);
         DataObject dobj = DBHandler.getPersistenceObject().get(tableDetailsQuery);
         Row row = dobj.getFirstRow("ADSUITableDetails");
         return (String)row.get("STRUCTURE_HANDLER_CLASS");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting structure handler class", (Throwable)var5);
         return null;
      }
   }

   private static JSONObject getBaseStructureForTable(TableUniqueIdentifier tableIdentifier) throws BaseStatusCode {
      ClientTableStructureProvider model = null;
      if (tableStructureModelContainer != null
         && tableStructureModelContainer.containsKey(tableIdentifier.getUniqueId())
         && tableStructureModelContainer.get(tableIdentifier.getUniqueId()) != null) {
         model = tableStructureModelContainer.get(tableIdentifier.getUniqueId());
      }

      if (model == null) {
         String structureHandler = getStructureHandler(tableIdentifier);
         if (structureHandler == null) {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }

         try {
            Class<?> dynamicStructureClass = Class.forName(structureHandler);
            model = (ClientTableStructureProvider)dynamicStructureClass.getConstructor().newInstance();
            tableStructureModelContainer.put(tableIdentifier.getUniqueId(), model);
         } catch (Exception var4) {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      }

      return model.retrieveStructure(tableIdentifier);
   }

   private static JSONObject getColumnConfigurationFromCache(TableUniqueIdentifier tableIdentifier) throws BaseStatusCode {
      new JSONObject();

      try {
         JSONObject tableCache = getTableDetailsFromCache(tableIdentifier);
         return tableCache.getJSONObject("column_properties");
      } catch (JSONException var3) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   private static JSONObject getTableDetailsFromCache(TableUniqueIdentifier tableIdentifier) throws BaseStatusCode {
      JSONObject tableDetails = null;
      ArrayList<String> nonCacheableTables = (ArrayList<String>)CacheHandler.get("NON_CACHEABLE_TABLES");
      if (nonCacheableTables == null) {
         getNonCacheableTables();
      }

      Map<String, String> tableStructureCache = (HashMap)CacheHandler.get("TABLESTRUCTURE_CACHE", false, true);
      if (tableStructureCache == null) {
         tableStructureCache = new HashMap<>();
      }

      if (!tableStructureCache.containsKey(tableIdentifier.getUniqueId())) {
         tableDetails = collectADSUITableDetails(tableIdentifier);
         if (nonCacheableTables != null && !nonCacheableTables.contains(tableIdentifier.getTableName())) {
            tableStructureCache.put(tableIdentifier.getUniqueId(), tableDetails.toString());
            CacheHandler.put("TABLESTRUCTURE_CACHE", tableStructureCache, DEFAULT_TIMEOUT, true, true);
         }
      } else {
         RWLOCK.readLock().lock();

         try {
            tableDetails = new JSONObject(tableStructureCache.get(tableIdentifier.getUniqueId()));
         } catch (JSONException var8) {
            LOGGER.log(Level.SEVERE, "Exception occurred while getting table details from cache", (Throwable)var8);
         } finally {
            RWLOCK.readLock().unlock();
         }
      }

      return tableDetails;
   }

   private static JSONObject collectADSUITableDetails(TableUniqueIdentifier tableIdentifier) throws BaseStatusCode {
      RWLOCK.writeLock().lock();

      JSONObject e;
      try {
         e = getBaseStructureForTable(tableIdentifier);
      } catch (BaseStatusCode var5) {
         throw var5;
      } finally {
         RWLOCK.writeLock().unlock();
      }

      return e;
   }

   public static void getLocaleTranslatedColumns(JSONObject tableStructure, Locale locale) {
      try {
         ADSResourceBundle instance = I18N.getInstance().getBundle(locale);
         if (tableStructure.has("COLUMNDEFINITION")) {
            JSONArray coloumnList = tableStructure.getJSONArray("COLUMNDEFINITION");

            for (int i = 0; i < coloumnList.length(); i++) {
               try {
                  String keyValue = coloumnList.getJSONObject(i).optString("DISPLAY_KEY", null);
                  if (keyValue != null && !keyValue.trim().isEmpty()) {
                     String localeString = instance.getString(keyValue);
                     localeString = localeString.equals(keyValue) ? "" : localeString;
                     coloumnList.getJSONObject(i).put("DISPLAY_NAME", localeString);
                  }
               } catch (Exception var7) {
                  LOGGER.log(Level.SEVERE, "Exception occurred while getting locale translated columns", (Throwable)var7);
               }
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting locale translated columns", (Throwable)var8);
      }
   }

   public static BaseStatusCode editColumn(JSONObject reqJsonObject, Locale locale) throws IOException {
      if (reqJsonObject != null && reqJsonObject.length() > 0) {
         try {
            TableUniqueIdentifier tableIdentifier = new TableUniqueIdentifier(reqJsonObject, locale);
            if (reqJsonObject.has("HIDDEN")) {
               Long[] hiddenColumns = JSONUtil.toLongArray(reqJsonObject.getJSONArray("HIDDEN"));
               if (hiddenColumns.length > 0) {
                  updateColumn(hiddenColumns, "HIDDEN");
               }
            }

            if (reqJsonObject.has("VISIBLE")) {
               Long[] visibleColumns = JSONUtil.toLongArray(reqJsonObject.getJSONArray("VISIBLE"));
               if (visibleColumns.length > 0) {
                  updateColumn(visibleColumns, "VISIBLE");
               }
            }

            removeTableStructureFromCache(tableIdentifier);
            return BaseStatusCode.getBaseStatusCode(0);
         } catch (BaseStatusCode var4) {
            LOGGER.log(Level.SEVERE, "BaseStatusCode Exception occurred while editing column", (Throwable)var4);
            return var4;
         } catch (JSONException var5) {
            LOGGER.log(Level.SEVERE, "JSONException Exception occurred while editing column", (Throwable)var5);
            return BaseStatusCode.getBaseStatusCode(7427);
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "Exception occurred while editing column", (Throwable)var6);
            return BaseStatusCode.getBaseStatusCode(7429);
         }
      } else {
         return BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   private static void updateColumn(Long[] columnConfigIDs, String displayType) throws Exception {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl("ADSUIColumnConfigurations");
         Criteria criteria = new Criteria(Column.getColumn("ADSUIColumnConfigurations", "CONFIG_ID"), columnConfigIDs, 8);
         updateQuery.setCriteria(criteria);
         updateQuery.setUpdateColumn("COLUMN_DISPLAY_TYPE", displayType);
         DBHandler.getPersistenceObject().update(updateQuery);
      } catch (DataAccessException var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while updating columns", (Throwable)var4);
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   private static void getNonCacheableTables() {
      ArrayList<String> nonCacheableTables = new ArrayList<>();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSUINonCacheableTables"));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.addJoin(new Join("ADSUINonCacheableTables", "ADSUITableDetails", new String[]{"TABLEID"}, new String[]{"TABLEID"}, 2));

      try {
         Iterator it = CommonUtil.getPersistence().get(selectQuery).getRows("ADSUITableDetails");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            nonCacheableTables.add(row.get("NAME").toString());
         }

         CacheHandler.put("NON_CACHEABLE_TABLES", nonCacheableTables);
      } catch (DataAccessException var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting non-cacheable tables", (Throwable)var4);
      }
   }
}
