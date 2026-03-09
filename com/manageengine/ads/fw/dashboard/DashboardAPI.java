package com.manageengine.ads.fw.dashboard;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIErrorHandlerImpl;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.layout.LayoutAPI;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.layout.LayoutBean;
import com.manageengine.ads.fw.license.promotion.LicensePromotionHandler;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.service.ADSProductIntegration;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.ads.fw.version.VersionManager;
import java.net.SocketTimeoutException;
import java.net.URLEncoder;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class DashboardAPI extends LayoutAPI {
   private static final Logger LOGGER = Logger.getLogger(DashboardAPI.class.getName());
   private static volatile DashboardAPI instance = null;

   protected DashboardAPI() {
   }

   public static DashboardAPI getInstance() {
      if (instance == null) {
         synchronized (DashboardAPI.class) {
            if (instance == null) {
               instance = new DashboardAPI();
            }
         }
      }

      return instance;
   }

   public String unspecified(HttpServletRequest request, HttpServletResponse response) {
      request.setAttribute("tabId", DashboardHandler.getIntegratedTabId());
      return "dashboard";
   }

   @Override
   public String loadLayout(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         if (params.has("isEmber") && params.getBoolean("isEmber")) {
            String userId = params.optString("userId", null);
            String locale = params.optString("locale", null);
            String layoutName = params.optString("layoutName", null);
            if (params.has("layoutId")) {
               layoutName = DBUtil.getColumnValue(
                     "ADSLayout", "LAYOUT_NAME", new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), params.optLong("layoutId"), 0)
                  )
                  .toString();
            }

            ADSResourceBundle rb = locale != null ? I18N.getInstance().getBundle(I18NUtil.getLocale(locale)) : I18N.getInstance().getBundle(request);
            LayoutBean layoutBean = new LayoutBean();
            JSONObject layoutDetails = layoutBean.getLayoutDetails(userId, layoutName, rb, false, request);
            JSONArray rhsData = layoutDetails.getJSONObject("RHSDATA").getJSONArray("DATA");
            JSONArray enabledRHSData = new JSONArray();
            boolean isDashboardRequest = DashboardHandler.isDashboardRequest(params);
            if (isDashboardRequest) {
               JSONArray tabs = layoutDetails.getJSONArray("TABS");
               String customLayoutName = "LAYOUT_" + userId;
               JSONObject customLayoutDetails = layoutBean.getLayoutDetails(userId, customLayoutName, rb, false, request);
               if (customLayoutDetails != null) {
                  JSONArray customTabs = customLayoutDetails.optJSONArray("TABS");
                  if (customTabs != null && !customTabs.isEmpty()) {
                     for (int i = 0; i < customTabs.length(); i++) {
                        tabs.put(customTabs.getJSONObject(i));
                     }
                  }
               }

               JSONArray enabledTabs = new JSONArray();
               boolean isNoProductDelegated = true;

               for (int i = 0; i < tabs.length(); i++) {
                  JSONObject tab = tabs.getJSONObject(i);
                  JSONObject productDetails = DashboardHandler.getProductDetails(tab.getLong("TAB_ID"));
                  if (!productDetails.has("PRODUCT_ID")) {
                     enabledTabs.put(tab);
                  } else if (TechnicianUtil.isProductDelegated(Long.parseLong(userId), productDetails.getLong("PRODUCT_ID"))) {
                     try {
                        RestAPIUtil.getAPIId(productDetails.getLong("PRODUCT_ID"), "LOAD_DASHBOARD_CONTAINERS");
                     } catch (Exception var23) {
                        continue;
                     }

                     if ((productDetails.getBoolean("IS_PRIMARY_PRODUCT") || productDetails.getBoolean("IS_PRODUCT_INTEGRATED"))
                        && productDetails.has("IS_ENABLED")
                        && productDetails.getBoolean("IS_ENABLED")) {
                        isNoProductDelegated = false;
                        enabledTabs.put(tab);
                     }
                  }
               }

               if (isNoProductDelegated) {
                  String errorMessage = rb.getString("ads.home.layout.container.component_no_comp_avail");
                  JSONObject component = getServiceUnavailableComponent(errorMessage, "", "", new AtomicBoolean(true));
                  CommonUtil.setResponseText(response, component.toString());
                  return null;
               }

               layoutDetails.put("TABS", enabledTabs);
               layoutDetails.put("LHS_HEADER", DashboardHandler.getHeaderComponent(request, rb));
            } else {
               layoutDetails.remove("TABS");
            }

            for (int ix = 0; ix < rhsData.length(); ix++) {
               JSONArray row = rhsData.getJSONArray(ix);
               JSONArray enabledRow = new JSONArray();

               for (int j = 0; j < row.length(); j++) {
                  JSONObject rhsContainer = row.getJSONObject(j);
                  JSONObject productDetails = DashboardHandler.getQuickLinkDetails(rhsContainer.getLong("CONTAINER_ID"));
                  JSONObject promotionDetails = LicensePromotionHandler.getRhsPromotionDetails(rhsContainer.getLong("CONTAINER_ID"));
                  if (promotionDetails.optBoolean("PROMOTION")) {
                     enabledRow.put(rhsContainer);
                  } else {
                     try {
                        RestAPIUtil.getAPIId(productDetails.getLong("PRODUCT_ID"), "LOAD_DASHBOARD_CONTAINERS");
                     } catch (Exception var22) {
                        continue;
                     }

                     if ((productDetails.getBoolean("IS_PRIMARY_PRODUCT") || productDetails.getBoolean("IS_PRODUCT_INTEGRATED"))
                        && productDetails.has("IS_ENABLED")
                        && productDetails.getBoolean("IS_ENABLED")) {
                        enabledRow.put(rhsContainer);
                     }
                  }
               }

               enabledRHSData.put(enabledRow);
            }

            layoutDetails.getJSONObject("RHSDATA").put("DATA", enabledRHSData);
            layoutDetails.put("LHSDATA", new String());
            layoutDetails.put("ENABLE_EMBED_WIDGET", "true".equals(CommonUtil.getProductParamValue("ENABLE_EMBED_WIDGET")));
            layoutDetails.put("ENABLE_EMBED_DASHBOARD", "true".equals(CommonUtil.getProductParamValue("ENABLE_EMBED_DASHBOARD")));
            layoutDetails.put("ENABLE_MANAGE_DASHBOARD", false);
            layoutDetails.put("DISABLE_RHS", true);
            if (CommonUtil.getProductParamValue("ENABLE_MANAGE_DASHBOARD") != null && "true".equals(CommonUtil.getProductParamValue("ENABLE_MANAGE_DASHBOARD"))
               )
             {
               layoutDetails.put("ENABLE_MANAGE_DASHBOARD", true);
            }

            if (!isDashboardRequest) {
               layoutDetails.put("ENABLE_EMBED_WIDGET", false);
            }

            CommonUtil.setResponseText(response, layoutDetails.toString());
            return null;
         } else {
            return super.loadLayout(request, response);
         }
      } catch (Exception var24) {
         LOGGER.log(Level.SEVERE, "Exception occurred while loading layout : ", (Throwable)var24);
         return null;
      }
   }

   public String updateContainers(HttpServletRequest request, HttpServletResponse response) {
      try {
         Long pId = new Long(request.getParameter("pId"));
         JSONObject status = new JSONObject();
         status.put("pId", pId);
         switch (ADSProductIntegration.getStatus(pId)) {
            case 1000:
               status.put("status", "LOADING");
               break;
            case 1001:
               status.put("status", "LOAD_SUCCESS");
               break;
            case 1002:
               status.put("status", "LOAD_TIMEOUT");
               break;
            case 1003:
               status.put("status", "LOAD_FAILS");
               ADSProductIntegration.setStatus(pId, -1);
               break;
            case 2000:
               status.put("status", "DOMAIN_DISCOVERY");
               break;
            case 2001:
               status.put("status", "DOMAIN_SUCCESS");
               status.put("domainName", ADSDomainHandler.getDefaultDomainName());
               ADSProductIntegration.setStatus(pId, 3000);
               break;
            case 2003:
               status.put("status", "DOMAIN_FAILS");
               ADSProductIntegration.setStatus(pId, -1);
               break;
            case 3000:
               status.put("status", "NORMAL_FLOW");
               status.put("domainName", ADSDomainHandler.getDefaultDomainName());
               ADSProductIntegration.setStatus(pId, 3000);
         }

         CommonUtil.setResponseText(response, status.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while updating containers : ", (Throwable)var5);
      }

      return null;
   }

   @Override
   public String loadContainers(HttpServletRequest request, HttpServletResponse response) {
      String forwardPage = null;

      try {
         JSONObject layoutParams = new JSONObject(request.getParameter("params"));
         boolean isDashboardRequest = DashboardHandler.isDashboardRequest(layoutParams);
         if (!isDashboardRequest) {
            return super.loadContainers(request, response);
         }

         Long tabId = layoutParams.getLong("tabId");
         JSONObject productDetails = DashboardHandler.getProductDetails(tabId);
         String domainName = layoutParams.optString("domainName", null);
         boolean isDomainProduct = true;
         Long productId = 0L;
         if (!productDetails.has("PRODUCT_ID")) {
            HttpSession session = request.getSession();
            session.setAttribute("domainName", domainName);
            JSONObject tabContainers = DashboardHandler.getTabContainerDetails(tabId, request, layoutParams);
            if (tabContainers.optBoolean("isNoProductDelegated")) {
               ADSResourceBundle rb = I18N.getInstance().getBundle(request);
               String errorMessage = rb.getString("ads.home.layout.container.component_no_comp_avail");
               tabContainers = getServiceUnavailableComponent(errorMessage, "", "", new AtomicBoolean(true));
            }

            CommonUtil.setResponseText(response, tabContainers.toString());
            return null;
         }

         productId = productDetails.getLong("PRODUCT_ID");
         if (domainName != null && !CommonUtil.getProductParamValue(productDetails.getLong("PRODUCT_ID")).has("IS_DOMAIN_PRODUCT")) {
            try {
               layoutParams.getLong("domainName");
               isDomainProduct = false;
            } catch (Exception var20) {
               isDomainProduct = true;
            }
         }

         if (!isDomainProduct && domainName != null) {
            domainName = ADSDomainHandler.getDefaultDomainName();
         }

         HttpSession session = request.getSession();
         session.setAttribute("domainName", domainName);
         layoutParams.put("domainName", domainName);
         request.setAttribute("ADSProductIntegration", null);
         request.setAttribute("TAB_ID", tabId);
         if (productDetails.getBoolean("IS_ENABLED")) {
            if (productDetails.getBoolean("IS_PRODUCT_INTEGRATED")) {
               if (!JumpToHandler.isProductActivated(productId) && !productDetails.getBoolean("IS_REMOTELY_HOSTED")) {
                  productDetails.put("IS_ACTIVATED", false);
                  JSONObject promotionalComponent = getPromotionalComponent(tabId, productDetails);
                  promotionalComponent.getJSONObject("DATA").put("TAB_ID", tabId);
                  CommonUtil.setResponseText(response, promotionalComponent.toString());
               } else {
                  Properties params = new Properties();
                  if (layoutParams.has("isEmbedDashboard")) {
                     params = setEmbedDashboardParams(params, layoutParams.getLong("userId"));
                  }

                  layoutParams = DashboardHandler.getAdditionalParams(tabId, request, layoutParams);
                  params.put("params", layoutParams.toString());

                  try {
                     Boolean isServiceUnavilable = false;
                     RestAPI api = new RestAPI();
                     api.execute(productId, "LOAD_DASHBOARD_CONTAINERS", params);
                     if (api.getResponseText().equals("")) {
                        throw new Exception("00000010");
                     }

                     String responseText = api.getResponseText();

                     try {
                        JSONObject responseJSON = new JSONObject(responseText);
                        request.setAttribute("IS_JSON", true);
                        if (responseJSON.length() == 0) {
                           isServiceUnavilable = true;
                        }
                     } catch (Exception var19) {
                        LOGGER.log(Level.SEVERE, "Exception in DashboardAction:loadContainers conversion to JSON Object");
                     }

                     if (isServiceUnavilable) {
                        throw new Exception("00000002");
                     }

                     request.setAttribute("DASHBOARD_CONTENT", responseText);
                     if (layoutParams.has("isEmbedDashboard") || layoutParams.has("isEmber") && layoutParams.getBoolean("isEmber")) {
                        CommonUtil.setResponseText(response, responseText);
                     } else {
                        forwardPage = "promotion";
                     }
                  } catch (Exception var21) {
                     if (ADSProductIntegration.getStatus(productId) == -1 || ADSProductIntegration.getStatus(productId) == 3000) {
                        AtomicBoolean isI18NResolved = new AtomicBoolean(false);
                        String errorMessage = this.constructErrorMessage(var21, isI18NResolved, productId);
                        String requestedDomain = layoutParams.optString("domainName", "");
                        String requestedProduct = productDetails.optString("PRODUCT_NAME", null);
                        if (layoutParams.has("isEmber") && layoutParams.getBoolean("isEmber")) {
                           JSONObject component = getServiceUnavailableComponent(errorMessage, requestedDomain, requestedProduct, isI18NResolved);
                           CommonUtil.setResponseText(response, component.toString());
                        } else {
                           request.setAttribute("errorMessage", errorMessage);
                           request.setAttribute("requestedDomain", requestedDomain);
                           request.setAttribute("requestedProduct", requestedProduct);
                           forwardPage = "serviceUnavilable";
                        }
                     } else if (layoutParams.has("isEmber") && layoutParams.getBoolean("isEmber")) {
                        JSONObject promotionalComponent = getPromotionalComponent(tabId, productDetails);
                        promotionalComponent.getJSONObject("DATA").put("INTEGRATION_STATUS", "Running");
                        promotionalComponent.getJSONObject("DATA").put("PRODUCT_URL", CommonUtil.getProductURL(productId));
                        promotionalComponent.getJSONObject("DATA").put("TAB_ID", tabId);
                        CommonUtil.setResponseText(response, promotionalComponent.toString());
                     } else {
                        request.setAttribute("ADSProductIntegration", "Running");
                        request.setAttribute("PRODUCT_DETAILS", productDetails);
                        forwardPage = "promotion";
                     }
                  }
               }
            } else if (layoutParams.has("isEmber") && layoutParams.getBoolean("isEmber")) {
               JSONObject promotionalComponent = getPromotionalComponent(tabId, productDetails);
               promotionalComponent.getJSONObject("DATA").put("TAB_ID", tabId);
               CommonUtil.setResponseText(response, promotionalComponent.toString());
            } else {
               request.setAttribute("PRODUCT_DETAILS", productDetails);
               forwardPage = "promotion";
            }
         }
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception occurred while loading containers : ", (Throwable)var22);
      }

      return forwardPage;
   }

   @Override
   public String loadComponent(HttpServletRequest request, HttpServletResponse response) {
      String forwardPage = null;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject layoutParams = new JSONObject(request.getParameter("params"));
         HttpSession session = request.getSession();
         if (!layoutParams.has("isRefreshed") && session.getAttribute("domainName") != null) {
            layoutParams.put("domainName", session.getAttribute("domainName").toString());
         }

         boolean isDashboardRequest = DashboardHandler.isDashboardRequest(layoutParams);
         if (layoutParams.has("IS_RHS") && layoutParams.getBoolean("IS_RHS") || !isDashboardRequest) {
            return super.loadComponent(request, response);
         }

         Long productId = 0L;
         Long tabId = layoutParams.getLong("tabId");
         JSONObject productDetails = DashboardHandler.getProductDetails(tabId);
         if (productDetails.has("PRODUCT_ID")) {
            productId = productDetails.getLong("PRODUCT_ID");
         } else {
            JSONObject ComponentDetails = DashboardHandler.getSecondaryComponentDetails(layoutParams.getLong("containerId"));
            layoutParams.put("containerId", ComponentDetails.getLong("CONTAINER_ID"));

            try {
               JSONObject domainName = new JSONObject(layoutParams.optString("domainName", new JSONObject().toString()));
               layoutParams.put("domainName", domainName.optString(ComponentDetails.optString("PRODUCT_TYPE", null), null));
            } catch (Exception var18) {
               LOGGER.log(Level.SEVERE, "Exception occured at DashboardAPI : ", (Throwable)var18);
            }

            productId = ComponentDetails.getLong("PRODUCT_ID");
         }

         layoutParams = DashboardHandler.getAdditionalParams(tabId, request, layoutParams);
         Properties params = new Properties();
         if (layoutParams.has("isEmbedDashboard")) {
            params = setEmbedDashboardParams(params, layoutParams.getLong("userId"));
         }

         params.put("params", URLEncoder.encode(layoutParams.toString()));

         try {
            RestAPI api = new RestAPI();
            api.execute(productId, "LOAD_DASHBOARD_COMPONENT", params);

            try {
               JSONObject responseJSON = new JSONObject(api.getResponseText());
               JSONObject errorMessage = responseJSON.getJSONObject("DATA");
               if (responseJSON.has("NAME") && errorMessage.has("COMPONENT_ERROR_MESSAGE")) {
                  errorMessage.put("COMPONENT_ERROR_MESSAGE", rb.getString(errorMessage.optString("COMPONENT_ERROR_MESSAGE", null)));
               } else {
                  errorMessage.put("USE_OFFSET_HEIGHT", true);
               }

               CommonUtil.setResponseText(response, responseJSON.toString());
            } catch (Exception var19) {
               CommonUtil.setResponseText(response, api.getResponseText());
            }
         } catch (Exception var20) {
            AtomicBoolean isI18NResolved = new AtomicBoolean(false);
            String errorMessage = this.constructErrorMessage(var20, isI18NResolved, productId);
            String requestedDomain = layoutParams.optString("domainName", "");
            String requestedProduct = productDetails.optString("PRODUCT_NAME", "");
            if (layoutParams.has("isEmber") && layoutParams.getBoolean("isEmber")) {
               JSONObject componentErrorMessage = getComponentErrorMessage(errorMessage, rb);
               CommonUtil.setResponseText(response, componentErrorMessage.toString());
            } else {
               request.setAttribute("errorMessage", errorMessage);
               request.setAttribute("requestedDomain", requestedDomain);
               request.setAttribute("requestedProduct", requestedProduct);
               forwardPage = "serviceUnavilable";
            }
         }
      } catch (Exception var21) {
         LOGGER.log(Level.SEVERE, "Exception occurred while loading components : ", (Throwable)var21);
      }

      return forwardPage;
   }

   public String updateSessionAttributes(HttpServletRequest request, HttpServletResponse response) {
      try {
         String params = request.getParameter("params");
         if (params != null) {
            String[] paramsArray = params.split(",");

            for (String paramName : paramsArray) {
               String paramValue = request.getParameter(paramName.trim());
               request.getSession().setAttribute(paramName, paramValue);
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occurred while updating session attributes : ", (Throwable)var10);
      }

      return null;
   }

   public String checkRefreshCompletion(HttpServletRequest request, HttpServletResponse response) {
      try {
         return this.loadComponent(request, response);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while checking refresh completion : ", (Throwable)var4);
         return null;
      }
   }

   protected String constructErrorMessage(Exception error, AtomicBoolean isI18NResolved, Long productId) {
      String msg = error.getMessage();

      try {
         if (!(error instanceof SocketTimeoutException) && !"Read timed out".equalsIgnoreCase(error.getMessage())) {
            JSONObject responseObj = null;

            try {
               responseObj = new JSONObject(error.getMessage());
            } catch (JSONException var10) {
               try {
                  msg = new RestAPIErrorHandlerImpl().getErrorProperties(msg).getProperty("STATUS_MESSAGE");
               } catch (Exception var9) {
                  msg = "ads.restapi.error.service_unavailable";
                  LOGGER.log(Level.SEVERE, "Exception in constructErrorMessage :", (Throwable)var9);
               }
            }

            if (responseObj != null && responseObj.has("ERROR_CODE") && responseObj.has("STATUS_MESSAGE") && responseObj.has("SEVERITY")) {
               isI18NResolved.set(responseObj.optBoolean("I18N_RESOLVED"));
               if (responseObj.get("ERROR_CODE").toString().equalsIgnoreCase("00000006")) {
                  try {
                     if (VersionManager.isVersionCompatible(productId)) {
                        msg = responseObj.getString("STATUS_MESSAGE");
                        isI18NResolved.set(false);
                     }
                  } catch (Exception var8) {
                     JSONObject exJson = new JSONObject(var8.getMessage());
                     msg = exJson.getString("STATUS_MESSAGE");
                     isI18NResolved.set(false);
                  }
               } else {
                  msg = responseObj.getString("STATUS_MESSAGE");
               }
            }
         } else {
            msg = new RestAPIErrorHandlerImpl().getErrorProperties("00000011").getProperty("STATUS_MESSAGE");
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occurred while constructing error message : ", (Throwable)var11);
      }

      return msg;
   }

   private static JSONObject getPromotionalComponent(Long tabId, JSONObject productDetails) {
      return getPromotionalComponent(tabId, productDetails, null);
   }

   private static JSONObject getPromotionalComponent(Long tabId, JSONObject productDetails, HttpServletRequest request) {
      JSONObject result = new JSONObject();

      try {
         result = DashboardHandler.getPromotionalComponent(tabId, productDetails, request);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting promotional component : ", (Throwable)var5);
      }

      return result;
   }

   protected static JSONObject getServiceUnavailableComponent(String errorMessage, String domainName, String productName, AtomicBoolean isI18NResolved) {
      JSONObject result = new JSONObject();

      try {
         JSONObject data = new JSONObject();
         data.put("ERROR_MESSAGE", errorMessage);
         data.put("DOMAIN_NAME", domainName);
         data.put("PRODUCT_NAME", productName);
         data.put("I18N_RESOLVED", isI18NResolved.get());
         result.put("CONTAINER_NAME", "service-unavailable");
         result.put("IS_CUSTOM", true);
         result.put("DATA", data);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting service un-available component : ", (Throwable)var6);
      }

      return result;
   }

   protected static JSONObject getComponentErrorMessage(String errorMessage, ADSResourceBundle rb) {
      JSONObject component = new JSONObject();

      try {
         JSONObject data = new JSONObject();
         data.put("COMPONENT_ERROR_MESSAGE", rb.getString(errorMessage));
         component.put("NAME", "service-unavailable");
         component.put("DATA", data);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting component error message : ", (Throwable)var4);
      }

      return component;
   }

   protected static Properties setEmbedDashboardParams(Properties params, Long userId) {
      try {
         String appDN = CommonUtil.getApplicationDomainName();
         Properties loginParams = CommonUtil.getLoginProperties(userId, "USER_ID");
         params.put("userName", loginParams.getProperty("NAME"));
         params.put("domainName", loginParams.getProperty("DOMAINNAME"));
         params.put("isProductUser", loginParams.getProperty("DOMAINNAME").equals(appDN) ? "true" : "false");
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while set ember dashboard params : ", (Throwable)var4);
      }

      return params;
   }
}
