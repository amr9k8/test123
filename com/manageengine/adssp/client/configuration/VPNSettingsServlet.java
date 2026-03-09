package com.manageengine.adssp.client.configuration;

import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.VPNSettingsHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class VPNSettingsServlet {
   private static volatile VPNSettingsServlet instance = null;
   private static Logger logger = Logger.getLogger(VPNSettingsServlet.class.getName());

   public static VPNSettingsServlet getInstance() {
      if (instance == null) {
         synchronized (VPNSettingsServlet.class) {
            if (instance == null) {
               instance = new VPNSettingsServlet();
            }
         }
      }

      return instance;
   }

   public void getVPNSettings(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject responseObject = new JSONObject();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         LicenseManager licenseManager = LicenseManager.getInstance();
         if (!licenseManager.isTrial() && licenseManager.isModuleLicensed("CachedCredential")) {
            responseObject.put("IS_MODULE_LICENSED", true);
         } else {
            String licenseWarning = licenseManager.isTrial() ? rb.getString("adssp.common.text.eval_profess") : rb.getString("adssp.common.text.std_profess");
            responseObject.put("LICENSE_BUTTON_TEXT", rb.getString("adssp.common.button.buy_now"));
            responseObject.put("LICENSE_WARNING", licenseWarning);
         }

         Long cacheUpdateTypeBit = VPNSettingsHandler.getCacheUpdateTypeBit(null);
         boolean isCCUEnabled = cacheUpdateTypeBit != null;
         responseObject.put("IS_CCU_ENABLED", isCCUEnabled);
         responseObject.put(
            "IS_CCU_WITHOUT_VPN_ENABLED", isCCUEnabled && VPNSettingsHandler.isCCUTypeEnabled(cacheUpdateTypeBit, VPNSettingsHandler.WITHOUT_VPN_CLIENT)
         );
         responseObject.put("VPN_PROVIDERS", VPNSettingsHandler.getVPNProviders());
         responseObject.put("VPN_PROVIDER_SETTINGS", VPNSettingsHandler.getVPNProviderSettings(false));
         responseObject.put("VPN_TYPE_VS_PARAM", VPNSettingsHandler.VPN_TYPE_VS_PARAMS);
      } catch (Exception var8) {
         responseObject.put("eSTATUS", "ERROR IN FETCHING DATA");
         logger.log(Level.SEVERE, "VPNSettingsServlet :: getVPNSettings : Exception - " + var8.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setVPNSettings(HttpServletRequest request, HttpServletResponse response) {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         if (!LicenseManager.getInstance().isTrial() && !LicenseManager.getInstance().isModuleLicensed("CachedCredential")) {
            responseObject.put("eSTATUS", ResourceBundleMgr.getInstance().getBundle(request).getString("adssp.common.text.std_profess"));
         } else {
            com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
            if (requestObject.optBoolean("IS_CCU_ENABLED")) {
               if (!VPNSettingsHandler.preValidate(requestObject)) {
                  throw new Exception("INVALID_DATA");
               }

               if (VPNSettingsHandler.setCCUConfiguration(requestObject, responseObject)) {
                  responseObject.put("sSTATUS", "adssp.configuration.admin_tools.vpn_settings.sucess");
               }
            } else {
               VPNSettingsHandler.removeCCUConfiguration(requestObject, responseObject);
            }
         }
      } catch (Exception var6) {
         if (var6.getMessage().equalsIgnoreCase("INVALID_DATA")) {
            responseObject.put("eSTATUS", "adssp.configuration.admin_tools.vpn_settings.mandatory_fields_error");
         }

         logger.log(Level.SEVERE, "VPNSettingsServlet :: setVPNSettings : Exception - " + var6.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }
}
