package com.manageengine.ads.fw.incident.imworkflow;

import com.adventnet.persistence.Row;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IMDLink {
   Long linkId;
   Long sourceId;
   Long destinationId;
   Long templateId;
   String condition;
   protected static final Logger LOGGER = Logger.getLogger("ADSLogger");

   public void init(JSONObject linkJson) {
      try {
         this.linkId = linkJson.getLong("linkId");
         this.sourceId = linkJson.getLong("sourceId");
         this.destinationId = linkJson.getLong("destinationId");
         this.templateId = linkJson.getLong("templateId");
         this.condition = linkJson.optString("condition", null);
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public void init(Row row) {
      try {
         this.linkId = (Long)row.get("LINK_ID");
         this.sourceId = (Long)row.get("SRC_BLOCK_ID");
         this.destinationId = (Long)row.get("DEST_BLOCK_ID");
         this.templateId = (Long)row.get("TEMPLATE_ID");
         this.condition = (String)row.get("CONDITION");
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public Row addRow(Long templateId, JSONObject temp) {
      Row row = new Row("ADSIMDataLink");

      try {
         row.set("TEMPLATE_ID", templateId);
         row.set("SRC_BLOCK_ID", temp.get(this.sourceId.toString()));
         row.set("DEST_BLOCK_ID", temp.get(this.destinationId.toString()));
         row.set("CONDITION", this.condition);
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "", (Throwable)var5);
      }

      return row;
   }

   public JSONObject serializeToJson() {
      JSONObject returnJson = new JSONObject();

      try {
         returnJson.put("linkId", this.linkId);
         returnJson.put("sourceId", this.sourceId);
         returnJson.put("destinationId", this.destinationId);
         returnJson.put("templateId", this.templateId);
         returnJson.put("condition", this.condition);
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
      }

      return returnJson;
   }

   public Long getDestinationBlockId() {
      return this.destinationId;
   }

   public Long getSourceBlockId() {
      return this.sourceId;
   }

   public String getCondition() {
      return this.condition;
   }
}
