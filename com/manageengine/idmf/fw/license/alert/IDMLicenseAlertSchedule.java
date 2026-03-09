package com.manageengine.idmf.fw.license.alert;

import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.license.IDMLicenseInterface;
import com.manageengine.idmf.fw.scheduler.impl.IDMAbstractScheduleOperationsImpl;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMLicenseAlertSchedule extends IDMAbstractScheduleOperationsImpl {
   private static Logger logger = Logger.getLogger(IDMLicenseAlertSchedule.class.getName());

   public IDMLicenseAlertSchedule(Long jobID) {
      super(jobID);
   }

   @Override
   public void onSchedule() {
      try {
         IDMLicenseInterface licenseInterface = IDMAPIFactory.getLicenseImpl();
         JSONObject licenseAlertDetails = licenseInterface.getLicenseExpirationAlertDetails();
         JSONObject licenseDetails = licenseInterface.getCurrentLicenseDetails();
         if (licenseAlertDetails.optBoolean("IS_COUNT_ALERT_ENABLED")) {
            long noOfUsers = licenseDetails.getLong("NO_OF_USERS");
            if (noOfUsers != -1L) {
               long remainingLicenseCount = noOfUsers - licenseDetails.getInt("TOTAL_USERS_COUNT");
               JSONArray remainingLicenseCountArray = licenseAlertDetails.getJSONArray("LICENSE_COUNTS");

               for (int i = 0; i < remainingLicenseCountArray.length(); i++) {
                  long count = remainingLicenseCountArray.getInt(i);
                  if (remainingLicenseCount <= count) {
                     JSONObject details = new JSONObject();
                     details.put("PURCHASED_LICENSE_COUNT", noOfUsers);
                     details.put("CONSUMED_LICENSE_COUNT", licenseDetails.getInt("TOTAL_USERS_COUNT"));
                     details.put("REMAINING_LICENSE_COUNT", remainingLicenseCount);
                     details.put("THERSHOLD_VALUE", count);
                     details.put("ADMIN_EMAILS", licenseAlertDetails.getString("ADMIN_EMAILS"));
                     licenseInterface.sendRemainingLicenseCountMail(details);
                     break;
                  }
               }
            }
         }

         if (licenseAlertDetails.optBoolean("IS_EXPIRATION_ALERT_ENABLED")) {
            JSONObject details = new JSONObject();
            details.put("ADMIN_EMAILS", licenseAlertDetails.getString("ADMIN_EMAILS"));
            if (licenseDetails.getLong("EXPIRYTIME") == -1L) {
               return;
            }

            long remainingDays = TimeUtil.getDaysDifference(System.currentTimeMillis(), licenseDetails.getLong("EXPIRYTIME"));
            JSONArray remainingDaysArray = licenseAlertDetails.getJSONArray("DAYS_TO_EXPIRE");
            ArrayList<Integer> remainingDaysList = new ArrayList<>();

            for (int ix = 0; ix < remainingDaysArray.length(); ix++) {
               remainingDaysList.add(remainingDaysArray.getInt(ix));
            }

            if (remainingDays > 0L) {
               Iterator var17 = remainingDaysList.iterator();

               while (var17.hasNext()) {
                  long days = ((Integer)var17.next()).intValue();
                  if (remainingDays <= days) {
                     details.put("REMAINING_DAYS", remainingDays);
                     licenseInterface.sendLicenseAboutToExpireMail(details);
                     break;
                  }
               }
            } else if (remainingDaysList.contains(0)) {
               if (remainingDays < 0L) {
                  licenseInterface.sendLicenseExpiredMail(details);
               } else {
                  licenseInterface.sendLicenseExpiringTodayMail(details);
               }
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Error occurred in license expiration alert job : " + var13.getMessage(), (Throwable)var13);
      }
   }
}
