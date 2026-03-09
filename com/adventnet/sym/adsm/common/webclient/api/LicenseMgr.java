package com.adventnet.sym.adsm.common.webclient.api;

import com.adventnet.persistence.DataObject;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.license.LicenseXMLParser;
import com.manageengine.ads.fw.license.promotion.LicensePromotionHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.ChangePasswordHandler;
import com.manageengine.adssp.server.license.LicenseUtil;
import java.io.File;
import java.util.Iterator;
import java.util.Locale;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONArray;
import org.json.JSONObject;

public class LicenseMgr extends DispatchAction {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static final String DISPLAY_TEXT = "{DomainUsers:[{KEY:NumberOfUsers,DISPLAY_VALUE:adssp.tab.license.ads_text.no_of_domain_users}],HighAvailability:[{KEY:Purchased,DISPLAY_VALUE:HA_Purchased}],ForwardingServer:[{KEY:Purchased,DISPLAY_VALUE:FS_Purchased}]}";
   private static final String SUCCESS = "Success";
   private static final String FAILED = "Failed";

   public ActionForward unspecified(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String licenseContent = request.getParameter("license");
         String parentAppLicense = request.getParameter("parentAppLicense");
         LicenseManager licenseManager = new LicenseManager("ManageEngine ADSelfService Plus", licenseContent);
         JSONObject licenseDetails = LicenseManager.getLicenseDetails();
         String upgradeStatus = LicenseUtil.upgradeLicense(request, licenseManager.getLicenseFileLocation());
         if (upgradeStatus.equals("adssp.tabcomponents.license.upgraded")) {
            upgradeStatus = "Success";
         } else {
            String productHomeDir = System.getProperty("server.home");
            LicenseXMLParser prodLP = new LicenseXMLParser(productHomeDir + File.separator + "lib" + File.separator + "AdventNetLicense.xml");
            new LicenseManager("ManageEngine ADSelfService Plus", prodLP.getProductLicense("ADSelfService Plus"));
            LicenseUtil.upgradeLicense(request, licenseManager.getLicenseFileLocation());
         }

         if (parentAppLicense != null && !"".equals(parentAppLicense)) {
            if (new JSONObject(parentAppLicense).has("PARENT_LICENSE")) {
               LicenseManager.storeParentAppLicense(new JSONObject(parentAppLicense).optString("PARENT_LICENSE", null));
            } else {
               LicenseManager.storeParentAppLicense(new JSONObject(parentAppLicense).optString(CommonUtil.getParentAppName(), null));
            }
         }

         if (upgradeStatus.equals("Success")) {
            ChangePasswordHandler.handleForceResetPassword();
            LicensePromotionHandler.updatePromotionComponents(false, licenseDetails);
            LicenseManager.resetSentExpiryMail();
         }

         request.setAttribute("RESPONSE", upgradeStatus);
      } catch (Exception var12) {
         request.setAttribute("RESPONSE", var12.getMessage());
      }

      return mapping.findForward("result");
   }

   public ActionForward getLicenseDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String localeString = request.getParameter("locale");
         Locale locale = localeString != null ? I18NUtil.getLocale(localeString) : I18NUtil.getLocale(request);
         ADSResourceBundle rb = I18N.getInstance().getBundle("adssp/ApplicationResources", locale);
         LicenseManager licenseManager = new LicenseManager();
         JSONObject licenseDetails = LicenseManager.getLicenseDetails();
         JSONObject licComponentsDetails = licenseDetails.getJSONObject("COMPONENT_DETAILS");
         JSONObject components = new JSONObject(
            "{DomainUsers:[{KEY:NumberOfUsers,DISPLAY_VALUE:adssp.tab.license.ads_text.no_of_domain_users}],HighAvailability:[{KEY:Purchased,DISPLAY_VALUE:HA_Purchased}],ForwardingServer:[{KEY:Purchased,DISPLAY_VALUE:FS_Purchased}]}"
         );
         JSONObject componentDetails = new JSONObject();
         Iterator iterator = components.keys();

         while (iterator.hasNext()) {
            String key = (String)iterator.next();
            JSONArray propList = components.getJSONArray(key);

            for (int i = 0; i < propList.length(); i++) {
               JSONObject prop = (JSONObject)propList.get(i);
               if (prop.optString("DISPLAY_VALUE", null).equals("adssp.tab.license.ads_text.no_of_domain_users")) {
                  componentDetails.put(rb.getString(prop.optString("DISPLAY_VALUE", null)), LicenseUtil.getPurchasedUserCountDisplayName());
               } else if (licComponentsDetails.has(key)) {
                  componentDetails.put(
                     rb.getString(prop.optString("DISPLAY_VALUE", null)),
                     new JSONObject(licenseDetails.getJSONObject("COMPONENT_DETAILS").optString(key, null)).get(prop.optString("KEY", null))
                  );
               }
            }
         }

         licenseDetails.put("COMPONENT_DETAILS", componentDetails);
         request.setAttribute("RESPONSE", licenseDetails.toString());
      } catch (Exception var18) {
         request.setAttribute("RESPONSE", var18.getMessage());
      }

      return mapping.findForward("result");
   }

   public ActionForward isModuleLicensed(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String localeString = request.getParameter("locale");
         Locale locale = localeString != null ? I18NUtil.getLocale(localeString) : I18NUtil.getLocale(request);
         ADSResourceBundle rb = I18N.getInstance().getBundle("adssp/ApplicationResources", locale);
         com.manageengine.adssp.server.license.LicenseManager licenseManager = com.manageengine.adssp.server.license.LicenseManager.getInstance();
         JSONObject licenseDetails = new JSONObject();
         if (request.getParameterMap().containsKey("LICENSE_MODULE")) {
            String licenseModule = request.getParameter("LICENSE_MODULE");
            if (licenseModule.equals("REVERSE_PROXY")) {
               licenseDetails.put("IS_LICENSED", Boolean.valueOf(licenseManager.getLicenseProperty("EnterpriseEssentials", "ALL_FEATURES")));
               licenseDetails.put("LIC_WARNING_MESSAGE", "ads.admin.reverseproxy.license.warning_msg");
            }

            request.setAttribute("RESPONSE", licenseDetails.toString());
         }
      } catch (Exception var11) {
         request.setAttribute("RESPONSE", var11.getMessage());
      }

      return mapping.findForward("result");
   }

   public ActionForward isUserLicensed(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String serviceName = "System";
         boolean isProductPurchased = false;
         JSONObject result = new JSONObject();
         String loginName = request.getParameter("USER_NAME");
         String domainName = request.getParameter("DOMAIN_NAME");
         JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
         if (domainDetails != null && domainDetails.length() > 0) {
            domainName = domainDetails.optString("DOMAIN_NAME", null);
         }

         LicenseManager licenseManager = new LicenseManager();
         JSONObject lObj = LicenseManager.getLicenseDetails();
         if (lObj.has("LICENSE_TYPE_CODE")
            && (lObj.optString("LICENSE_TYPE_CODE", null).equalsIgnoreCase("R") || lObj.optString("LICENSE_TYPE_CODE", null).equalsIgnoreCase("T"))) {
            isProductPurchased = true;
            boolean isUserLicensed = true;
            DataObject accountDO = ADAuthHandler.getAccountDO(loginName, domainName, serviceName);
            if (accountDO == null || accountDO.isEmpty()) {
               String error = null;

               try {
                  if (lObj.optString("LICENSE_TYPE_CODE", null).equalsIgnoreCase("T") && ADMPUserHandler.getADMPUsersCount() >= 50) {
                     isUserLicensed = false;
                  } else {
                     ADMPUserHandler.addDomainUser(loginName, domainName);
                  }
               } catch (ADSSPException var17) {
                  error = var17.getMessage(request);
               } catch (Exception var18) {
                  error = var18.getMessage();
               }

               result.put("ERROR_MESSAGE", error);
               result.put("STATUS", error != null ? "Success" : "Failed");
               isUserLicensed = error == null;
            }

            result.put("IS_USER_LICENSED", isUserLicensed);
         }

         result.put("IS_PRODUCT_PURCHASED", isProductPurchased);
         request.setAttribute("RESPONSE", result.toString());
      } catch (Exception var19) {
         request.setAttribute("RESPONSE", var19.getMessage());
      }

      return mapping.findForward("result");
   }

   public static void handleParentAppLicense(String licenseFile, JSONObject licenseDetails) {
      try {
         boolean isParentAppLicense = false;
         LicenseXMLParser xmlParser = new LicenseXMLParser(licenseFile);
         String parentAppLicense = xmlParser.getParentAppLicense();
         if (parentAppLicense != null && !"".equals(parentAppLicense)) {
            isParentAppLicense = true;
            LicenseManager.storeParentAppLicense(parentAppLicense);
         } else {
            try {
               String parentApp = CommonUtil.getParentAppName() != null
                  ? CommonUtil.getParentAppName()
                  : CommonUtil.getProductParamValue("DEFAULT_LIC_PARENT_APP");
               parentAppLicense = xmlParser.getProductLicense(parentApp);
               isParentAppLicense = true;
               LicenseManager.storeParentAppLicense(new File(licenseFile));
            } catch (Exception var6) {
               LicenseManager.purgeParentAppLicenseFile();
               LicensePromotionHandler.updatePromotionComponents(true, licenseDetails);
            }
         }

         if (isParentAppLicense) {
            JSONObject status = LicenseManager.applyParentAppLicense();
            LicensePromotionHandler.updatePromotionComponents(true, licenseDetails);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }
}
