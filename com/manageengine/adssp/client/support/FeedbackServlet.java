package com.manageengine.adssp.client.support;

import com.manageengine.ads.fw.feedback.FeedbackHandler;
import com.manageengine.ads.fw.feedback.FeedbackUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class FeedbackServlet {
   private static Logger logger = Logger.getLogger(FeedbackServlet.class.getName());
   private static volatile FeedbackServlet instance = null;

   public static FeedbackServlet getInstance() {
      if (instance == null) {
         synchronized (FeedbackServlet.class) {
            if (instance == null) {
               instance = new FeedbackServlet();
            }
         }
      }

      return instance;
   }

   private FeedbackServlet() {
   }

   public void attachLogs(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         JSONObject feedbackParams = new JSONObject();
         feedbackParams.put("FROM_ADDRESS", request.getParameter("FROM_ADDRESS"));
         feedbackParams.put("MAIL_CONTENT", request.getParameter("MAIL_CONTENT"));
         status = FeedbackHandler.attachLogs(feedbackParams);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception while processing attachLogs: ", (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void getFeedbackStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject stats = new JSONObject();

      try {
         String feedbackDetails = request.getParameter("feedbackDetails") != null ? request.getParameter("feedbackDetails") : "{}";
         JSONObject feedbackParams = new JSONObject(feedbackDetails);
         stats = FeedbackHandler.getFeedbackStatus(feedbackParams);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in action while getting feedback status:", (Throwable)var6);
      }

      CommonUtil.setResponseJSON(response, stats.toString());
   }

   public void updateFeedbackSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String feedbackDetails = request.getParameter("feedbackDetails") != null ? request.getParameter("feedbackDetails") : "{}";
         JSONObject feedbackParams = new JSONObject(feedbackDetails);
         JSONObject status = FeedbackHandler.updateFeedbackSettings(feedbackParams);
         CommonUtil.setResponseJSON(response, status.toString());
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in action while updating feedback status:", (Throwable)var6);
      }
   }

   public void checkConnectivity(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject status = new JSONObject();
         String site = FeedbackUtil.getFeedbackParams(new String[]{"SUPPORT_FORM_URL"}).optString("SUPPORT_FORM_URL");
         if (FeedbackUtil.checkConnection(site)) {
            status.put("sSTATUS", "ads.feedback.site_connectivity_available");
         } else {
            status.put("eSTATUS", "ads.feedback.site_connectivity_unavailable");
         }

         CommonUtil.setResponseJSON(response, status.toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in checkConnectivity:", (Throwable)var5);
      }
   }

   public void submitForm(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject status = FeedbackHandler.submitForm(request);
         CommonUtil.setResponseJSON(response, status.toString());
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while submitting feedback form:", (Throwable)var4);
      }
   }

   public void submitTalkBack(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject status = FeedbackHandler.submitTalkback(request);
         CommonUtil.setResponseJSON(response, status.toString());
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while submitting feedback form:", (Throwable)var4);
      }
   }

   public void loadTalkBack(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject hiddenFields = FeedbackUtil.getCustomFields();
         CommonUtil.setResponseJSON(response, hiddenFields.toString());
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while submitting feedback form:", (Throwable)var4);
      }
   }
}
