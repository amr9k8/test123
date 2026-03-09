package com.manageengine.ads.fw.appspane;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.reverseproxy.ReverseProxyHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ConnectionUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.ProductAccessHostHandler;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.net.URI;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class AppsPaneAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile AppsPaneAPI instance = null;

   public static AppsPaneAPI getInstance() {
      if (instance == null) {
         synchronized (AppsPaneAPI.class) {
            if (instance == null) {
               instance = new AppsPaneAPI();
            }
         }
      }

      return instance;
   }

   public String unspecified(HttpServletRequest request, HttpServletResponse response) {
      String forward = "homePage";
      String redirect = null;

      try {
         HttpSession session = request.getSession();
         Boolean isSingleConsoleEnabled = AppsPaneHandler.isSingleConsoleEnabled();
         redirect = (String)request.getAttribute("redirect_url");
         String completeURL = (String)session.getAttribute("completeURL");
         String redirectURL = (String)session.getAttribute("redirectURL");
         String homeURL = (String)session.getAttribute("homeURL");
         homeURL = homeURL.startsWith("/") ? homeURL.substring(1) : homeURL;
         AppsPaneProvider appsPaneImpl = ADSObjectBuilder.getInstance().getAppsPaneProvider();
         JSONArray topPaneProducts = appsPaneImpl.getTopPaneProducts(request);
         JSONArray bottomPaneProducts = appsPaneImpl.getBottomPaneProducts(request);
         if (request.getParameter("RELOAD") != null && request.getParameter("RELOAD").equals("true")) {
            if (isSingleConsoleEnabled) {
               request.setAttribute("AppsPaneReload", "true");
               forward = "appsPane";
            } else {
               forward = null;
            }
         } else {
            for (int i = 0; i < topPaneProducts.length(); i++) {
               JSONObject settings = topPaneProducts.getJSONObject(i);
               String productName = settings.optString("PRODUCT_NAME", null);
               String urlString = settings.optString("URL", null);
               if (productName.equals(CommonUtil.getProductName())) {
                  urlString = ProxyUtil.getRequestURL(request).toString();
                  if (request.getContextPath() != null && ReverseProxyHandler.isRequestFromContextBaseReverseProxy(request)) {
                     String noContextURI = request.getRequestURI().replaceFirst(request.getContextPath(), "");
                     urlString = urlString.replace(noContextURI, "");
                  } else {
                     urlString = urlString.replace(request.getRequestURI(), "");
                  }

                  urlString = urlString + redirect;
                  settings.put("URL", urlString);
                  settings.put("IS_INTEGRATED", true);
                  if (completeURL == null) {
                     completeURL = urlString;
                  }

                  redirectURL = redirectURL != null && !redirectURL.isEmpty() ? redirectURL : completeURL;
                  request.setAttribute("DEFAULT_PRODUCT_URL", completeURL);
                  request.setAttribute("DEFAULT_REDIRECT_URL", redirectURL);
                  request.setAttribute("HOME_URL", homeURL);
               }

               if (settings.has("PARENT_APP_URL")) {
                  request.setAttribute("PARENT_APP_URL", settings.getString("PARENT_APP_URL"));
               }
            }
         }

         request.setAttribute("DEFAULT_PRODUCT_NAME", CommonUtil.getProductName());
         String parentAppName = AppsPaneHandler.getParentApp();
         request.setAttribute("PARENT_APP", parentAppName);
         request.setAttribute("PARENT_TAG_NAME", CommonUtil.getProductTagName(CommonUtil.getProductId(parentAppName)));
         JSONObject silentLoadParams = new JSONObject();
         Properties serviceProperties = ObjectFactory.getServiceProperties();
         String loadChildFrames = serviceProperties.getProperty("ads.appspane.silent_load_apps", null);
         if (loadChildFrames == null) {
            silentLoadParams.put("SILENT_LOAD_APPS", "false");
         } else {
            String priorityLoadApps = serviceProperties.getProperty("ads.appspane.priority_load_child_products", null);
            if (priorityLoadApps != null) {
               silentLoadParams.put("PRIORITY_LOAD_APPS", priorityLoadApps);
            }

            silentLoadParams.put("SILENT_LOAD_APPS", loadChildFrames);
         }

         String hardwareConcurrency = serviceProperties.getProperty("ads.appspane.hardwareconcurrency_limit", null);
         if (hardwareConcurrency == null) {
            silentLoadParams.put("HARDWARECONCURRENCY_LIMIT", "0");
         } else {
            silentLoadParams.put("HARDWARECONCURRENCY_LIMIT", hardwareConcurrency);
         }

         silentLoadParams.put("loadInIE", serviceProperties.getProperty("ads.appspane.silent_load_ie", "true"));
         request.setAttribute("silentLoadParams", silentLoadParams);
         request.setAttribute("TOP_PANE_PRODUCTS", topPaneProducts);
         request.setAttribute("BOTTOM_PANE_PRODUCTS", bottomPaneProducts);
         JSONArray jumpToBottomPaneProducts = new JSONArray();
         JSONUtil.concatJSONArray(jumpToBottomPaneProducts, bottomPaneProducts);
         if (JumpToHandler.getJumpToBottomPanePromotions().length() > 0 && JSONUtil.isNullOrEmpty(bottomPaneProducts)) {
            JumpToHandler.setJumpToBottomPanePromotions(jumpToBottomPaneProducts, request);
         }

         request.setAttribute("IS_APPSPANE_REORDER_ENABLED", !AppsPaneProvider.getAppsPanePriority().isEmpty());
         boolean isAppspaneJumpToEnabled = JumpToHandler.getPromotionalProducts().length() > 0;
         request.setAttribute("IS_APPSPANE_JUMPTO_ENABLED", isAppspaneJumpToEnabled);
         if (isAppspaneJumpToEnabled) {
            JSONArray integProducts = JSONUtil.sortJSONArray(JumpToHandler.getProductSettingsWPC(request));
            JSONObject integProductsObject = JumpToHandler.categorizeJumpToProducts(integProducts);
            JSONArray customProducts = integProductsObject.getJSONArray("CUSTOM_PRODUCTS");
            JSONObject primaryProducts = integProductsObject.getJSONObject("PRIMARY_PRODUCTS");
            JSONObject integratedProducts = JumpToHandler.setJumpToCategory(primaryProducts, request);
            integratedProducts.put("CUSTOM_PRODUCTS", CommonUtil.isParentProduct() ? customProducts : new JSONArray());
            integratedProducts.put("JUMPTO_BOTTOM_PANE_PRODUCTS", jumpToBottomPaneProducts);
            request.setAttribute("JUMPTO_PRODUCTS", integratedProducts);
         }

         String logoPath = (String)session.getServletContext().getAttribute("logoPath");
         if (logoPath != null) {
            request.setAttribute("LOGO_PATH", logoPath);
         } else {
            request.setAttribute("LOGO_PATH", "");
         }

         request.setAttribute("WEBAUTHN_API_ALLOWED_ORIGINS", JumpToHandler.getWebAuthnAPIAllowedProductOrigins(request));
      } catch (Exception var25) {
         var25.printStackTrace();
      }

      return forward;
   }

   public String getSecurityToken(HttpServletRequest request, HttpServletResponse response) {
      String securityToken = null;

      try {
         securityToken = AppsPaneHandler.getSecurityToken(request);
         if (securityToken != null) {
            securityToken = URLEncoder.encode(securityToken);
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "", (Throwable)var5);
      }

      CommonUtil.setResponseText(response, securityToken);
      return null;
   }

   public String addTrustedHost(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(request.getLocale());
      JSONObject responseJSON = new JSONObject();

      try {
         if (UserHandler.isAdmin()) {
            String requestHost = URI.create(ProxyUtil.getRequestURL(request).toString()).getHost();
            String productHost = CommonUtil.getProductHostName();
            boolean isRequestFromReverseProxy = ReverseProxyHandler.isRequestFromReverseProxy(request);
            String parentHost = null;
            Long accessProductId;
            if (isRequestFromReverseProxy && !CommonUtil.isParentProduct()) {
               JSONObject parentAppDetails = CommonUtil.getADSProductDetails(CommonUtil.getParentAppName());
               parentHost = parentAppDetails.getString("HOST");
               if (CommonUtil.isSameHost(parentHost)) {
                  ProductAccessHostHandler.addHost(CommonUtil.getProductId(), requestHost, null, true);
               }

               accessProductId = CommonUtil.getParentProductId();
            } else {
               accessProductId = CommonUtil.getProductId();
            }

            ProductAccessHostHandler.addHost(accessProductId, requestHost, null, true);
            DataObject dataObject = CommonUtil.getPersistence()
               .get("ADSProductDetails", new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), accessProductId, 1));
            if (!dataObject.isEmpty()) {
               Iterator<Row> iterator = dataObject.getRows("ADSProductDetails");

               while (iterator.hasNext()) {
                  Row adsProductDetailsRow = iterator.next();
                  Long productId = (Long)adsProductDetailsRow.get("PRODUCT_ID");
                  String hostName = (String)adsProductDetailsRow.get("HOST");
                  if (!isRequestFromReverseProxy && ConnectionUtil.hasSameHostAddress(productHost, hostName)
                     || isRequestFromReverseProxy && !CommonUtil.isParentProduct() && ConnectionUtil.hasSameHostAddress(parentHost, hostName)) {
                     ProductAccessHostHandler.addHost(productId, requestHost, null, true);
                  }
               }
            }

            responseJSON.put("sSTATUS", resourceBundle.getString("ads.statuscode.displaytext.success"));
         } else {
            responseJSON.put("eSTATUS", resourceBundle.getString("ads.statuscode.displaytext.accessdenied"));
         }
      } catch (Exception var15) {
         responseJSON.put("eSTATUS", resourceBundle.getString("ads.statuscode.displaytext.undefined"));
         out.log(Level.SEVERE, "Exception occured while adding trusted Host", (Throwable)var15);
      }

      CommonUtil.setResponseJSON(response, responseJSON);
      return null;
   }

   public String securityTokenValidator(HttpServletRequest request, HttpServletResponse response) {
      String status = "failed";

      try {
         String securityToken = request.getParameter("ADS_SECURITY_TOKEN");
         status = AppsPaneHandler.validateSecurityToken(securityToken);
      } catch (Exception var5) {
         out.log(Level.INFO, "", (Throwable)var5);
      }

      CommonUtil.setResponseText(response, status);
      return null;
   }

   public String updateAppsPanePriority(HttpServletRequest request, HttpServletResponse response) {
      try {
         String products = request.getParameter("PRODUCTS");
         ArrayList<String> productList = new ArrayList<>(Arrays.asList(products.split(",")));
         AppsPaneProvider appsPaneImpl = ADSObjectBuilder.getInstance().getAppsPaneProvider();
         String status = appsPaneImpl.updateAppsPanePriority(productList);
         CommonUtil.setResponseText(response, status);
      } catch (Exception var7) {
         out.log(Level.FINE, " ", var7.getMessage());
      }

      return null;
   }

   public String syncProductHostDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(request.getLocale());
      JSONObject responseJSON = new JSONObject();

      try {
         if (UserHandler.isAdmin()) {
            JSONArray synchronizedProducts = ProductAccessHostHandler.syncProductHostDetails();
            JSONObject syncResponse = new JSONObject();

            for (int productIndex = 0; productIndex < synchronizedProducts.length(); productIndex++) {
               JSONObject productDetails = synchronizedProducts.getJSONObject(productIndex);
               if (!productDetails.optBoolean("STATUS", false)) {
                  syncResponse.put(
                     productDetails.getString("PRODUCT_NAME"),
                     resourceBundle.getString(productDetails.has("EXCEPTION") ? productDetails.getString("EXCEPTION") : "ads.common.text.failed")
                  );
               }
            }

            responseJSON.put("response", syncResponse);
            if (!syncResponse.isEmpty()) {
               responseJSON.put("eSTATUS", resourceBundle.getString("ads.appspane.error_page.synchronization_failed"));
            } else {
               responseJSON.put("sSTATUS", resourceBundle.getString("ads.statuscode.displaytext.success"));
            }
         } else {
            responseJSON.put("eSTATUS", resourceBundle.getString("ads.statuscode.displaytext.accessdenied"));
         }
      } catch (Exception var9) {
         responseJSON.put("eSTATUS", resourceBundle.getString("ads.statuscode.displaytext.undefined"));
         out.log(Level.SEVERE, "Exception while syncing the products ", var9.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseJSON);
      return null;
   }
}
