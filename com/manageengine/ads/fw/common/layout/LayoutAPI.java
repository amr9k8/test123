package com.manageengine.ads.fw.common.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.layout.customization.TabsHandler;
import com.manageengine.ads.fw.common.layout.customization.WidgetOptions;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.taglib.LayoutTag;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringReader;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.batik.transcoder.Transcoder;
import org.apache.batik.transcoder.TranscoderInput;
import org.apache.batik.transcoder.TranscoderOutput;
import org.apache.batik.transcoder.image.JPEGTranscoder;
import org.json.JSONObject;

public class LayoutAPI {
   private static final Logger LOGGER = Logger.getLogger(LayoutAPI.class.getName());
   private static volatile LayoutAPI instance = null;
   private static final LayoutAdapter LAYOUT_ADAPTER_IMPL;
   private static final EmbedDashboardAdapter EMBED_DASHBOARD_ADAPTER;

   public static LayoutAPI getInstance() {
      if (instance == null) {
         synchronized (LayoutAPI.class) {
            if (instance == null) {
               instance = new LayoutAPI();
            }
         }
      }

      return instance;
   }

   public LayoutAdapter getLayoutAdapter() {
      return LAYOUT_ADAPTER_IMPL;
   }

   public void createEmbedLink(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         JSONObject result = EmbedDashboardUtils.createEmbedLink(params);
         if (CommonUtil.isRequestFromReverseProxy(request) && request.getHeader("ProductContext") != null) {
            result.put("CONTEXT", request.getHeader("ProductContext"));
         }

         responseBuilder.setStatus(result);
      } catch (BaseStatusCode var7) {
         responseBuilder.setStatus(var7);
         LOGGER.log(Level.INFO, "Exception in create/update the Embed Link", (Throwable)var7);
      }

      CommonUtil.setResponseJSON(response, responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }

   public void updateEmbedLink(HttpServletRequest request, HttpServletResponse response) throws Exception {
      this.createEmbedLink(request, response);
   }

   public void regenerateEmbedLink(HttpServletRequest request, HttpServletResponse response) throws Exception {
      this.createEmbedLink(request, response);
   }

   public void deleteEmbedLink(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ResponseBuilder responseBuilder = new ResponseBuilder();
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);

      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         EmbedDashboardUtils.deleteEmbedLink(params);
      } catch (DataAccessException var6) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
         LOGGER.log(Level.INFO, "Exception occured while delete the embed link ", (Throwable)var6);
      }

      CommonUtil.setResponseJSON(response, responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }

   public void getCreatedUrls(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ResponseBuilder responseBuilder = new ResponseBuilder();
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      JSONObject params = new JSONObject(request.getParameter("params"));

      try {
         JSONObject result = EmbedDashboardUtils.getCreatedUrls(params);
         if (CommonUtil.isRequestFromReverseProxy(request) && request.getHeader("ProductContext") != null) {
            result.put("CONTEXT", request.getHeader("ProductContext"));
         }

         responseBuilder.setStatus(result);
      } catch (BaseStatusCode var7) {
         LOGGER.log(Level.INFO, "Exception occured while getting the embed links ", (Throwable)var7);
         responseBuilder.setStatus(var7);
      }

      CommonUtil.setResponseJSON(response, responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }

   public void getI18NKeys(HttpServletRequest request, HttpServletResponse response) {
      try {
         String componentParams = request.getParameter("params");
         JSONObject params = new JSONObject(componentParams);
         CommonUtil.setResponseJSON(response, EmbedDashboardUtils.getI18NKeys(params).toString());
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "Exception while getting I18Keys", (Throwable)var5);
      }
   }

   public void getDefaultEmbedValues(HttpServletRequest request, HttpServletResponse response) throws Exception {
      CommonUtil.setResponseJSON(response, EmbedDashboardUtils.getDefaultEmbedValues().toString());
   }

   public String loadEmbedComponent(HttpServletRequest request, HttpServletResponse response) throws BaseStatusCode {
      try {
         String componentParams = request.getParameter("params");
         JSONObject params = new JSONObject(componentParams);
         EmbedDashboardUtils.getEmbedDashboardAdapter().preProcess(request, params);
         LAYOUT_ADAPTER_IMPL.preProcessComponent(params);
         return loadComponent(params, request, response);
      } catch (BaseStatusCode var6) {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         responseBuilder.setStatus(var6);
         CommonUtil.setResponseJSON(response, responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
         throw var6;
      }
   }

   public String getEmbedDashboard(HttpServletRequest request, HttpServletResponse response) {
      String forward = "failure";

      try {
         Layout layout = new Layout();
         String accessToken = request.getParameter("accessToken");
         JSONObject result = accessToken != null
            ? Layout.getEmbedDashboard(accessToken)
            : EmbedDashboardUtils.getEmbedDashboardAdapter().checkEmbedDashboard(request, true);
         if (result.length() != 0) {
            request.setAttribute("id", result.getLong("UNIQUE_ID"));
            request.setAttribute("refresh", result.getLong("REFRESH_INTERVAL"));
            request.setAttribute("locale", result.optString("LOCALE", null));
            request.setAttribute("userId", result.getLong("USER_ID"));
            if (EMBED_DASHBOARD_ADAPTER != null) {
               EMBED_DASHBOARD_ADAPTER.setResponse(request, response);
            }

            forward = "success";
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var7);
      }

      return forward;
   }

   public String getEmbedWidget(HttpServletRequest request, HttpServletResponse response) {
      String forward = "failure";

      try {
         Layout layout = new Layout();
         String accessToken = request.getParameter("accessToken");
         JSONObject result = accessToken != null
            ? Layout.getEmbedWidget(accessToken)
            : EmbedDashboardUtils.getEmbedDashboardAdapter().checkEmbedDashboard(request, false);
         if (result.length() != 0) {
            request.setAttribute("id", result.getLong("UNIQUE_ID"));
            request.setAttribute("refresh", result.getLong("REFRESH_INTERVAL"));
            request.setAttribute("locale", result.optString("LOCALE", null));
            request.setAttribute("userId", result.getLong("USER_ID"));
            if (EMBED_DASHBOARD_ADAPTER != null) {
               EMBED_DASHBOARD_ADAPTER.setResponse(request, response);
            }

            forward = "success";
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var7);
      }

      return forward;
   }

   public String getAllLayoutUnderGroup(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         Long userId = UserHandler.getUserId();
         String layoutGroupName = params.optString("layoutGroupName", null);
         LayoutBean layoutBean = new LayoutBean();
         CommonUtil.setResponseJSON(response, layoutBean.getLayoutDetailsBasedOnGroup(String.valueOf(userId), layoutGroupName).toString());
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var7);
      }

      return null;
   }

   public String loadLayout(HttpServletRequest request, HttpServletResponse response) {
      String forward = "layout";

      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         JSONObject params = new JSONObject(request.getParameter("params"));
         Long userId = UserHandler.getUserId();
         String layoutName = params.optString("layoutName", null);
         LAYOUT_ADAPTER_IMPL.preProcessLayout(params);
         JSONObject postProcessLayoutParams = new JSONObject();
         postProcessLayoutParams.put("params", params);
         if (params.has("isEmber") && params.getBoolean("isEmber")) {
            String locale = params.optString("locale", null);
            params.put("layoutDomainName", request.getAttribute("layoutDomainName") == null ? null : String.valueOf(request.getAttribute("layoutDomainName")));
            boolean cloneIfEmpty = Boolean.parseBoolean(params.optString("CLONE_IF_EMPTY", null));
            if (cloneIfEmpty) {
               Long cloneUserId = Long.parseLong(params.optString("CLONE_USER_ID", null));
               CustomizationHandler.copyLayout(cloneUserId, userId);
            }

            if (!LAYOUT_ADAPTER_IMPL.isLoadLayoutAuthorised(params, request, response)) {
               return null;
            }

            ADSResourceBundle rb = locale != null ? I18N.getInstance().getBundle(I18NUtil.getLocale(locale)) : I18N.getInstance().getBundle(request);
            LayoutBean layoutBean = new LayoutBean();
            Boolean fillComponentData = Boolean.parseBoolean(request.getParameter("fillComponentData"));
            Boolean isExtensionWebTab = Boolean.FALSE;
            if (params.optBoolean("isWebTab")) {
               Long layoutId = params.optLong("layoutId");
               layoutName = Layout.getLayoutName(layoutId);
               isExtensionWebTab = LAYOUT_ADAPTER_IMPL.isExtensionTab(layoutId);
            }

            JSONObject layoutDetails = layoutBean.getLayoutDetails(String.valueOf(userId), layoutName, rb, fillComponentData, request);
            if (!this.isDashboardRequest(params)) {
               layoutDetails.remove("TABS");
               layoutDetails.put("LHSDATA", new String());
            }

            layoutDetails.put("isExtensionWebTab", isExtensionWebTab);
            layoutDetails.put("IS_FW_DASHBOARD", request.getAttribute("isFwDashboardRequest") == null ? false : request.getAttribute("isFwDashboardRequest"));
            layoutDetails.put("PARENT_APP_NAME", request.getAttribute("parentAppName") == null ? false : request.getAttribute("parentAppName"));
            postProcessLayoutParams.put("layoutDetails", new JSONObject(layoutDetails.toString()));
            LAYOUT_ADAPTER_IMPL.postProcessLayout(postProcessLayoutParams);
            responseBuilder.setCustomResponse(layoutDetails);
            requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
            return null;
         }

         request.setAttribute("USER_ID", userId);
         String layoutParams = request.getParameter("params");
         layoutParams = layoutParams.replaceAll("&quot;", "\"");
         params = new JSONObject(layoutParams);
         Long layoutTagId = params.has("layoutTagId") ? params.getLong("layoutTagId") : 1L;
         LayoutTag layoutTag = LayoutTag.getLayoutTag(layoutTagId);
         layoutTag.setParams(params);
         request.setAttribute("layoutTag", layoutTag);
         if (params.has("layoutType") && params.optString("layoutType").equals("flat")) {
            forward = forward + "flat";
         }

         LAYOUT_ADAPTER_IMPL.postProcessLayout(postProcessLayoutParams);
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var17);
      }

      return forward;
   }

   public String loadContainers(HttpServletRequest request, HttpServletResponse response) {
      String forward = "lhsContainers";

      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         JSONObject params = new JSONObject(request.getParameter("params"));
         Long tabId = params.getLong("tabId");
         if (!params.optBoolean("isEmbedDashboard") && !LAYOUT_ADAPTER_IMPL.isLoadContainersAuthorised(params, request, response)) {
            return null;
         }

         LAYOUT_ADAPTER_IMPL.preProcessContainers(params);
         JSONObject postProcessContainerParams = new JSONObject();
         postProcessContainerParams.put("params", params);
         if (params.has("isEmber") && params.getBoolean("isEmber")) {
            String locale = params.optString("locale", null);
            ADSResourceBundle rb = locale != null ? I18N.getInstance().getBundle(I18NUtil.getLocale(locale)) : I18N.getInstance().getBundle(request);
            LayoutBean layout = new LayoutBean();
            Long layoutId = params.optLong("LAYOUT_ID");
            if (layoutId != 0L && !TabsHandler.isTabInLayout(tabId, layoutId)) {
               JSONObject responseObject = new JSONObject().put("INVALID_TAB", true).put("DEFAULT_TAB_ID", TabsHandler.getTabIdWithLowestPriority(layoutId));
               postProcessContainerParams.put("RESPONSE_OBJECT", new JSONObject(responseObject.toString()));
               LAYOUT_ADAPTER_IMPL.postProcessContainers(postProcessContainerParams);
               CommonUtil.setResponseJSON(response, responseObject.toString());
            } else {
               JSONObject tabContainerDetails = layout.getTabContainerDetails(tabId, rb, false, request);
               postProcessContainerParams.put("RESPONSE_OBJECT", new JSONObject(tabContainerDetails.toString()));
               LAYOUT_ADAPTER_IMPL.postProcessContainers(postProcessContainerParams);
               responseBuilder.setCustomResponse(tabContainerDetails);
               requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
            }

            return null;
         }

         String containerParams = request.getParameter("params");
         containerParams = containerParams.replaceAll("&quot;", "\"");
         params = new JSONObject(containerParams);
         params.put("tabId", Long.parseLong(request.getParameter("tabId")));
         Long layoutTagId = params.has("layoutTagId") ? params.getLong("layoutTagId") : 1L;
         LayoutTag layoutTag = LayoutTag.getLayoutTag(layoutTagId);
         layoutTag.setParams(params);
         request.setAttribute("layoutTag", layoutTag);
         request.setAttribute("TAB_ID", Long.parseLong(request.getParameter("tabId")));
         if (params.has("layoutType") && params.optString("layoutType").equals("flat")) {
            forward = forward + "flat";
         }

         LAYOUT_ADAPTER_IMPL.postProcessContainers(postProcessContainerParams);
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var14);
      }

      return forward;
   }

   public String loadHeaderContainers(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         JSONObject params = new JSONObject(request.getParameter("params"));
         if (!LAYOUT_ADAPTER_IMPL.isLoadHeaderContainersAuthorised(params, request, response)) {
            return null;
         }

         String locale = params.optString("locale", null);
         ADSResourceBundle rb = locale != null ? I18N.getInstance().getBundle(I18NUtil.getLocale(locale)) : I18N.getInstance().getBundle(request);
         LayoutBean layout = new LayoutBean();
         Long tabId = params.getLong("tabId");
         responseBuilder.setCustomResponse(layout.getTabHeaderContainerDetails(tabId, rb));
         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var10);
      }

      return null;
   }

   public String loadComponent(HttpServletRequest request, HttpServletResponse response) {
      String forward = "unavailable";

      try {
         String componentParams = request.getParameter("params");
         componentParams = componentParams.replaceAll("&quot;", "\"");
         JSONObject params = new JSONObject(componentParams);
         if (!LAYOUT_ADAPTER_IMPL.isLoadComponentAuthorised(params, request, response)) {
            return null;
         }

         LAYOUT_ADAPTER_IMPL.preProcessComponent(params);
         forward = loadComponent(params, request, response);
         if (forward == null) {
            return null;
         }

         LOGGER.log(Level.FINE, "Component Params are " + componentParams);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in Load Component ", (Throwable)var6);
      }

      return forward;
   }

   public String loadWidget(HttpServletRequest request, HttpServletResponse response) {
      String forward = "newWidget";

      try {
         String componentParams = request.getParameter("params");
         componentParams = componentParams.replaceAll("&quot;", "\"");
         JSONObject params = new JSONObject(componentParams);
         Long layoutTagId = params.has("layoutTagId") ? params.getLong("layoutTagId") : -1L;
         LayoutTag layoutTag = LayoutTag.getLayoutTag(layoutTagId);
         layoutTag.setParams(params);
         request.setAttribute("layoutTag", layoutTag);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var8);
      }

      return forward;
   }

   public String getUnusedWidgetDetails(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         String locale = params.optString("locale", null);
         ADSResourceBundle rb = locale != null ? I18N.getInstance().getBundle(I18NUtil.getLocale(locale)) : I18N.getInstance().getBundle(request);
         JSONObject widgetsList = WidgetOptions.getUnusedWidgetDetails(params, rb);
         CommonUtil.setResponseJSON(response, widgetsList.toString());
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var7);
      }

      return null;
   }

   public String updateEmbedWidgetDetails(HttpServletRequest request, HttpServletResponse response) {
      try {
         Layout layout = new Layout();
         JSONObject params = new JSONObject(request.getParameter("params"));
         JSONObject result = Layout.updateEmbedWidgetDetails(params);

         try {
            if (CommonUtil.isRequestFromReverseProxy(request) && request.getHeader("ProductContext") != null) {
               result.put("CONTEXT", request.getHeader("ProductContext"));
            }
         } catch (Exception var7) {
            LOGGER.log(Level.SEVERE, " Error in getting reverse Proxy Url", (Throwable)var7);
         }

         CommonUtil.setResponseJSON(response, result.toString());
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var8);
      }

      return null;
   }

   public String getEmbedWidgetDetails(HttpServletRequest request, HttpServletResponse response) {
      try {
         Layout layout = new Layout();
         JSONObject result;
         if (EMBED_DASHBOARD_ADAPTER != null) {
            result = request.getParameter("accessToken") != null
               ? EmbedDashboardUtils.getEmbedDetails(request.getParameter("accessToken"), false)
               : Layout.getEmbedWidgetDetails(Long.parseLong(request.getParameter("UNIQUE_ID")));
            EMBED_DASHBOARD_ADAPTER.setEmbedDetails(result, false);
         } else {
            result = Layout.getEmbedWidgetDetails(Long.parseLong(request.getParameter("UNIQUE_ID")));
         }

         CommonUtil.setResponseJSON(response, result.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var5);
      }

      return null;
   }

   public String updateEmbedDashboardDetails(HttpServletRequest request, HttpServletResponse response) {
      try {
         Layout layout = new Layout();
         JSONObject params = new JSONObject(request.getParameter("params"));
         JSONObject result = Layout.updateEmbedDashboardDetails(params);

         try {
            if (CommonUtil.isRequestFromReverseProxy(request) && request.getHeader("ProductContext") != null) {
               result.put("CONTEXT", request.getHeader("ProductContext"));
            }
         } catch (Exception var7) {
            LOGGER.log(Level.SEVERE, " Error in getting reverse Proxy Url", (Throwable)var7);
         }

         CommonUtil.setResponseJSON(response, result.toString());
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var8);
      }

      return null;
   }

   public String getEmbedDashboardDetails(HttpServletRequest request, HttpServletResponse response) {
      try {
         Layout layout = new Layout();
         JSONObject result;
         if (EMBED_DASHBOARD_ADAPTER != null) {
            result = request.getParameter("accessToken") != null
               ? EmbedDashboardUtils.getEmbedDetails(request.getParameter("accessToken"), true)
               : Layout.getEmbedDashboardDetails(Long.parseLong(request.getParameter("UNIQUE_ID")));
            EMBED_DASHBOARD_ADAPTER.setEmbedDetails(result, true);
         } else {
            result = Layout.getEmbedDashboardDetails(Long.parseLong(request.getParameter("UNIQUE_ID")));
         }

         CommonUtil.setResponseJSON(response, result.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var5);
      }

      return null;
   }

   public static String loadComponent(JSONObject params, HttpServletRequest request, HttpServletResponse response) {
      String forward = "unavailable";
      String status = null;

      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         Long conId = Long.parseLong(params.get("containerId").toString());
         Long layoutTagId = params.has("layoutTagId") ? params.getLong("layoutTagId") : 1L;
         LayoutTag layoutTag = LayoutTag.getLayoutTag(layoutTagId);
         layoutTag.setParams(params);
         request.setAttribute("layoutTag", layoutTag);
         JSONObject containerComponent = new LayoutBean().getContainerComponent(conId);
         if (containerComponent.length() != 0) {
            String dataProvider = containerComponent.optString("DATA_PROVIDER_CLASS", null);

            try {
               if (containerComponent.has("COMPONENT_ID")) {
                  params.put("componentId", containerComponent.getLong("COMPONENT_ID"));
               }
            } catch (Exception var21) {
               LOGGER.log(Level.FINER, "Ignored Exception", (Throwable)var21);
            }

            params.put("COMP_ID", containerComponent.get("COMP_ID"));
            params.put("MODULE_ID", containerComponent.getLong("MODULE_ID"));
            Class classToInvoke = Class.forName(dataProvider);
            ComponentDataProvider componentDataProvider = (ComponentDataProvider)classToInvoke.newInstance();
            JSONObject dataModel = componentDataProvider.getDataModel(request, params);
            if (componentDataProvider.isDataAvailable()) {
               if (containerComponent.has("NAME")) {
                  forward = containerComponent.optString("NAME", null);
               }

               if (containerComponent.has("GENERATOR_CLASS") && !dataModel.optBoolean("SKIP_COMPONENT_GENERATOR")) {
                  try {
                     String generator = containerComponent.optString("GENERATOR_CLASS", null);
                     classToInvoke = Class.forName(generator);
                     ADSResourceBundle rb = params.has("locale")
                        ? I18N.getInstance().getBundle(I18NUtil.getLocale(params.optString("locale", null)))
                        : I18N.getInstance().getBundle(request);
                     ComponentGenerator componentGenerator = (ComponentGenerator)classToInvoke.newInstance();
                     JSONObject componentModel = componentGenerator.generate(
                        dataModel.optBoolean("USE_RAW_DATA") ? dataModel.getJSONObject("RAW_DATA") : dataModel, rb
                     );
                     componentModel.put("ADDITIONAL_OPTIONS", LAYOUT_ADAPTER_IMPL.getContainerOptions(conId));
                     JSONObject postProcessComponentParams = new JSONObject();
                     postProcessComponentParams.put("params", params);
                     postProcessComponentParams.put("componentModel", new JSONObject(componentModel.toString()));
                     LAYOUT_ADAPTER_IMPL.postProcessComponent(postProcessComponentParams);
                     if (componentModel.has("responseType") && componentModel.optString("responseType").equalsIgnoreCase("JSON")) {
                        responseBuilder.setCustomResponse(componentModel);
                        requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
                        return null;
                     }

                     request.setAttribute("COMPONENT_MODEL", componentModel);
                     LOGGER.log(Level.INFO, "COMPONENT_MODEL {0}", componentModel);
                  } catch (Exception var20) {
                     forward = "unavailable";
                     LOGGER.log(Level.SEVERE, "Error in Generating the Component!");
                     status = "ads.home.layout.container.component_no_comp_avail";
                  }
               }

               request.setAttribute("DATA_MODEL", dataModel);
            } else {
               JSONObject postProcessComponentParams = new JSONObject();
               postProcessComponentParams.put("params", params);
               postProcessComponentParams.put("dataModel", new JSONObject(dataModel.toString()));
               LAYOUT_ADAPTER_IMPL.postProcessComponent(postProcessComponentParams);
               if (dataModel.has("responseType") && dataModel.optString("responseType").equalsIgnoreCase("JSON")) {
                  CommonUtil.setResponseJSON(response, dataModel.toString());
                  return null;
               }

               status = "ads.home.layout.container.component_no_rep_avail";
            }
         } else {
            status = "ads.home.layout.container.component_no_comp_avail";
         }

         if (status != null) {
            request.setAttribute("STATUS", status);
         }

         if ((forward.equalsIgnoreCase("unavailable") || forward.equalsIgnoreCase("quicklinks"))
            && params.has("layoutType")
            && params.optString("layoutType").equals("flat")) {
            forward = forward + "flat";
         }
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var22);
      }

      return forward;
   }

   protected boolean isDashboardRequest(JSONObject layoutParams) {
      boolean isDashboardRequest = false;
      if (layoutParams.has("layoutName")) {
         try {
            String layoutName = layoutParams.optString("layoutName", null);
            ArrayList<String> tableList = new ArrayList<>();
            tableList.add("ADSLayout");
            tableList.add("ADSLayoutGroup");
            Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_NAME"), layoutName, 0);
            DataObject dataObject = CommonUtil.getPersistence().get(tableList, criteria);
            if (!dataObject.containsTable("ADSLayoutGroup")) {
               isDashboardRequest = true;
            }
         } catch (DataAccessException var7) {
            LOGGER.log(Level.SEVERE, "Exception occured at LayoutAPI : ", (Throwable)var7);
         }
      }

      return isDashboardRequest;
   }

   public void exportGraphAsImage(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      String svg = request.getParameter("SVG");
      String outputFileName = exportSVGAsImage(svg);
      if (outputFileName != null) {
         String readableFileName = outputFileName;
         String title = request.getParameter("TITLE");
         if (title != null) {
            addTitleToImage(outputFileName, title);
            Date dt = new Date(System.currentTimeMillis());
            DateFormat df = new SimpleDateFormat("yyyy-MM-dd");
            readableFileName = title.replaceAll("\\s+", "_") + "_" + df.format(dt) + ".jpg";
         }

         response.setContentType("image/jpg");
         response.addHeader("Content-Disposition", "attachment; filename=" + readableFileName);
         InputStream inputStream = ObjectFactory.getInstance().getFileAdapter().readCommonFile(outputFileName);
         fillResponse(response, inputStream);
         DBUtil.safeClose(inputStream);
         ObjectFactory.getInstance().getFileAdapter().deleteCommonFile(outputFileName);
      } else {
         LOGGER.log(Level.INFO, "Unable to download chart");
         response.getWriter().println(rb.getString("ads.layout.chart_export.download_error.text"));
      }
   }

   private static String exportSVGAsImage(String svg) {
      OutputStream output = null;
      StringReader svgStringReader = null;

      String fileName;
      try {
         Transcoder transcoder = new JPEGTranscoder();
         svgStringReader = new StringReader(
            svg.replace("â\u0080¦", "...")
               .replace("rgba(249, 249, 249, .85)", "none")
               .replace("rgba(192,192,192,0.0001)", "none")
               .replace("clip-path=\"url(", "clip-path-dummy=\"url(")
               .replace("clip-path='url(", "clip-path-dummy='url(")
               .replace("â\u0080", "")
         );
         TranscoderInput transcoderInput = new TranscoderInput(svgStringReader);
         SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss");
         fileName = ObjectFactory.getServiceProperty("ads.dashboard_chart.output_dir", "")
            + "dashboard_"
            + dateFormat.format(System.currentTimeMillis())
            + "_"
            + UUID.randomUUID()
            + ".jpg";
         output = ObjectFactory.getInstance().getFileAdapter().writeCommonFile(fileName);
         TranscoderOutput transcoderOutput = new TranscoderOutput(output);
         transcoder.transcode(transcoderInput, transcoderOutput);
      } catch (Exception var13) {
         fileName = null;

         try {
            ObjectFactory.getInstance().getFileAdapter().deleteCommonFile(fileName);
         } catch (Exception var12) {
            LOGGER.log(Level.SEVERE, "Exception occured while deleting chart data :: ", (Throwable)var13);
         }

         LOGGER.log(Level.SEVERE, "Exception occured while downloading chart :: ", (Throwable)var13);
      } finally {
         DBUtil.safeClose(svgStringReader);
         DBUtil.safeClose(output);
      }

      return fileName;
   }

   private static void addTitleToImage(String outputFileName, String title) throws Exception {
      InputStream inputStream = ObjectFactory.getInstance().getFileAdapter().readCommonFile(outputFileName);
      BufferedImage image = ImageIO.read(inputStream);
      int padding = 60;
      int titleHeight = 90;
      int srcWidth = image.getWidth();
      int srcHeight = image.getHeight();
      int sizeDiff = padding * 2;
      int newWidth = srcWidth + sizeDiff;
      int newHeight = srcHeight + sizeDiff + titleHeight;
      BufferedImage result = new BufferedImage(newWidth, newHeight, 1);
      Graphics g = result.getGraphics();
      g.setColor(Color.WHITE);
      g.setFont(g.getFont().deriveFont(titleHeight / 2.0F));
      g.fillRect(0, 0, newWidth, padding + titleHeight);
      g.fillRect(0, padding + titleHeight, padding, newHeight);
      g.fillRect(padding, newHeight - padding, newWidth, newHeight);
      g.fillRect(newWidth - padding, padding, newWidth, newHeight - padding);
      g.drawImage(image, padding, padding + titleHeight, null);
      g.setColor(new Color(83, 83, 83));
      FontMetrics metrics = g.getFontMetrics(g.getFont());
      int x = (newWidth - metrics.stringWidth(title)) / 2;
      if (x < 0) {
         g.setFont(g.getFont().deriveFont(titleHeight / 4.0F));
         metrics = g.getFontMetrics(g.getFont());
         x = (newWidth - metrics.stringWidth(title)) / 2;
      }

      g.drawString(title, x, titleHeight);
      g.dispose();
      OutputStream out = ObjectFactory.getInstance().getFileAdapter().writeCommonFile(outputFileName);
      ImageIO.write(result, "jpg", out);
      DBUtil.safeClose(out);
   }

   private static void fillResponse(HttpServletResponse response, InputStream inputStream) throws IOException {
      try (
         BufferedInputStream bin = new BufferedInputStream(inputStream);
         BufferedOutputStream bout = new BufferedOutputStream(response.getOutputStream());
      ) {
         byte[] buff = new byte[32768];

         int len;
         while ((len = bin.read(buff)) > 0) {
            bout.write(buff, 0, len);
         }
      }
   }

   static {
      LayoutAdapter customLayoutAdapter = null;
      EmbedDashboardAdapter embedDashboardAdapter = null;

      try {
         customLayoutAdapter = (LayoutAdapter)ObjectFactory.getInstance().getImpl("LAYOUT_ADAPTER_IMPL_CLASS");
         embedDashboardAdapter = EmbedDashboardUtils.getEmbedDashboardAdapter();
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in creating layout adapter instance ", (Throwable)var6);
      } finally {
         LAYOUT_ADAPTER_IMPL = customLayoutAdapter;
         EMBED_DASHBOARD_ADAPTER = embedDashboardAdapter;
      }
   }
}
