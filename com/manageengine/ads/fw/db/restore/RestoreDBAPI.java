package com.manageengine.ads.fw.db.restore;

import com.manageengine.ads.fw.personalize.PersonalizeHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class RestoreDBAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile RestoreDBAPI instance = null;

   private RestoreDBAPI() {
   }

   public static RestoreDBAPI getInstance() {
      if (instance == null) {
         synchronized (RestoreDBAPI.class) {
            if (instance == null) {
               instance = new RestoreDBAPI();
            }
         }
      }

      return instance;
   }

   public String getRestoreHistory(HttpServletRequest request, HttpServletResponse response) {
      try {
         String tagName = request.getParameter("TAG_NAME");
         JSONObject dateFormat = PersonalizeHandler.getDateTimeFormat(request);
         if (tagName == null) {
            JSONObject restoreHistory = RestoreDBHandler.getAllRestoreHistory(dateFormat);
            CommonUtil.setResponseJSON(response, restoreHistory.toString());
         } else {
            JSONObject restoreHistory = RestoreDBHandler.getRestoreHistory(CommonUtil.getProductIdByTagName(tagName), dateFormat);
            CommonUtil.setResponseJSON(response, restoreHistory.toString());
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }

   public String retrieveBackup(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = new JSONObject(request.getParameter("RETRIEVE_BACKUP_PARAMS"));
         JSONObject dateFormat = PersonalizeHandler.getDateTimeFormat(request);
         JSONObject backupData = RestoreDBHandler.retrieveBackup(params, dateFormat);
         CommonUtil.setResponseJSON(response, backupData.toString());
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }

   public String restoreBackup(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = new JSONObject(request.getParameter("RESTORE_BACKUP_PARAMS"));
         JSONObject dateFormat = PersonalizeHandler.getDateTimeFormat(request);
         JSONObject result = RestoreDBHandler.restoreBackup(params, dateFormat);
         CommonUtil.setResponseJSON(response, result.toString());
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }
}
