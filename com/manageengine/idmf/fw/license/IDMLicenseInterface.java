package com.manageengine.idmf.fw.license;

import org.json.JSONObject;

public interface IDMLicenseInterface {
   JSONObject getCurrentLicenseDetails();

   int getTotalUsersCount();

   int getActiveUsersCount();

   boolean allowAddUsers(int var1);

   boolean allowAddUsers(int var1, boolean var2);

   JSONObject getLicenseExpirationAlertDetails();

   JSONObject updateLicenseExpirationAlertDetails(JSONObject var1);

   void sendLicenseAboutToExpireMail(JSONObject var1);

   void sendLicenseExpiringTodayMail(JSONObject var1);

   void sendLicenseExpiredMail(JSONObject var1);

   void sendRemainingLicenseCountMail(JSONObject var1);
}
