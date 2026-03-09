package com.manageengine.ads.fw.common.table;

import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class TableUniqueIdentifier {
   private static final Logger LOGGER = Logger.getLogger(TableUniqueIdentifier.class.getName());
   protected String tableName = null;
   protected String uniqueId = null;
   protected JSONObject customStructureRequest = null;
   protected Locale locale = null;
   protected JSONObject request = null;
   private String transformerKey = null;
   protected JSONObject tableMetaObj = null;

   public TableUniqueIdentifier(JSONObject request, Locale loc) {
      try {
         this.tableName = request.optString("TABLE_NAME", null);
         if (request.has("CUSTOM_STRUCTURE")) {
            this.uniqueId = request.getJSONObject("CUSTOM_STRUCTURE").get("UNIQUE_ID").toString();
            if (request.getJSONObject("CUSTOM_STRUCTURE").has("REQUEST_PARAMS")) {
               this.customStructureRequest = request.getJSONObject("CUSTOM_STRUCTURE").getJSONObject("REQUEST_PARAMS");
            }

            if (request.getJSONObject("CUSTOM_STRUCTURE").has("TRANSFORMER_KEY")) {
               this.transformerKey = request.getJSONObject("CUSTOM_STRUCTURE").get("TRANSFORMER_KEY").toString();
            } else {
               this.transformerKey = this.uniqueId;
            }
         } else if (this.tableName != null) {
            this.uniqueId = this.tableName.toString();
            this.transformerKey = this.uniqueId;
         }

         this.locale = loc;
         this.request = request;
      } catch (JSONException var4) {
         LOGGER.log(Level.SEVERE, "Exception while initializing TableUniqueIdentifier constructor", (Throwable)var4);
      }
   }

   public TableUniqueIdentifier(String tableName) {
      this.tableName = tableName;
      this.uniqueId = tableName;
      this.transformerKey = this.uniqueId;
   }

   public String getTableName() {
      return this.tableName;
   }

   public String getUniqueId() {
      return this.uniqueId;
   }

   public String getTransformerKey() {
      return this.transformerKey;
   }

   public JSONObject getCustomStructureRequest() {
      return this.customStructureRequest;
   }

   public Locale getLocale() {
      return this.locale;
   }

   public JSONObject getRequest() {
      return this.request;
   }

   public void setTableMetaObj(JSONObject tableMetaObj) {
      this.tableMetaObj = tableMetaObj;
   }

   public JSONObject getTableMetaObj() {
      return this.tableMetaObj;
   }
}
