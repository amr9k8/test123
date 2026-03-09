package com.manageengine.ads.fw.license;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.license.promotion.LicensePromotionHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetUtil;
import com.manageengine.ads.fw.onpremise.securityhardening.SecurityHardeningHandler;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class LicenseAPI {
   private Logger logger = Logger.getLogger("ADSLogger");
   private static volatile LicenseAPI instance = null;

   protected LicenseAPI() {
   }

   public static LicenseAPI getInstance() {
      if (instance == null) {
         synchronized (LicenseAPI.class) {
            if (instance == null) {
               instance = new LicenseAPI();
            }
         }
      }

      return instance;
   }

   public String loadLicenseStatus(HttpServletRequest request, HttpServletResponse response) throws IOException {
      response.setContentType("application/json");
      PrintWriter out = response.getWriter();
      out.print(LicenseHandler.processLicenseDetails(request).toString());
      return null;
   }

   public String getLicenseDetails(HttpServletRequest request, HttpServletResponse response) {
      JSONObject licenseDetails = new JSONObject();

      try {
         licenseDetails.put("LICENSE_DETAILS", LicenseManager.getLicenseDetails());
         licenseDetails.put("BUILD_TYPE", CommonUtil.getProductDetails().getProperty("product.build_type", "Standalone"));
         licenseDetails.put(
            "IS_SECURITY_ALERT_ENABLED",
            FeatureUtil.isFeatureEnabled("SECURITY_HARDENING") && SecurityHardeningHandler.getSecurityHardeningParams().optBoolean("IS_LICENSE_BANNER_ENABLED")
         );
         CommonUtil.setResponseText(response, licenseDetails.toString());
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return null;
   }

   public String upgradeLicense(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestParams = null;
      JSONObject fileJson = null;
      File file = null;

      try {
         try {
            List requestItem = null;
            requestParams = ServletRequestHandler.getMultipartRequestParamters(request);
            fileJson = requestParams.has("REQUEST_ITEMS")
               ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "LICENSE_FILE")
               : FileUtil.getFileFromRequest(request, "LICENSE_FILE");
         } catch (Exception var7) {
            var7.printStackTrace();
         }

         return this.upgradeLicense(request, response, requestParams.getJSONObject("REQUEST_PARAMS"), fileJson);
      } catch (JSONException var8) {
         var8.printStackTrace();
         return null;
      }
   }

   public String upgradeLicense(HttpServletRequest request, HttpServletResponse response, JSONObject requestParams, JSONObject browsedLicense) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject status = new JSONObject();
      JSONObject existingLicenseDetails = LicenseManager.getLicenseDetails();
      JSONArray complementaryProducts = new JSONArray();

      try {
         String componentsList = LicenseHandler.upgrade(browsedLicense);
         if (componentsList != null) {
            JSONArray successComponents = new JSONArray(componentsList);
            JSONArray successComponentNames = LicenseHandler.getComponentNames(successComponents, false);
            status.put("sSTATUS", rb.getString("ads.header.tab_component.license.upgraded_success"));
            if (successComponentNames.toString().contains(CommonUtil.getProductDisplayName())) {
               LicensePromotionHandler.updatePromotionComponents(true, existingLicenseDetails);
               LicenseManager.resetSentExpiryMail();
               LicensePromotionHandler.updateLicenseAppliedStatus(successComponents, true);
               status.put("SUCCESS_COMPONENTS_MSG", LicenseHandler.messageConvertion(rb, successComponents, true));
               complementaryProducts = LicensePromotionHandler.getComplementaryComponents(CommonUtil.convertProductIDstoNames(successComponents), true);
            }
         } else {
            status.put("eSTATUS", rb.getString("ads.header.tab_component.license.invalid_component_license"));
         }
      } catch (Exception var17) {
         Exception e = var17;

         try {
            JSONObject exception = new JSONObject(e.getMessage());
            if (exception.has("FAILED_COMPONENTS_DETAILS")) {
               if (exception.has("SUCCESS_COMPONENTS")) {
                  boolean isBDLicense = false;
                  JSONArray successComponents = exception.getJSONArray("SUCCESS_COMPONENTS");
                  JSONArray successComponentsNames = LicenseHandler.getComponentNames(successComponents, false);
                  if (successComponentsNames != null && successComponentsNames.toString().contains(CommonUtil.getProductDisplayName())) {
                     isBDLicense = true;
                     LicensePromotionHandler.updatePromotionComponents(true, existingLicenseDetails);
                     LicenseManager.resetSentExpiryMail();
                     LicensePromotionHandler.updateLicenseAppliedStatus(successComponents, true);
                     LicensePromotionHandler.updateLicenseAppliedStatus(exception.getJSONArray("FAILED_COMPONENTS"), false);
                     complementaryProducts = LicensePromotionHandler.getComplementaryComponents(exception.getJSONArray("ALL_COMPONENT_NAMES"), true);
                     successComponentsNames = LicenseHandler.getComponentNames(successComponents, true);
                  }

                  JSONArray failedComponentsDetails = LicenseHandler.errorHandling(exception.getJSONArray("FAILED_COMPONENTS_DETAILS"), rb, isBDLicense);
                  JSONArray availableComponentDetails = exception.has("AVAILABLE_COMPONENTS_DETAILS")
                     ? LicenseHandler.errorHandling(exception.getJSONArray("AVAILABLE_COMPONENTS_DETAILS"), rb, isBDLicense)
                     : new JSONArray();
                  if (availableComponentDetails.length() > 0) {
                     status.put("LICENSE_AVAILABLE", availableComponentDetails);
                  }

                  status.put("LICENSE_NOT_APPLIED", failedComponentsDetails);
                  status.put("SUCCESS_COMPONENTS", successComponentsNames);
                  status.put("SUCCESS_COMPONENTS_MSG", LicenseHandler.messageConvertion(rb, successComponents, isBDLicense));
                  if (availableComponentDetails.length() <= 0 && failedComponentsDetails.length() <= 0) {
                     status.put("sSTATUS", rb.getString("ads.header.tab_component.license.upgraded_success"));
                  } else {
                     status.put("wSTATUS", rb.getString("ads.header.tab_component.license.partially_applied_lic"));
                  }
               } else {
                  JSONArray availableComponentDetailsx = exception.has("AVAILABLE_COMPONENTS_DETAILS")
                     ? LicenseHandler.errorHandling(exception.getJSONArray("AVAILABLE_COMPONENTS_DETAILS"), rb, false)
                     : new JSONArray();
                  status.put("LICENSE_NOT_APPLIED", LicenseHandler.errorHandling(exception.getJSONArray("FAILED_COMPONENTS_DETAILS"), rb, false));
                  if (availableComponentDetailsx.length() > 0) {
                     status.put("wSTATUS", rb.getString("ads.header.tab_component.license.unable_to_apply_lic"));
                     status.put("LICENSE_AVAILABLE", availableComponentDetailsx);
                  } else {
                     status.put("eSTATUS", rb.getString("ads.header.tab_component.license.failed_alert_msg"));
                  }
               }
            } else {
               status.put("eSTATUS", rb.getString("ads.header.tab_component.license.invalid_component_license"));
            }
         } catch (Exception var16) {
            status.put("eSTATUS", rb.getString("ads.header.tab_component.license.invalid_component_license"));
            var16.printStackTrace();
         }
      }

      boolean isLicensePurchased = LicenseHandler.isLicensePurchased();
      status.put("IS_PRODUCT_LICENSED", isLicensePurchased);
      if (isLicensePurchased) {
         ForcePasswordResetUtil.sendPasswordChangeMailAlert();
      }

      if (!isLicensePurchased) {
         isLicensePurchased = LicenseHandler.isAnyProductLicensed();
      }

      status.put("IS_LICENSE_PURCHASED", isLicensePurchased);
      status.put("PROMOTION_COMPONENTS", complementaryProducts);
      CommonUtil.setResponseText(response, status.toString());
      return null;
   }

   public String applyComponentLicense(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      String upgradeStatusMsg = null;

      try {
         String parentAppLicense = request.getParameter("PARENT_LICENSE");
         JSONObject existingLicenseDetails = LicenseManager.getLicenseDetails();
         LicenseManager licenseManager = new LicenseManager(CommonUtil.getProductName(), parentAppLicense);
         LicenseXMLParser xmlParser = new LicenseXMLParser(licenseManager.getLicenseFileLocation());
         if (LicenseHandler.upgradeComponentLicense(xmlParser)) {
            upgradeStatusMsg = "Success";
            LicenseManager.storeParentAppLicense(parentAppLicense);
            LicensePromotionHandler.updatePromotionComponents(false, existingLicenseDetails);
            LicensePromotionHandler.updateLicenseAppliedStatus(CommonUtil.convertProductNamestoIDs(xmlParser.getAllComponentNames()), false);
            LicenseManager.resetSentExpiryMail();
            boolean isLicensePurchased = LicenseHandler.isLicensePurchased();
            if (isLicensePurchased) {
               ForcePasswordResetUtil.sendPasswordChangeMailAlert();
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
         CommonUtil.setResponseText(response, var10.getMessage());
      }

      CommonUtil.setResponseText(response, upgradeStatusMsg);
      return null;
   }

   public String isModuleLicensed(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject licenseDetails = new JSONObject();
         if (request.getParameterMap().containsKey("LICENSE_MODULE")) {
            String licenseModule = request.getParameter("LICENSE_MODULE");
            if (licenseModule != null) {
               JSONObject modules = LicenseManager.getComponentDetails();
               boolean isModuleLicensed = modules != null && modules.has(licenseModule);
               licenseDetails.put("IS_LICENSED", isModuleLicensed);
            }

            CommonUtil.setResponseJSON(response, licenseDetails.toString());
         }
      } catch (Exception var7) {
         this.logger.log(Level.INFO, "", (Throwable)var7);
      }

      return null;
   }
}
