package com.manageengine.ads.fw.common.logtypefields;

import com.adventnet.persistence.Row;
import java.util.HashSet;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class Field {
   private String displayName;
   private String name;
   private boolean isPredefined;
   private String esType;
   private Integer esTypeClientID;
   private String runTimeType;
   private Integer runTimeTypeClientID;
   private Long fieldId;
   private JSONArray options = null;

   public Field(Row row) {
      this.name = (String)row.get("NAME");
      this.isPredefined = (Boolean)row.get("IS_PREDEFINED");
      this.fieldId = (Long)row.get("FIELD_ID");
      this.displayName = (String)row.get("DISPLAY_NAME");
   }

   public Field(Row adsFields, Row adsFieldTypes, Row adsRunTimeTypes) {
      this.name = (String)adsFields.get("NAME");
      this.displayName = (String)adsFields.get("DISPLAY_NAME");
      this.isPredefined = (Boolean)adsFields.get("IS_PREDEFINED");
      this.fieldId = (Long)adsFields.get("FIELD_ID");
      this.esType = (String)adsFieldTypes.get("FIELD_TYPE");
      this.runTimeType = (String)adsRunTimeTypes.get("RUN_TIME_TYPE");
      this.esTypeClientID = (Integer)adsFieldTypes.get("FIELD_TYPE_CLIENT_ID");
      this.runTimeTypeClientID = (Integer)adsRunTimeTypes.get("RUN_TIME_TYPE_CLIENT_ID");
   }

   public Field(String name, boolean isPredefined, String esType, String runTimeType) {
      this.name = name;
      this.isPredefined = isPredefined;
      this.esType = esType;
      this.runTimeType = runTimeType;
   }

   public void setFieldId(Long fieldId) {
      this.fieldId = fieldId;
   }

   public void setOptions(Iterator<?> optionsIterator) throws JSONException {
      JSONArray options = new JSONArray();
      HashSet<String> set = new HashSet<>();

      while (optionsIterator.hasNext()) {
         JSONObject jsonObject = new JSONObject();
         Row option = (Row)optionsIterator.next();
         if (option != null && set.add((String)option.get("VIEW_VALUE"))) {
            jsonObject.put("value", option.get("INDEX_VALUE"));
            jsonObject.put("title", option.get("VIEW_VALUE"));
            options.put(jsonObject);
         }
      }

      this.options = options;
   }

   public void setOptions(JSONArray options) {
      this.options = options;
   }

   public JSONArray getOptions() {
      return this.options;
   }

   public boolean isPredefinedField() {
      return this.isPredefined;
   }

   public Long getFieldId() {
      return this.fieldId;
   }

   public String getEsType() {
      return this.esType;
   }

   public String getName() {
      return this.name;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public void setDisplayName(String displayName) {
      this.displayName = displayName;
   }

   public String getRunTimeType() {
      return this.runTimeType;
   }

   public Integer getEsTypeClientID() {
      return this.esTypeClientID;
   }

   public Integer getRunTimeTypeClientID() {
      return this.runTimeTypeClientID;
   }

   public void setRunTimeType(String runTimeType) {
      this.runTimeType = runTimeType;
   }

   public void setEsType(String fieldType) {
      this.esType = fieldType;
   }
}
