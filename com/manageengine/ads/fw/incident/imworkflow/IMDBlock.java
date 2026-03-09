package com.manageengine.ads.fw.incident.imworkflow;

import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.incident.imworkflow.actions.IMBlockAction;
import com.manageengine.ads.fw.webhook.WebhookTemplate;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IMDBlock {
   protected static final Logger LOGGER = Logger.getLogger("ADSLogger");
   Long dBlockId;
   Long templateId;
   String dBlockName;
   String dBlockDescription;
   Long blockId;
   String posX;
   String posY;
   JSONObject inputDetails;
   String blockHandler;

   public void init(JSONObject dBlockJson) {
      try {
         this.dBlockId = dBlockJson.getLong("dBlockId");
         this.templateId = dBlockJson.getLong("templateId");
         this.dBlockName = dBlockJson.optString("dBlockName", null);
         this.dBlockDescription = dBlockJson.optString("dBlockDescription", null);
         this.blockId = dBlockJson.getLong("blockId");
         this.posX = dBlockJson.optString("posX", null);
         this.posY = dBlockJson.optString("posY", null);
         this.inputDetails = dBlockJson.getJSONObject("inputDetails");
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public void init(Row row, Boolean isCopy, ADSResourceBundle rb) {
      this.init(row, isCopy, rb, true);
   }

   public void init(Row row, Boolean isCopy, ADSResourceBundle rb, boolean is_default) {
      try {
         this.dBlockId = (Long)row.get("DATA_BLOCK_ID");
         this.templateId = (Long)row.get("TEMPLATE_ID");
         if (is_default) {
            this.dBlockName = rb.getString((String)row.get("DATA_BLOCK_NAME"));
         } else {
            this.dBlockName = (String)row.get("DATA_BLOCK_NAME");
         }

         this.dBlockDescription = (String)row.get("DESCRIPTION");
         this.blockId = (Long)row.get("BLOCK_ID");
         this.posX = (String)row.get("POS_X");
         this.posY = (String)row.get("POS_Y");
         this.inputDetails = IMUtil.getDataBlockInputJson(this.dBlockId, isCopy, rb);
      } catch (Exception var6) {
         LOGGER.log(Level.INFO, "", (Throwable)var6);
      }
   }

   public Row addRow(Long templateId) {
      Row row = new Row("ADSIMDataBlock");

      try {
         row.set("TEMPLATE_ID", templateId);
         row.set("DATA_BLOCK_NAME", this.dBlockName);
         row.set("DESCRIPTION", this.dBlockDescription);
         row.set("BLOCK_ID", this.blockId);
         row.set("POS_X", this.posX);
         row.set("POS_Y", this.posY);
      } catch (Exception var4) {
         LOGGER.log(Level.INFO, "", (Throwable)var4);
      }

      return row;
   }

   public void updateRow(Row row) {
      try {
         row.set("DATA_BLOCK_NAME", this.dBlockName);
         row.set("DESCRIPTION", this.dBlockDescription);
         row.set("POS_X", this.posX);
         row.set("POS_Y", this.posY);
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public JSONObject serializeToJson(ADSResourceBundle rb) {
      JSONObject returnJson = new JSONObject();

      try {
         returnJson.put("dBlockId", this.dBlockId);
         returnJson.put("templateId", this.templateId);
         returnJson.put("dBlockName", this.dBlockName);
         returnJson.put("dBlockDescription", this.dBlockDescription);
         returnJson.put("blockId", this.blockId);
         returnJson.put("posX", this.posX);
         returnJson.put("posY", this.posY);
         JSONObject dBlock = IMCacheManager.getInstance().getBlock(this.blockId);
         boolean isWebhook = dBlock.getBoolean("IS_WEBHOOK");
         returnJson.put("IS_WEBHOOK", isWebhook);
         returnJson.put("imgClass", dBlock.optString("IMG_CLASS", null));
         returnJson.put("IS_DECISION", dBlock.getBoolean("IS_DECISION"));
         returnJson.put("inputDetails", IMUtil.getBlockTypeInputs(dBlock.getLong("TYPE"), false, this.inputDetails));
         if (isWebhook) {
            Long webhookId = Long.parseLong(this.inputDetails.get("webhookId").toString());
            WebhookTemplate webhookTemplate = new WebhookTemplate(webhookId);
            returnJson.put("WEBHOOK_DETAILS", webhookTemplate.serializeToJson());
         } else {
            returnJson.put("WEBHOOK_DETAILS", new JSONObject());
         }

         returnJson.put("action", rb.getString(dBlock.optString("NAME", null)));
         returnJson.put("blockTypeId", dBlock.getLong("TYPE"));
      } catch (Exception var7) {
         LOGGER.log(Level.INFO, "", (Throwable)var7);
      }

      return returnJson;
   }

   public Properties executeBlock(Long executionId, HashMap inputDetails, Long createdBy) {
      Properties status = new Properties();

      try {
         JSONObject imBlockObject = IMCacheManager.getInstance().getBlock(this.blockId);
         String blockHandler = (String)imBlockObject.get("BLOCK_HANDLER_CLASS");
         Class blockHandlerClass = Class.forName(blockHandler);
         IMBlockAction imBlockAction = (IMBlockAction)blockHandlerClass.newInstance();
         status = imBlockAction.executeBlock(this.dBlockName, executionId, inputDetails, createdBy);
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "", (Throwable)var9);
      }

      return status;
   }

   public Long getDBlockId() {
      return this.dBlockId;
   }

   public Long getBlockId() {
      return this.blockId;
   }

   public Long getBlockTypeId() throws Exception {
      return IMCacheManager.getInstance().getBlock(this.blockId).getLong("TYPE");
   }

   public String getDBlockName() {
      return this.dBlockName;
   }

   public JSONObject getInputDetails() {
      return this.inputDetails;
   }
}
