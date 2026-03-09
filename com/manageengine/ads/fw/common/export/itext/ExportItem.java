package com.manageengine.ads.fw.common.export.itext;

import com.manageengine.ads.fw.common.export.itext.datasource.DataSource;
import org.json.JSONObject;

public class ExportItem {
   private String title;
   private String type;
   private JSONObject params;
   private DataSource dataSource;
   private Boolean isIndexNeeded = true;
   private Boolean isCustomDesign = false;

   public String getTitle() {
      return this.title;
   }

   public void setTitle(String title) {
      this.title = title;
   }

   public String getType() {
      return this.type;
   }

   public void setType(String type) {
      this.type = type;
   }

   public JSONObject getParams() {
      return this.params;
   }

   public void setParams(JSONObject params) {
      this.params = params;
   }

   public DataSource getDataSource() {
      return this.dataSource;
   }

   public void setDataSource(DataSource dataSource) {
      this.dataSource = dataSource;
   }

   public Boolean isIndexNeeded() {
      return this.isIndexNeeded;
   }

   public void setIndexNeeded(Boolean isIndexNeeded) {
      this.isIndexNeeded = isIndexNeeded;
   }

   public Boolean isCustomDesign() {
      return this.isCustomDesign;
   }

   public void setCustomDesign(Boolean isCustomDesign) {
      this.isCustomDesign = isCustomDesign;
   }
}
