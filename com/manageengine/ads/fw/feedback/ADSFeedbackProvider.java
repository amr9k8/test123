package com.manageengine.ads.fw.feedback;

import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class ADSFeedbackProvider {
   protected static Logger logger = Logger.getLogger("ADSLogger");

   public JSONObject getCustomFieldValues() {
      JSONObject fieldValues = new JSONObject();

      try {
         fieldValues.put("BUILD_NUMBER", CommonUtil.getBuildNumber());
         String customerID = CommonUtil.getCustomerId();
         fieldValues.put("CUSTOMER_ID", customerID == null ? "-" : customerID);
         String buildType = CommonUtil.getProductDetails().getProperty("product.build_type", "Standalone");
         fieldValues.put("BUILD_TYPE", buildType);
         String licenseType = LicenseManager.getLicenseCode();
         fieldValues.put("LICENSE_TYPE", licenseType);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception while getting custom fields:", (Throwable)var5);
      }

      return fieldValues;
   }

   public Boolean showRateUsAlert(boolean isTrial) {
      return !isTrial;
   }

   public String getLicenseComponentDetails(HttpServletRequest request) {
      return FeedbackUtil.getLicenseComponentDetails(request);
   }

   public boolean includeAdminFeedbackParams(boolean isAdmin) {
      return isAdmin;
   }
}
