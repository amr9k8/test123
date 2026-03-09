package com.manageengine.ads.fw.webhook;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class WebhookUtil {
   protected static final Logger LOGGER = Logger.getLogger("ADSLogger");

   public static void saveWebhookTemplate(JSONObject webhookDetails, JSONObject resultJson) {
      try {
         DataObject dataObj = CommonUtil.getPersistence().constructDataObject();
         webhookDetails.put("STATUS", 0);
         webhookDetails.put("CREATED_ON", System.currentTimeMillis());
         webhookDetails.put("LAST_MODIFIED", System.currentTimeMillis());
         WebhookTemplate template = new WebhookTemplate(webhookDetails);
         Row row = new Row("ADSWebhookTemplates");
         template.setRow(row);
         dataObj.addRow(row);
         DataAccess.fillGeneratedValues(dataObj);
         Long webhookId = (Long)row.get("WEBHOOK_ID");
         JSONArray jsonArray = webhookDetails.getJSONArray("PARAMS");

         for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject obj = (JSONObject)jsonArray.get(i);
            row = new Row("ADSWebhookParams");
            row.set("WEBHOOK_ID", webhookId);
            row.set("PARAM_NAME", obj.optString("NAME", null));
            row.set("PARAM_VALUE", obj.optString("VALUE", null));
            dataObj.addRow(row);
         }

         jsonArray = webhookDetails.getJSONArray("HEADERS");

         for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject obj = (JSONObject)jsonArray.get(i);
            row = new Row("ADSWebhookHeaders");
            row.set("WEBHOOK_ID", webhookId);
            row.set("HEADER_NAME", obj.optString("NAME", null));
            row.set("HEADER_VALUE", obj.optString("VALUE", null));
            dataObj.addRow(row);
         }

         CommonUtil.getPersistence().add(dataObj);
         webhookDetails.put("ID", webhookId);
         resultJson.put("webhookDetails", webhookDetails);
      } catch (Exception var10) {
         LOGGER.log(Level.INFO, "", (Throwable)var10);

         try {
            resultJson.put("eSTATUS", "ads.incident_workflow.error_occured");
         } catch (JSONException var9) {
            LOGGER.log(Level.INFO, "", (Throwable)var9);
         }
      }
   }

   public static boolean updateWebhookTemplate(JSONObject webhookDetails) {
      boolean isSuccess = true;

      try {
         webhookDetails.put("LAST_MODIFIED", System.currentTimeMillis());
         Long webhookId = webhookDetails.getLong("ID");
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSWebhookTemplates"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addJoin(
            new Join(Table.getTable("ADSWebhookTemplates"), Table.getTable("ADSWebhookParams"), new String[]{"WEBHOOK_ID"}, new String[]{"WEBHOOK_ID"}, 1)
         );
         query.addJoin(
            new Join(Table.getTable("ADSWebhookTemplates"), Table.getTable("ADSWebhookHeaders"), new String[]{"WEBHOOK_ID"}, new String[]{"WEBHOOK_ID"}, 1)
         );
         Criteria crit = new Criteria(Column.getColumn("ADSWebhookTemplates", "WEBHOOK_ID"), webhookId, 0);
         query.setCriteria(crit);
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         dataObj.deleteRows("ADSWebhookParams", new Criteria(Column.getColumn("ADSWebhookParams", "WEBHOOK_ID"), webhookId, 0));
         dataObj.deleteRows("ADSWebhookHeaders", new Criteria(Column.getColumn("ADSWebhookHeaders", "WEBHOOK_ID"), webhookId, 0));
         Row row = dataObj.getRow("ADSWebhookTemplates");
         WebhookTemplate template = new WebhookTemplate(webhookDetails);
         template.setRow(row);
         dataObj.updateRow(row);
         JSONArray jsonArray = webhookDetails.getJSONArray("PARAMS");

         for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject obj = (JSONObject)jsonArray.get(i);
            row = new Row("ADSWebhookParams");
            row.set("WEBHOOK_ID", webhookId);
            row.set("PARAM_NAME", obj.optString("NAME", null));
            row.set("PARAM_VALUE", obj.optString("VALUE", null));
            dataObj.addRow(row);
         }

         jsonArray = webhookDetails.getJSONArray("HEADERS");

         for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject obj = (JSONObject)jsonArray.get(i);
            row = new Row("ADSWebhookHeaders");
            row.set("WEBHOOK_ID", webhookId);
            row.set("HEADER_NAME", obj.optString("NAME", null));
            row.set("HEADER_VALUE", obj.optString("VALUE", null));
            dataObj.addRow(row);
         }

         CommonUtil.getPersistence().update(dataObj);
      } catch (Exception var11) {
         LOGGER.log(Level.INFO, "", (Throwable)var11);
         isSuccess = false;
      }

      return isSuccess;
   }

   public static boolean deleteWebhookTemplate(Long webhookId) {
      boolean isSuccess = true;

      try {
         DataObject dataObj = CommonUtil.getPersistence()
            .get("ADSWebhookTemplates", new Criteria(Column.getColumn("ADSWebhookTemplates", "WEBHOOK_ID"), webhookId, 0));
         dataObj.deleteRows("ADSWebhookTemplates", new Criteria(Column.getColumn("ADSWebhookTemplates", "WEBHOOK_ID"), webhookId, 0));
         CommonUtil.getPersistence().update(dataObj);
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
         isSuccess = false;
      }

      return isSuccess;
   }

   public static boolean startWebhookExecution(JSONObject template) {
      try {
         DataObject dataObj = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("ADSWebhookAudit");
         row.set("WEBHOOK_ID", template.getLong("ID"));
         row.set("START_TIME", System.currentTimeMillis());
         row.set("STATUS", 1);
         row.set("STATUS_MSG", "ads.incident_workflow.exec_status.executing");
         dataObj.addRow(row);
         DataAccess.fillGeneratedValues(dataObj);
         Long auditId = (Long)row.get("AUDIT_ID");
         CommonUtil.getPersistence().add(dataObj);
         WebhookExecuteAction task = new WebhookExecuteAction(template, auditId);
         WebhookExecutionHandler.getInstance().addTask(task, auditId);
         return true;
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "", (Throwable)var5);
         return false;
      }
   }
}
