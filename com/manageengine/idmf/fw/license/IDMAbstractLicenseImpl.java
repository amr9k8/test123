package com.manageengine.idmf.fw.license;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.idmf.fw.directory.IDMAbstractDirectoryImpl;
import com.manageengine.idmf.fw.error.IDMErrorCode;
import com.manageengine.idmf.fw.error.IDMException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.IOUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public abstract class IDMAbstractLicenseImpl implements IDMLicenseInterface {
   public static Logger logger = Logger.getLogger(IDMAbstractDirectoryImpl.class.getName());

   @Override
   public JSONObject getCurrentLicenseDetails() {
      return null;
   }

   @Override
   public int getTotalUsersCount() {
      return 0;
   }

   @Override
   public int getActiveUsersCount() {
      return 0;
   }

   @Override
   public boolean allowAddUsers(int count) {
      return this.allowAddUsers(count, false);
   }

   @Override
   public boolean allowAddUsers(int count, boolean throwEx) {
      long maxUsers = this.getCurrentLicenseDetails().optLong("NO_OF_USERS", -1L);
      int totalUsersCount = this.getTotalUsersCount();
      if (maxUsers == -1L || maxUsers - totalUsersCount >= count) {
         return true;
      } else if (throwEx) {
         throw new IDMException(IDMErrorCode.USER_LIMIT_REACHED);
      } else {
         return false;
      }
   }

   @Override
   public JSONObject getLicenseExpirationAlertDetails() {
      JSONObject alertDetails = new JSONObject();

      try {
         DataObject alertDetailsDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFLicenseExpirationAlertDetails", (Criteria)null);
         if (alertDetailsDO.containsTable("IDMFLicenseExpirationAlertDetails")) {
            DBUtil.getRowAsJSON(alertDetailsDO.getFirstRow("IDMFLicenseExpirationAlertDetails"), alertDetails);
            boolean isConfigured = alertDetails.optBoolean("IS_COUNT_ALERT_ENABLED") || alertDetails.optBoolean("IS_EXPIRATION_ALERT_ENABLED");
            alertDetails.put("IS_CONFIGURED", isConfigured);
            alertDetails.put(
               "DAYS_TO_EXPIRE",
               alertDetails.has("DAYS_TO_EXPIRE")
                  ? new JSONArray(IOUtils.toString((InputStream)alertDetails.get("DAYS_TO_EXPIRE"), String.valueOf(StandardCharsets.UTF_8)))
                  : JSONObject.NULL
            );
            alertDetails.put(
               "LICENSE_COUNTS",
               alertDetails.has("LICENSE_COUNTS")
                  ? new JSONArray(IOUtils.toString((InputStream)alertDetails.get("LICENSE_COUNTS"), String.valueOf(StandardCharsets.UTF_8)))
                  : JSONObject.NULL
            );
         } else {
            alertDetails.put("IS_CONFIGURED", false);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return alertDetails;
   }

   @Override
   public JSONObject updateLicenseExpirationAlertDetails(JSONObject data) {
      JSONObject alertDetails = new JSONObject();

      try {
         JSONObject alertDetailsAttrs = data.getJSONObject("attributes");
         DataObject alertDetailsDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFLicenseExpirationAlertDetails", (Criteria)null);
         if (alertDetailsDO.containsTable("IDMFLicenseExpirationAlertDetails")) {
            Row alertDetailsRow = alertDetailsDO.getFirstRow("IDMFLicenseExpirationAlertDetails");
            IDMLicenseHandler.jsonToRow(alertDetailsRow, alertDetailsAttrs);
            alertDetailsDO.updateRow(alertDetailsRow);
            IDMLicenseHandler.updateAlertScheduler(alertDetailsRow);
         } else {
            Row alertDetailsRow = new Row("IDMFLicenseExpirationAlertDetails");
            IDMLicenseHandler.jsonToRow(alertDetailsRow, alertDetailsAttrs);
            alertDetailsDO.addRow(alertDetailsRow);
            JSONObject schedulerConfig = IDMLicenseHandler.createLicenseExpirationAlertScheduler();
            this.postUpdate(schedulerConfig);
         }

         CommonUtil.getPersistence(new boolean[0]).update(alertDetailsDO);
         alertDetails = this.getLicenseExpirationAlertDetails();
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }

      return alertDetails;
   }

   @Override
   public void sendLicenseAboutToExpireMail(JSONObject details) {
   }

   @Override
   public void sendLicenseExpiringTodayMail(JSONObject details) {
   }

   @Override
   public void sendLicenseExpiredMail(JSONObject details) {
   }

   @Override
   public void sendRemainingLicenseCountMail(JSONObject details) {
   }

   public void postUpdate(JSONObject data) {
   }
}
