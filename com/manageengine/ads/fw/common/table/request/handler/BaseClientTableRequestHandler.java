package com.manageengine.ads.fw.common.table.request.handler;

import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.constants.SearchType;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureHandler;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class BaseClientTableRequestHandler {
   protected JSONObject reqJsonObject = null;
   protected TableUniqueIdentifier tableUniqueIdentifier = null;
   protected SearchType searchType;
   protected int limit = 0;
   protected int offset = 1;

   public BaseClientTableRequestHandler(JSONObject request, Locale locale) throws BaseStatusCode {
      if (request == null) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      } else {
         try {
            this.reqJsonObject = request;
            if (!this.reqJsonObject.isNull("TABLE_NAME")) {
               this.tableUniqueIdentifier = new TableUniqueIdentifier(this.reqJsonObject, locale);
            }

            JSONObject tableProperties = ClientTableStructureHandler.getTableProperties(this.tableUniqueIdentifier);
            JSONObject tableMetaDO = ClientTableStructureHandler.getTableMetaJSONObject(this.tableUniqueIdentifier);
            this.tableUniqueIdentifier.setTableMetaObj(tableMetaDO);
            Integer type = this.reqJsonObject.has("SEARCH_TYPE") ? this.reqJsonObject.getInt("SEARCH_TYPE") : tableProperties.getInt("DEFAULT_SEARCHTYPE");
            this.searchType = this.getoptSearchType(type);
         } catch (Exception var6) {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      }
   }

   public TableUniqueIdentifier getTableIdentifier() {
      return this.tableUniqueIdentifier;
   }

   public long getLong(String key) throws BaseStatusCode {
      try {
         return this.reqJsonObject.getLong(key);
      } catch (JSONException var3) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public int getInt(String key) throws BaseStatusCode {
      try {
         return this.reqJsonObject.getInt(key);
      } catch (JSONException var3) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public Object getObject(String key) throws BaseStatusCode {
      try {
         return this.reqJsonObject.get(key);
      } catch (JSONException var3) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public JSONObject getJSONObject(String key) throws BaseStatusCode {
      try {
         return this.reqJsonObject.getJSONObject(key);
      } catch (JSONException var3) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public String getString(String key) throws BaseStatusCode {
      try {
         return this.reqJsonObject.get(key).toString();
      } catch (JSONException var3) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public boolean getBoolean(String key) throws BaseStatusCode {
      try {
         return this.reqJsonObject.getBoolean(key);
      } catch (JSONException var3) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public boolean containsParameter(String key) {
      return !this.reqJsonObject.isNull(key);
   }

   public Object getOptObject(String key, Object defaultValue) {
      try {
         return this.reqJsonObject.get(key);
      } catch (JSONException var4) {
         return defaultValue;
      }
   }

   public JSONArray getJSONArray(String key) throws BaseStatusCode {
      try {
         return this.reqJsonObject.getJSONArray(key);
      } catch (JSONException var3) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public JSONArray optJSONArray(String key) throws BaseStatusCode {
      return this.reqJsonObject.optJSONArray(key);
   }

   public Long getOptLong(String key, Long defaultValue) {
      try {
         return this.reqJsonObject.getLong(key);
      } catch (Exception var4) {
         return defaultValue;
      }
   }

   public boolean getOptBoolean(String key) {
      return this.reqJsonObject.optBoolean(key);
   }

   public String getOptString(String key, String defaultValue) {
      return this.reqJsonObject.optString(key, defaultValue);
   }

   public int getLimit() {
      return this.limit;
   }

   public void setLimit(int limit) {
      if (limit < 0) {
         limit = 0;
      }

      this.limit = limit;
   }

   public int getOffset() {
      return this.offset;
   }

   public void setOffset(int offset) {
      if (offset < 0) {
         offset = 0;
      }

      this.offset = offset;
   }

   public SearchType getoptSearchType(Integer defaultType) {
      return this.searchType == null ? SearchType.get(defaultType) : this.searchType;
   }

   public SearchType getSearchType() {
      return this.searchType;
   }
}
