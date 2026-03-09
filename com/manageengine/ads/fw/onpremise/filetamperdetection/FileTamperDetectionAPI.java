package com.manageengine.ads.fw.onpremise.filetamperdetection;

import com.manageengine.ads.fw.personalize.PersonalizeHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class FileTamperDetectionAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile FileTamperDetectionAPI instance = null;

   public static FileTamperDetectionAPI getInstance() {
      if (instance == null) {
         synchronized (FileTamperDetectionAPI.class) {
            if (instance == null) {
               instance = new FileTamperDetectionAPI();
            }
         }
      }

      return instance;
   }

   private FileTamperDetectionAPI() {
   }

   public String getFileTamperDetectionDetails(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject dateFormat = PersonalizeHandler.getDateTimeFormat(request);
         String reqAddr = CommonUtil.getClientIp(request);
         JSONObject fileTamperDetectionDetails = FileTamperDetectionUtil.getFileTamperDetectionDetails(dateFormat, reqAddr);
         CommonUtil.setResponseJSON(response, fileTamperDetectionDetails.toString());
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }

   public String instantScan(HttpServletRequest request, HttpServletResponse response) {
      try {
         FileTamperDetectionUtil.instantScan();
         JSONObject scanStatus = new JSONObject();
         scanStatus.put("sSTATUS", "Success");
         CommonUtil.setResponseJSON(response, scanStatus.toString());
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return null;
   }

   public String retrieveFileData(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = new JSONObject(request.getParameter("RETRIEVE_TABLE_PARAMS"));
         JSONObject tableData = FileTamperDetectionUtil.retrieveFileData(params);
         CommonUtil.setResponseJSON(response, tableData.toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return null;
   }

   public String includeForScan(HttpServletRequest request, HttpServletResponse response) {
      try {
         Long fileId = Long.parseLong(request.getParameter("FILE_ID"));
         String includeStatus = FileTamperDetectionUtil.includeForScan(fileId);
         JSONObject status = new JSONObject();
         if (includeStatus.equalsIgnoreCase("Success")) {
            status.put("sSTATUS", includeStatus);
         } else {
            status.put("eSTATUS", "ads.admin.product_settings.file_tamper_detection.status.failure.include_scan");
         }

         CommonUtil.setResponseJSON(response, status.toString());
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }

   public String restrictFileExecution(HttpServletRequest request, HttpServletResponse response) {
      try {
         Long fileId = Long.parseLong(request.getParameter("FILE_ID"));
         String restrictStatus = FileTamperDetectionUtil.restrictFileExecution(fileId);
         JSONObject status = new JSONObject();
         if (restrictStatus.equalsIgnoreCase("Success")) {
            status.put("sSTATUS", restrictStatus);
         } else {
            status.put("eSTATUS", "ads.admin.product_settings.file_tamper_detection.status.failure.restrict_execution");
         }

         CommonUtil.setResponseJSON(response, status.toString());
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }

   public String restrictExternalAccess(HttpServletRequest request, HttpServletResponse response) {
      try {
         String restrictStatus = FileTamperDetectionUtil.restrictExternalAccess(true);
         JSONObject status = new JSONObject();
         if (restrictStatus.equalsIgnoreCase("Success")) {
            status.put("sSTATUS", restrictStatus);
         }

         CommonUtil.setResponseJSON(response, status.toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return null;
   }

   public String getScanSchedulerSettings(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject dateFormat = PersonalizeHandler.getDateTimeFormat(request);
         JSONObject scanSchedulerDetails = FileTamperDetectionUtil.getScanSchedulerSettings(dateFormat);
         CommonUtil.setResponseJSON(response, scanSchedulerDetails.toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return null;
   }

   public String updateScanSchedulerSettings(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = JSONUtil.convertRequestToJSON(request);
         FileTamperDetectionUtil.updateScanSchedulerSettings(params);
         JSONObject scheduleStatus = new JSONObject();
         scheduleStatus.put("sSTATUS", "Success");
         CommonUtil.setResponseJSON(response, scheduleStatus.toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return null;
   }

   public String getTamperedStatus(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject threatStatus = new JSONObject();
         HttpSession session = request.getSession();
         if (session.getAttribute("tamperedAlertShown") == null) {
            session.setAttribute("tamperedAlertShown", "true");
            threatStatus = FileTamperDetectionUtil.getTamperedStatus();
         } else {
            threatStatus.put("IS_ALERT_SHOWN", true);
         }

         CommonUtil.setResponseJSON(response, threatStatus.toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return null;
   }
}
