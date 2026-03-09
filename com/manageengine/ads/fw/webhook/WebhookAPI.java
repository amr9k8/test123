package com.manageengine.ads.fw.webhook;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class WebhookAPI {
   protected static final Logger LOGGER = Logger.getLogger("ADSLogger");
   private static volatile WebhookAPI instance = null;

   public static WebhookAPI getInstance() {
      if (instance == null) {
         synchronized (WebhookAPI.class) {
            if (instance == null) {
               instance = new WebhookAPI();
            }
         }
      }

      return instance;
   }

   public String saveWebhookTemplate(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject webhookDetails = new JSONObject(request.getParameter("webhookDetails"));
      webhookDetails.put("ID", -1L);
      webhookDetails.put("USER_ID", AuthUtil.getUserCredential().getUserId());
      JSONObject resultJSON = new JSONObject();
      WebhookUtil.saveWebhookTemplate(webhookDetails, resultJSON);
      CommonUtil.setResponseJSON(response, resultJSON.toString());
      return null;
   }

   public String updateWebhookTemplate(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject webhookDetails = new JSONObject(request.getParameter("webhookDetails"));
      JSONObject resultJSON = new JSONObject();
      boolean isSuccess = WebhookUtil.updateWebhookTemplate(webhookDetails);
      if (!isSuccess) {
         resultJSON.put("eSTATUS", "ads.incident_workflow.error_occured");
      }

      CommonUtil.setResponseJSON(response, resultJSON.toString());
      return null;
   }

   public String deleteWebhookTemplate(HttpServletRequest request, HttpServletResponse response) throws Exception {
      Long webhookId = Long.parseLong(request.getParameter("webhookId"));
      JSONObject resultJSON = new JSONObject();
      boolean isSuccess = WebhookUtil.deleteWebhookTemplate(webhookId);
      if (!isSuccess) {
         resultJSON.put("eSTATUS", "ads.incident_workflow.error_occured");
      }

      CommonUtil.setResponseJSON(response, resultJSON.toString());
      return null;
   }
}
