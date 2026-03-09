package com.manageengine.ads.fw.dbsync;

import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public abstract class Publisher {
   private JSONObject event;
   private static Long productId = CommonUtil.getProductId(CommonUtil.getProductName());
   private JSONObject currentRow;

   public abstract void addRow(Row var1) throws Exception;

   public abstract void addRow(Row var1, List<String> var2) throws Exception;

   public final JSONObject getEventToPublish() {
      JSONObject result = this.event;
      this.event = null;
      return result;
   }

   private final void createEvent() throws Exception {
      this.event = new JSONObject();
      this.event.put("PRODUCT_ID", productId);
      JSONArray rows = new JSONArray();
      this.event.put("ROWS", rows);
   }

   public final void createRow(String moduleName, int operation) throws Exception {
      if (this.event == null) {
         this.createEvent();
      }

      this.currentRow = new JSONObject();
      this.currentRow.put("MODULE_NAME", moduleName);
      this.currentRow.put("OPERATION", operation);
      this.currentRow.put("PUBLISHER_PRODUCT_TAG_NAME", CommonUtil.getProductTagName());
      this.currentRow.put("COLUMNS", new JSONArray());
   }

   public final void addColumn(String columnName, String value, String originalValue) throws Exception {
      JSONObject column = new JSONObject();
      column.put("NAME", columnName);
      column.put("VALUE", value);
      column.put("ORIGINAL_VALUE", originalValue);
      this.currentRow.accumulate("COLUMNS", column);
   }

   public final void addRowtoEvent() throws Exception {
      this.event.accumulate("ROWS", this.currentRow);
   }

   protected final int getEventRowCount() {
      if (this.event != null && this.event.has("ROWS")) {
         JSONArray row = this.event.getJSONArray("ROWS");
         return row.length();
      } else {
         return 0;
      }
   }
}
