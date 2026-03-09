package com.manageengine.ads.fw.appspane;

import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.reverseproxy.ReverseProxyHandler;
import com.manageengine.ads.fw.ssl.HostVerifier;
import com.manageengine.ads.fw.ssl.TrustStoreUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ProductAccessHostHandler;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONArray;
import org.json.JSONObject;

public class AppsPaneProvider {
   public JSONArray getTopPaneProducts(HttpServletRequest request) {
      Logger logger = Logger.getLogger("ADSLogger");
      JSONArray topPaneProducts = new JSONArray();

      try {
         URI requestURI = URI.create(ProxyUtil.getRequestURL(request).toString());
         String requestHost = requestURI.getHost();
         boolean isRequestHostAvailable = ProductAccessHostHandler.containsHost(CommonUtil.getProductId(), requestHost);
         boolean isLocalOrLoopbackAddress = ProductAccessHostHandler.isLocalHostOrLoopBackAddress(requestHost);
         if (isRequestHostAvailable) {
            ProductAccessHostHandler.updateHostUsageTime(CommonUtil.getProductId(), requestHost, null);
         }

         ArrayList<String> appsPaneProductHostNames = ProductAccessHostHandler.getAllHosts(CommonUtil.getProductId());
         boolean isAppsPaneProductHttps = requestURI.toURL().getProtocol().equalsIgnoreCase("HTTPS");
         boolean isAllChildProductsInHttps = true;
         boolean isAllChildProductsInHttp = true;
         boolean isProductsIntegrated = false;
         String oldParentHost = null;
         String newParentHost = null;
         JSONObject productDetails = JumpToHandler.getProductSettingsWPC(request, false);
         boolean isRequestFromContextBaseReverseProxy = ReverseProxyHandler.isRequestFromContextBaseReverseProxy(request);
         Iterator<String> it = productDetails.keys();
         ArrayList<Long> list = getAppsPanePriority();
         boolean isPriorityListEmpty = list.isEmpty();
         HashMap<String, String> productIdVsKeyMap = new HashMap<>();
         JSONObject appsPaneProductsDetails = new JSONObject();
         JSONObject modifiedProductUrls = new JSONObject();
         JSONObject contextBaseReverseProxyDetails = null;
         if (CommonUtil.isParentProduct()) {
            contextBaseReverseProxyDetails = ReverseProxyHandler.getContextBasedConfig().getJSONObject("CONFIG");
            request.setAttribute("IS_RP_DETAILS_SUPPORTED", "true");
         } else {
            try {
               Properties params = new Properties();
               JSONObject paramsObj = new JSONObject();
               params.put("params", paramsObj);
               RestAPI api = new RestAPI();
               api.execute(CommonUtil.getParentProductId(), "GET_REVERSE_PROXY_DETAILS", params);
               contextBaseReverseProxyDetails = new JSONObject(api.getResponseText());
               if (contextBaseReverseProxyDetails.has("CONTEXT_BASED_CONFIG")) {
                  request.setAttribute("IS_RP_DETAILS_SUPPORTED", "true");
                  contextBaseReverseProxyDetails = contextBaseReverseProxyDetails.optJSONObject("CONTEXT_BASED_CONFIG");
               } else {
                  request.setAttribute("IS_RP_DETAILS_SUPPORTED", false);
                  contextBaseReverseProxyDetails = null;
               }
            } catch (Exception var49) {
               logger.log(Level.SEVERE, "Exception While Fetching RP Details From Parent Product", (Throwable)var49);
               request.setAttribute("IS_RP_DETAILS_SUPPORTED", false);
            }
         }

         JSONObject productVsCBStatus = new JSONObject();
         if (contextBaseReverseProxyDetails != null
            && contextBaseReverseProxyDetails.optBoolean("IS_ENABLED")
            && contextBaseReverseProxyDetails.has("PRODUCT_CONFIG")) {
            JSONArray productConfigs = contextBaseReverseProxyDetails.getJSONArray("PRODUCT_CONFIG");

            for (int i = 0; i < productConfigs.length(); i++) {
               JSONObject productConfig = productConfigs.getJSONObject(i);
               String productName = productConfig.getString("PRODUCT_NAME");
               if (CommonUtil.isSameProduct(productName)) {
                  JSONObject urlProps = new JSONObject();
                  urlProps.put("HOST", CommonUtil.isParentProduct() ? requestHost : contextBaseReverseProxyDetails.optString("HOST"));
                  urlProps.put("PROTOCOL", contextBaseReverseProxyDetails.optString("PROTOCOL"));
                  urlProps.put("PORT", contextBaseReverseProxyDetails.optString("PORT"));
                  urlProps.put("CONTEXT", productConfig.optString("CONTEXT"));
                  request.setAttribute("APPS_PANE_PRODUCT_RP_URL", CommonUtil.constructURL(urlProps).toString().toLowerCase());
               }

               productVsCBStatus.put(productName, productConfig.optBoolean("IS_ENABLED"));
            }
         }

         Long userId = UserHandler.getUserId();

         while (it.hasNext()) {
            String key = it.next();
            JSONObject product = productDetails.getJSONObject(key);
            String productId = product.optString("PRODUCT_ID");
            Long productID = Long.valueOf(productId);
            if (TechnicianUtil.isProductDelegated(userId, Long.parseLong(productId))) {
               String productName = product.optString("PRODUCT_NAME");
               boolean isContextBaseReverseProxyEnabled = productVsCBStatus.optBoolean(product.optString("PRODUCT_NAME"));
               product.put("IS_HOST_AVAILABLE", isRequestHostAvailable);
               product.put("IS_CONTEXT_BASE_REVERSE_PROXY_ENABLED", isContextBaseReverseProxyEnabled);
               if ((!isContextBaseReverseProxyEnabled || !isRequestFromContextBaseReverseProxy) && product.optBoolean("IS_INTEGRATED", false)) {
                  String protocol = product.optString("PROTOCOL", null);
                  String host = product.optString("HOST", null);
                  boolean isRemotelyHosted = !CommonUtil.isSameHost(host);
                  product.put("IS_REMOTELY_HOSTED", isRemotelyHosted);
                  int port = product.optInt("PORT");
                  String context = product.optString("CONTEXT", null);
                  boolean isHostCrossOrigin = !HostVerifier.isSameHostOrTopLevelDomain(host, requestHost);
                  boolean isHttps = protocol.equalsIgnoreCase("HTTPS");
                  ArrayList<String> certHostNames = null;
                  isProductsIntegrated = true;
                  if (isHttps && CommonUtil.isParentProduct() && JumpToHandler.isProductRunning(productID)) {
                     try {
                        JSONObject certDetails = TrustStoreUtil.getCertificateDetails(CommonUtil.constructURL(protocol, host, port, context).toString());
                        certHostNames = JumpToHandler.getCertificateHostNames(certDetails);
                     } catch (Exception var48) {
                        certHostNames = new ArrayList<>();
                     }
                  }

                  ArrayList<String> productHosts = ProductAccessHostHandler.getAllHosts(productID);
                  if (CommonUtil.isSameProduct(productID)) {
                     isAppsPaneProductHttps = isHttps;
                  } else {
                     isAllChildProductsInHttps = isAllChildProductsInHttps && isHttps;
                     isAllChildProductsInHttp = isAllChildProductsInHttp && !isHttps;
                  }

                  if (!isRemotelyHosted && !ReverseProxyHandler.isRequestFromReverseProxy(request) && (isLocalOrLoopbackAddress || isRequestHostAvailable)) {
                     productHosts.add(requestHost);
                  }

                  if (isHostCrossOrigin) {
                     boolean isHostChanged = false;
                     ArrayList<String> validAppsPaneProductHostNames = new ArrayList<>();

                     for (String hostname : productHosts) {
                        boolean isHostNameInCertificate = isHttps && certHostNames != null ? HostVerifier.isValidCertHostName(hostname, certHostNames) : true;
                        if (!isHostChanged && HostVerifier.isSameHostOrTopLevelDomain(hostname, requestHost)) {
                           if (productId.equals(CommonUtil.getParentProductId().toString())) {
                              oldParentHost = product.optString("HOST");
                              newParentHost = hostname;
                           }

                           product.put("HOST", hostname);
                           String modifiedProductUrl = JumpToHandler.getProductJumpToURL(product, request);
                           product.put("URL", modifiedProductUrl);
                           modifiedProductUrls.put(productName, modifiedProductUrl);
                           isHostChanged = true;
                        }

                        for (String appsPaneProductHost : appsPaneProductHostNames) {
                           if (HostVerifier.isSameHostOrTopLevelDomain(appsPaneProductHost, hostname) && (!isHttps || isHttps && isHostNameInCertificate)) {
                              validAppsPaneProductHostNames.add(appsPaneProductHost);
                           }
                        }
                     }

                     appsPaneProductHostNames.retainAll(validAppsPaneProductHostNames);
                     if (!isHostChanged) {
                        product.put("CROSS_ORIGIN_ERROR", true);
                     }
                  }

                  if (isAppsPaneProductHttps && !isHttps) {
                     product.put("ACCESS_PRODUCT_NOT_HTTPS", true);
                  } else if (!isAppsPaneProductHttps && isHttps) {
                     product.put("APPSPANE_PRODUCT_NOT_HTTPS", true);
                  }
               }

               if (isPriorityListEmpty) {
                  list.add(Long.parseLong(key));
                  productIdVsKeyMap.put(productId, key);
                  appsPaneProductsDetails.put(key, product);
               } else {
                  appsPaneProductsDetails.put(productId, product);
               }
            }
         }

         request.getSession().setAttribute("APPS_PANE_MODIFIED_URLS", modifiedProductUrls);
         JSONObject appsPaneProductDetails;
         String parentProductURL;
         if (isPriorityListEmpty) {
            appsPaneProductDetails = (JSONObject)appsPaneProductsDetails.get(productIdVsKeyMap.get(CommonUtil.getProductId().toString()));
            parentProductURL = appsPaneProductsDetails.optJSONObject(productIdVsKeyMap.get(CommonUtil.getParentProductId().toString())).optString("URL");
         } else {
            appsPaneProductDetails = (JSONObject)appsPaneProductsDetails.get(CommonUtil.getProductId().toString());
            parentProductURL = appsPaneProductsDetails.optJSONObject(CommonUtil.getParentProductId().toString()).optString("URL");
         }

         request.setAttribute(
            "REVERSEPROXY_REDIRECTION_URL",
            Base64.encodeBase64String(
               (CommonUtil.isParentProduct() ? CommonUtil.getProductAccessUrl(true) : CommonUtil.getProductURL(CommonUtil.getParentProductId())).getBytes()
            )
         );
         if (!isRequestFromContextBaseReverseProxy
            && isProductsIntegrated
            && (!isAppsPaneProductHttps && isAllChildProductsInHttp || isAppsPaneProductHttps && isAllChildProductsInHttps)
            && appsPaneProductHostNames.size() > 0
            && !appsPaneProductHostNames.contains(requestHost)) {
            request.setAttribute(
               "VALID_HOSTS",
               this.getFormattedUrls(appsPaneProductHostNames, appsPaneProductDetails.getString("URL"), appsPaneProductDetails.getString("HOST"))
            );
         }

         if (isPriorityListEmpty) {
            Collections.sort(list);
         }

         for (Long key : list) {
            if (appsPaneProductsDetails.has(key.toString())) {
               JSONObject updatedDetails = appsPaneProductsDetails.getJSONObject(key.toString());
               boolean isIntegrated = updatedDetails.optBoolean("IS_INTEGRATED", false);
               boolean isPrimaryProduct = updatedDetails.optBoolean("IS_PRIMARY_PRODUCT", false);
               boolean isEnabled = updatedDetails.optBoolean("IS_ENABLED", false);
               boolean isActivated = CommonUtil.isProductActivated(updatedDetails.getLong("PRODUCT_ID"));
               updatedDetails.put("IS_ACTIVATED", isActivated);
               if (CommonUtil.getParentAppName().equalsIgnoreCase(updatedDetails.getString("PRODUCT_NAME"))) {
                  updatedDetails.put("PARENT_APP_URL", parentProductURL);
               }

               if ((!isIntegrated || !isActivated) && newParentHost != null) {
                  String url = updatedDetails.optString("URL");
                  url = url.replace(oldParentHost, newParentHost);
                  updatedDetails.put("URL", url);
               }

               if (isIntegrated || isPrimaryProduct) {
                  topPaneProducts.put(updatedDetails);
               }
            }
         }
      } catch (Exception var50) {
         var50.printStackTrace();
      }

      return topPaneProducts;
   }

   private JSONArray getFormattedUrls(ArrayList<String> hostList, String url, String host) {
      JSONArray array = new JSONArray();

      for (String hostName : hostList) {
         array.put(url != null && host != null ? url.replace(host, hostName) : hostName);
      }

      return array;
   }

   public JSONArray getBottomPaneProducts(HttpServletRequest request) {
      JSONArray bottomPaneProducts = new JSONArray();

      try {
         if (Boolean.parseBoolean(CommonUtil.getProductParamValue("SHOW_FREETOOLS", String.valueOf(false)))) {
            ADSResourceBundle rb = I18N.getInstance().getBundle(request);
            JSONObject details = new JSONObject();
            details.put("CUSTOM_PRODUCT_ID", "1");
            details.put("PRODUCT_NAME", "ManageEngine Free Active Directory Tools");
            details.put("DISPLAY_NAME", rb.getString("ads.jumpto.promotion.relatedfreetools"));
            details.put("ICON_STYLE", "admpfreetools");
            details.put("ICON_DISPLAY_NAME", "AD Tools");
            details.put("IS_ENABLED", "true");
            details.put("URL", "/RestAPI/WC/Support?mTCall=openFreeTool");
            details.put("IS_CUSTOM_APP", "true");
            details.put("ON_CLICK_ACTION", "OPEN_URL");
            bottomPaneProducts.put(details);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return bottomPaneProducts;
   }

   public String updateAppsPanePriority(ArrayList productList) {
      String status = "failed";

      try {
         AppsPaneHandler.updateAppsPanePriority(productList);
         status = "success";
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return status;
   }

   public String addAppspanePriority(Long productId) {
      String status = "failed";

      try {
         AppsPaneHandler.addAppspanePriority(productId);
         status = "success";
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return status;
   }

   public static ArrayList getAppsPanePriority() {
      ArrayList<Long> list = null;

      try {
         list = AppsPaneHandler.getAppsPanePriority();
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return list;
   }

   public void updateProductUrlsIfModified(HttpServletRequest request, JSONObject integratedProducts) {
      JSONObject modifiedUrls = (JSONObject)request.getSession().getAttribute("APPS_PANE_MODIFIED_URLS");
      JSONArray relatedProducts = integratedProducts.optJSONArray("RELATED_PRODUCTS");
      if (!JSONUtil.isNullOrEmpty(relatedProducts)) {
         for (int index = 0; index < relatedProducts.length(); index++) {
            JSONObject product = relatedProducts.getJSONObject(index);
            String productName = product.optString("PRODUCT_NAME");
            if (modifiedUrls.has(productName)) {
               product.put("URL", modifiedUrls.get(productName));
            }
         }
      }
   }
}
