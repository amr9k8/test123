package com.manageengine.ads.fw.license.promotion;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class LicensePromotionAPI {
   private static Logger out = Logger.getLogger("ADSLayoutLogger");
   private static volatile LicensePromotionAPI instance = null;

   private LicensePromotionAPI() {
   }

   public static LicensePromotionAPI getInstance() {
      if (instance == null) {
         synchronized (LicensePromotionAPI.class) {
            if (instance == null) {
               instance = new LicensePromotionAPI();
            }
         }
      }

      return instance;
   }

   public String setStatus(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         DataObject dO = CommonUtil.getPersistence().get("ADSLicPromotionParams", (Criteria)null);
         if (!dO.isEmpty()) {
            Row r = dO.getRow("ADSLicPromotionParams");
            String status = params.optString("REJECT_TYPE", null);
            if (!status.equals("0")) {
               r.set("REMINDER_STATUS", false);
               r.set("IS_ENABLED", false);
            } else {
               DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
               Date date = new Date();
               Long skipDateFrequency = (Long)r.get("REMINDER_DAYS");
               Long setDate = date.getTime() + TimeUnit.MILLISECONDS.convert(skipDateFrequency, TimeUnit.DAYS);
               r.set("REMINDER_DATE", dateFormat.format(new Date(setDate)));
               r.set("REMINDER_STATUS", false);
            }

            dO.updateRow(r);
            CommonUtil.getPersistence().update(dO);
         }
      } catch (Exception var11) {
         out.log(Level.INFO, " ", (Throwable)var11);
      }

      return null;
   }

   public String getLicensePromotionDetails(HttpServletRequest request, HttpServletResponse response) {
      try {
         boolean isParentApp = Boolean.parseBoolean(request.getParameter("IS_PARENT_APP"));
         JSONObject promotionDetails = new JSONObject();
         promotionDetails.put("PROMOTION_COMPONENTS", LicensePromotionHandler.getComplementaryComponents(isParentApp));
         CommonUtil.setResponseText(response, promotionDetails.toString());
      } catch (Exception var5) {
         out.log(Level.INFO, "", (Throwable)var5);
      }

      return null;
   }

   public String applyComplementaryLicForUnAppliedComponents(HttpServletRequest request, HttpServletResponse response) {
      JSONObject status = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject appliedComponentList = LicensePromotionHandler.applyComplementaryLicForUnAppliedComponents();
         JSONObject licenseStatus = LicensePromotionHandler.formatComplementaryLicStatus(appliedComponentList, rb);
         if (licenseStatus.has("SUCCESS_COMPONENTS")) {
            if (licenseStatus.has("FAILED_COMPONENTS")) {
               status.put("wSTATUS", rb.getString("ads.header.tab_component.license.complementary.partially_applied_complementary_lic"));
               status.put("LICENSE_NOT_APPLIED", licenseStatus.getJSONArray("FAILED_COMPONENTS"));
               status.put("SUCCESS_COMPONENTS", licenseStatus.getJSONArray("SUCCESS_COMPONENTS"));
            } else {
               status.put("sSTATUS", rb.getString("ads.header.tab_component.license.complementary.successfully_applied_complementary_lic"));
            }
         } else {
            status.put("eSTATUS", rb.getString("ads.header.tab_component.license.complementary.failed_to_apply_complementary_lic"));
            if (licenseStatus.has("FAILED_COMPONENTS")) {
               status.put("LICENSE_NOT_APPLIED", licenseStatus.getJSONArray("FAILED_COMPONENTS"));
            }
         }

         CommonUtil.setResponseText(response, status.toString());
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }

      return null;
   }
}
