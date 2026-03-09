package com.manageengine.ads.fw.webhook;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class WebhookExecuteAction implements Runnable {
   protected static final Logger LOGGER = Logger.getLogger("ADSLogger");
   private JSONObject webhookTemplate = null;
   private Long auditId = null;
   private Boolean isCompleted;

   public WebhookExecuteAction(JSONObject webhookTemplate, Long auditId) {
      this.webhookTemplate = webhookTemplate;
      this.auditId = auditId;
      this.isCompleted = false;
   }

   @Override
   public void run() {
      WebhookTemplate webhookTemplate = new WebhookTemplate(this.webhookTemplate);
      HashMap result = webhookTemplate.executeWebhookTemplate();
      if ((Boolean)result.get("isSuccess")) {
         this.updateAudit(3, "ads.incident_workflow.error_occured");
      } else {
         this.updateAudit(2, (String)result.get("response"));
      }

      WebhookExecutionHandler.getInstance().removeTask(this.auditId);
      this.isCompleted = true;
   }

   public Boolean getIsCompleted() {
      return this.isCompleted;
   }

   private void updateAudit(int status, String statusMsg) {
      try {
         DataObject dataObj = CommonUtil.getPersistence()
            .get("ADSWebhookAudit", new Criteria(Column.getColumn("ADSWebhookAudit", "AUDIT_ID"), this.auditId, 0));
         Row row = dataObj.getRow("ADSWebhookAudit");
         row.set("STATUS", status);
         row.set("STATUS_MSG", statusMsg);
         dataObj.updateRow(row);
         CommonUtil.getPersistence().update(dataObj);
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "", (Throwable)var5);
      }
   }
}
