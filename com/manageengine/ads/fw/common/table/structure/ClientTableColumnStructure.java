package com.manageengine.ads.fw.common.table.structure;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class ClientTableColumnStructure {
   private static final Logger LOGGER = Logger.getLogger(ClientTableColumnStructure.class.getName());
   private Long configId = null;
   private Long tableId = null;
   private Long transformId = null;
   private String displayKey = null;
   private String className = null;
   private String columnName = null;
   private String columnDisplayType = null;
   private String columnTableName = null;
   private String customExpression = null;
   private String displayName = null;
   private Float index = null;
   private Float weight = null;
   private Integer isHtml = null;
   private Integer isIndicator = null;
   private Integer isSortable = null;
   private Boolean isPseudo = false;
   private Boolean isExportable = false;

   public Long getConfigId() {
      return this.configId;
   }

   public void setConfigId(Long configId) {
      this.configId = configId;
   }

   public Long getTableId() {
      return this.tableId;
   }

   public void setTableId(Long tableId) {
      this.tableId = tableId;
   }

   public Long getTransformId() {
      return this.transformId;
   }

   public void setTransformId(Long transformId) {
      this.transformId = transformId;
   }

   public String getDisplayKey() {
      return this.displayKey;
   }

   public void setDisplayKey(String displayKey) {
      this.displayKey = displayKey;
   }

   public String getClassName() {
      return this.className;
   }

   public void setClassName(String className) {
      this.className = className;
   }

   public String getColumnName() {
      return this.columnName;
   }

   public void setColumnName(String columnName) {
      this.columnName = columnName;
   }

   public String getColumnDisplayType() {
      return this.columnDisplayType;
   }

   public void setColumnDisplayType(String columnDisplayType) {
      this.columnDisplayType = columnDisplayType;
   }

   public String getColumnTableName() {
      return this.columnTableName;
   }

   public void setColumnTableName(String columnTableName) {
      this.columnTableName = columnTableName;
   }

   public String getCustomExpression() {
      return this.customExpression;
   }

   public void setCustomExpression(String customExpression) {
      this.customExpression = customExpression;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public void setDisplayName(String displayName) {
      this.displayName = displayName;
   }

   public Float getIndex() {
      return this.index;
   }

   public void setIndex(Float index) {
      this.index = index;
   }

   public Float getWeight() {
      return this.weight;
   }

   public void setWeight(Float weight) {
      this.weight = weight;
   }

   public Integer getIsHtml() {
      return this.isHtml;
   }

   public void setIsHtml(Integer isHtml) {
      this.isHtml = isHtml;
   }

   public Integer getIsSortable() {
      return this.isSortable;
   }

   public void setIsSortable(Integer isSortable) {
      this.isSortable = isSortable;
   }

   public Boolean getIsPseudo() {
      return this.isPseudo;
   }

   public void setIsPseudo(Boolean pseudo) {
      this.isPseudo = pseudo;
   }

   public Boolean getIsExportable() {
      return this.isExportable;
   }

   public void setIsExportable(Boolean exportable) {
      this.isExportable = exportable;
   }

   public Integer getIsIndicator() {
      return this.isIndicator;
   }

   public void setIsIndicator(Integer isIndicator) {
      this.isIndicator = isIndicator;
   }

   public JSONObject getJSONObject() throws JSONException {
      JSONObject obj = new JSONObject();

      try {
         obj.put("COLUMNNAME", this.getColumnName());
         obj.put("COLUMN_DISPLAY_TYPE", this.getColumnDisplayType());
         obj.put("COLUMN_TABLENAME", this.getColumnTableName());
         obj.put("CUSTOMEXPRESSION", this.getCustomExpression());
         obj.put("DISPLAY_NAME", this.getDisplayName());
         obj.put("INDEX", this.getIndex());
         obj.put("ISHTML", this.getIsHtml());
         obj.put("ISINDICATOR", this.getIsIndicator());
         obj.put("ISSORTABLE", this.getIsSortable());
         obj.put("IS_PSEUDO", this.getIsPseudo());
         obj.put("IS_EXPORTABLE", this.getIsExportable());
         obj.put("CONFIG_ID", this.getConfigId());
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting client table structure as JSONObject", (Throwable)var3);
      }

      return obj;
   }
}
