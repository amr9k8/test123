package com.manageengine.ads.fw.util.jumpto;

import com.manageengine.ads.fw.appspane.AppsPaneAPI;
import com.manageengine.ads.fw.appspane.AppsPaneProvider;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.ssl.HostVerifier;
import com.manageengine.ads.fw.ssl.TrustStoreUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.ProductAccessHostHandler;
import java.net.URL;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class JumpToAPI {
   private Logger logger = Logger.getLogger("ADSLogger");
   private static volatile JumpToAPI instance = null;

   private JumpToAPI() {
   }

   public static JumpToAPI getInstance() {
      if (instance == null) {
         synchronized (JumpToAPI.class) {
            if (instance == null) {
               instance = new JumpToAPI();
            }
         }
      }

      return instance;
   }

   public String checkServerAvailability(HttpServletRequest request, HttpServletResponse response) {
      JSONObject connectionSettings = JumpToHandler.getProductSettingsWPC(request);
      JSONArray integratedProducts = new JSONArray();
      String arrowClass = null;
      String toolTipMsg = null;

      try {
         ADSResourceBundle i18n = I18N.getInstance().getBundle(request);
         Iterator itr = connectionSettings.keys();

         while (itr.hasNext()) {
            String key = (String)itr.next();
            JSONObject settings = connectionSettings.getJSONObject(key);
            if (settings.has("IS_INTEGRATED")) {
               try {
                  JumpToHandler.testConnection(settings, false);
                  arrowClass = "adsServerUp";
                  toolTipMsg = i18n.getString("ads.admin.integration_settings.server_up");
               } catch (Exception var12) {
                  arrowClass = "adsServerDown";
                  toolTipMsg = i18n.getString("ads.admin.integration_settings.server_down");
               }

               settings.put("DISPLAY_NAME", i18n.getString(settings.optString("DISPLAY_NAME", null)));
               settings.put("SERVER_STATUS", arrowClass);
               settings.put("TOOL_TIP", toolTipMsg);
               settings.put("LINK", settings.optString("URL", null));
               settings.put("TARGET", settings.optString("TARGET", null));
               integratedProducts.put(settings);
            }
         }
      } catch (Exception var13) {
         this.logger.log(Level.FINE, " ", (Throwable)var13);
      }

      CommonUtil.setResponseText(response, integratedProducts.toString());
      return null;
   }

   public String getServerStatus(HttpServletRequest request, HttpServletResponse response) {
      JSONObject productStatus = new JSONObject();

      try {
         ADSResourceBundle i18n = I18N.getInstance().getBundle(request);
         if (!request.getParameter("PRODUCT_NAME").equalsIgnoreCase(CommonUtil.getProductName())) {
            String productName = request.getParameter("PRODUCT_NAME");
            Long productID = CommonUtil.getProductId(productName);
            if (!JumpToHandler.isProductRunning(productID)) {
               productStatus.put("SERVER_STATUS", "status-alert mini-status-alert status-alert-danger");
               productStatus.put("SERVER_STATUS_ICON", "fw-common-icon fw-icn-status-alert-danger");
               productStatus.put("SERVER_STATUS_MSG", i18n.getString("ads.home.layout.container.server_unable_to_service"));
            } else {
               productStatus.put("SERVER_STATUS", "status-alert mini-status-alert status-alert-warning");
               productStatus.put("SERVER_STATUS_ICON", "fw-common-icon fw-icn-status-alert-warning");
               new URL(request.getRequestURL().toString());
               URL child = new URL(request.getParameter("URL"));
               String childHost = child.getHost();
               String childProtocol = child.getProtocol();
               if (childProtocol.equalsIgnoreCase("HTTPS")) {
                  JSONObject certDetails = TrustStoreUtil.getCertificateDetails(child.toString());
                  ArrayList<String> certHostNames = JumpToHandler.getCertificateHostNames(certDetails);
                  if (!HostVerifier.isValidCertHostName(childHost, certHostNames)) {
                     ArrayList<String> productHosts = ProductAccessHostHandler.getAllHosts(productID);
                     productHosts.removeAll(certHostNames);
                     productStatus.put(
                        "SERVER_STATUS_MSG",
                        MessageFormat.format(i18n.getString("ads.admin.integration_settings.message.mismatch_certificate_name"), childHost, "{data}")
                     );
                     productStatus.put("SERVER_STATUS_DATA", new JSONArray(productHosts).toString());
                  } else if (certDetails.has("EXCEPTION")) {
                     String tagName = CommonUtil.getProductTagName(CommonUtil.getProductId(request.getParameter("PRODUCT_NAME")));
                     productStatus.put(
                        "SERVER_STATUS_MSG", MessageFormat.format(i18n.getString(certDetails.optString("EXCEPTION", null)), child.toString(), tagName)
                     );
                  }
               }
            }
         } else {
            String localHostStatus = request.getParameter("LOCAL_HOST_STATUS");
            if (Boolean.parseBoolean(localHostStatus)) {
               productStatus.put("SERVER_STATUS", "status-alert mini-status-alert status-alert-warning");
               productStatus.put("SERVER_STATUS_ICON", "fw-common-icon fw-icn-status-alert-warning");
               productStatus.put("SERVER_STATUS_MSG", i18n.getString("ads.home.layout.container.localhost_status"));
            }
         }
      } catch (Exception var14) {
         this.logger.log(Level.INFO, "Exception in getServerStatus :" + var14.getMessage());
      }

      CommonUtil.setResponseText(response, productStatus.toString());
      return null;
   }

   public String getIntegratedProducts(HttpServletRequest request, HttpServletResponse response) {
      JSONArray integratedProductsArray = null;
      new JSONObject();
      ADSResourceBundle rb = null;

      try {
         String isJumptToReq = request.getParameter("IS_JUMPTO");
         List<String> excludeData = new ArrayList<>(Arrays.asList("PORT", "PROTOCOL", "HOST", "SEQUENCE_ID"));
         if (JumpToHandler.getPromotionalProducts().length() > 0 && isJumptToReq != null && isJumptToReq.equals("true")) {
            JSONObject integratedProducts = JumpToHandler.getJumpToProducts(request);
            AppsPaneProvider appsPaneImpl = ADSObjectBuilder.getInstance().getAppsPaneProvider();
            appsPaneImpl.updateProductUrlsIfModified(request, integratedProducts);
            JSONArray bottomPaneProducts = appsPaneImpl.getBottomPaneProducts(request);
            if (JumpToHandler.getJumpToBottomPanePromotions().length() > 0 && JSONUtil.isNullOrEmpty(bottomPaneProducts)) {
               JumpToHandler.setJumpToBottomPanePromotions(bottomPaneProducts, request);
            }

            integratedProducts.put("JUMPTO_BOTTOM_PANE_PRODUCTS", bottomPaneProducts);
            integratedProducts.put("IS_PARENT_PRODUCT", CommonUtil.isParentProduct());
            integratedProducts.put("HIDE_JUMPTO_ALL_PRODUCTS_LINK", CommonUtil.getProductParamValue("HIDE_JUMPTO_ALL_PRODUCTS_LINK", "0"));
            JSONUtil.removeExcludeData(integratedProducts, excludeData);
            CommonUtil.setResponseText(response, integratedProducts.toString());
         } else {
            integratedProductsArray = isJumptToReq != null && isJumptToReq.equals("true")
               ? JSONUtil.sortJSONArray(JumpToHandler.getProductSettingsWPC(request))
               : JSONUtil.sortJSONArray(JumpToHandler.getProductSettingsWOPC());
            JSONUtil.removeExcludeData(integratedProductsArray, excludeData);
            CommonUtil.setResponseText(response, integratedProductsArray.toString());
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return null;
   }

   public String pullConnectionResult(HttpServletRequest request, HttpServletResponse response) {
      JSONObject retObj = new JSONObject();

      try {
         JSONObject clientStatus = JSONUtil.convertRequestToJSON(request);
         clientStatus.remove("mTCall");
         retObj.put("STATUS_CHANGED", false);
         if (JumpToHandler.hasStatusChanged(clientStatus)) {
            retObj = new JSONObject(JumpToHandler.getTestConnectionData().toString());
            retObj.put("STATUS_CHANGED", true);
         }

         CommonUtil.setResponseText(response, retObj.toString());
      } catch (Exception var5) {
         this.logger.log(Level.FINE, " ", var5.getMessage());
      }

      return null;
   }

   public String getIntegratedProductsStatus(HttpServletRequest request, HttpServletResponse response) {
      JSONArray integratedProductsArray = null;
      String productDetails = null;
      new JSONObject();

      try {
         productDetails = request.getParameter("PRODUCT_DETAILS");
         String isJumptToReq = request.getParameter("IS_JUMPTO");
         String isParentProductNeeded = request.getParameter("IS_PARENT_PRODUCT_NEEDED");
         isParentProductNeeded = isParentProductNeeded != null ? isParentProductNeeded : String.valueOf(false);
         boolean hasJumpToCategory = JumpToHandler.getPromotionalProducts().length() > 0;
         List<String> excludeData = new ArrayList<>(Arrays.asList("PORT", "PROTOCOL", "HOST", "SEQUENCE_ID"));
         if (productDetails != null) {
            integratedProductsArray = new JSONArray(productDetails);
         } else if ((isJumptToReq == null || !isJumptToReq.equals("true")) && !isParentProductNeeded.equals(String.valueOf(true))) {
            integratedProductsArray = JSONUtil.sortJSONArray(JumpToHandler.getProductSettingsWOP());
         } else {
            integratedProductsArray = JSONUtil.sortJSONArray(JumpToHandler.getProductSettingsWPC(request));
         }

         JumpToHandler.getIntegratedProductsStatus(integratedProductsArray);
         if (hasJumpToCategory && isJumptToReq != null && isJumptToReq.equals("true")) {
            JSONObject integratedProducts = JumpToHandler.getJumpToProducts(request, integratedProductsArray);
            JSONUtil.removeExcludeData(integratedProducts, excludeData);
            CommonUtil.setResponseText(response, "application/json", integratedProducts.toString());
         } else {
            JSONUtil.removeExcludeData(integratedProductsArray, excludeData);
            CommonUtil.setResponseText(response, "application/json", integratedProductsArray.toString());
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return null;
   }

   public String securityTokenValidator(HttpServletRequest request, HttpServletResponse response) {
      try {
         AppsPaneAPI.getInstance().securityTokenValidator(request, response);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return null;
   }
}
