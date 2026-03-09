package com.manageengine.ads.fw.feedback;

import com.manageengine.ads.fw.util.BonitasUpload;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.CompressLogFiles;
import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class FeedbackAPI {
   protected static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile FeedbackAPI instance = null;

   public static FeedbackAPI getInstance() {
      if (instance == null) {
         synchronized (FeedbackAPI.class) {
            if (instance == null) {
               instance = new FeedbackAPI();
            }
         }
      }

      return instance;
   }

   public String attachLogs(HttpServletRequest request, HttpServletResponse response) {
      JSONObject status = new JSONObject();
      boolean isZipped = false;
      boolean isUploaded = false;

      try {
         String homeDir = System.getProperty("server.dir");
         String zipDir = homeDir + File.separator + "logs" + File.separator + "archive";
         String zipLogs = CompressLogFiles.compress(homeDir, zipDir);
         String fromAddress = request.getParameter("FROM_ADDRESS");
         String mailContent = "UPLOAD_LOGS";
         String logsURL = "";
         if (zipLogs != null) {
            isZipped = true;

            try {
               logsURL = BonitasUpload.uploadFilesToBonitas(fromAddress, "", zipDir + File.separator + zipLogs, mailContent, false);
               isUploaded = true;
            } catch (Exception var13) {
               logger.log(Level.INFO, "Exception while uploading files to Bonitas: ", (Throwable)var13);
            }
         }

         if (!isZipped) {
            status.put("eSTATUS", "ads.feedback.logs_not_zipped");
         } else if (!isUploaded) {
            status.put("eSTATUS", "ads.feedback.logs_not_uploaded");
         } else {
            status.put("sSTATUS", "ads.feedback.logs_upload_success");
            status.put("logsURL", logsURL);
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception while processing attachLogs: ", (Throwable)var14);
      }

      CommonUtil.setResponseText(response, status.toString());
      return null;
   }

   public String getFeedbackStatus(HttpServletRequest request, HttpServletResponse response) {
      JSONObject stats = new JSONObject();

      try {
         String feedbackDetails = request.getParameter("feedbackDetails") != null ? request.getParameter("feedbackDetails") : new JSONObject().toString();
         JSONObject feedbackParams = new JSONObject(feedbackDetails);
         stats = FeedbackHandler.getFeedbackStatus(feedbackParams);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in action while getting feedback status:", (Throwable)var6);
      }

      CommonUtil.setResponseText(response, stats.toString());
      return null;
   }

   public String updateFeedbackSettings(HttpServletRequest request, HttpServletResponse response) {
      JSONObject status = null;

      try {
         String feedbackDetails = request.getParameter("feedbackDetails") != null ? request.getParameter("feedbackDetails") : new JSONObject().toString();
         JSONObject feedbackParams = new JSONObject(feedbackDetails);
         status = FeedbackHandler.updateFeedbackSettings(feedbackParams);
         CommonUtil.setResponseText(response, status.toString());
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in action while updating feedback status:", (Throwable)var6);
      }

      return null;
   }

   public String checkConnectivity(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject status = new JSONObject();
         String site = FeedbackUtil.getFeedbackParams().getString("SUPPORT_FORM_URL");
         if (FeedbackUtil.checkConnection(site)) {
            status.put("sSTATUS", "ads.feedback.site_connectivity_available");
         } else {
            status.put("eSTATUS", "ads.feedback.site_connectivity_unavailable");
         }

         CommonUtil.setResponseText(response, status.toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in checkConnectivity:", (Throwable)var5);
      }

      return null;
   }

   public String getProductDetails(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject details = new JSONObject();
         details.put("PRODUCT_SETTINGS", FeedbackUtil.getFeedbackProductDetails());
         CommonUtil.setResponseText(response, details.toString());
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while getting product details: ", (Throwable)var4);
      }

      return null;
   }

   public String submitForm(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject status = FeedbackHandler.submitForm(request);
         CommonUtil.setResponseText(response, status.toString());
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while submitting feedback form:", (Throwable)var4);
      }

      return null;
   }

   public String submitTalkBack(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject status = FeedbackHandler.submitTalkback(request);
         CommonUtil.setResponseText(response, status.toString());
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while submitting feedback form:", (Throwable)var4);
      }

      return null;
   }

   public String loadTalkBack(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject hiddenFields = FeedbackUtil.getCustomFields();
         CommonUtil.setResponseText(response, hiddenFields.toString());
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while submitting feedback form:", (Throwable)var4);
      }

      return null;
   }
}
