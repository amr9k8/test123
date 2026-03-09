package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.webhook.WebhookTemplate;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import org.json.JSONObject;

public class IMHttpRequest extends IMBlockAction {
   @Override
   protected void execute(HashMap input, Properties status) {
      try {
         JSONObject webhookTemplate = (JSONObject)input.get("webhookId");
         WebhookTemplate template = new WebhookTemplate(webhookTemplate);
         HashMap result = template.executeWebhookTemplate();
         if ((Boolean)result.get("isSuccess")) {
            status.put("status", "true");
            if ((Boolean)result.get("showResponse")) {
               this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.response", new String[]{(String)result.get("response")}));
            }

            this.addExecutionAudit(2, rb.getString("ads.incident_workflow.http_request_initiated"));
         } else {
            status.put("status", "false");
            if ((Boolean)result.get("showResponse")) {
               this.addExecutionAudit(3, rb.handleGetObject("ads.incident_workflow.response", new String[]{(String)result.get("response")}));
            }

            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.http_failed"));
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
         status.put("status", "false");
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.http_failed"));
      }
   }
}
