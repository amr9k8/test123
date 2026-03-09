package com.manageengine.adssp.client.admin;

import com.manageengine.ads.fw.logforward.LogForwardHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.IntegrationHandler;
import com.manageengine.adssp.server.admin.SDPCloudHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.workflow.WorkflowConfigHandler;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class IntegrationServlet {
   private static Logger logger = Logger.getLogger(ConnectionServlet.class.getName());
   private static volatile IntegrationServlet instance = null;
   private static final String ELA = "ela";

   public static IntegrationServlet getInstance() {
      if (instance == null) {
         synchronized (IntegrationServlet.class) {
            if (instance == null) {
               instance = new IntegrationServlet();
            }
         }
      }

      return instance;
   }

   public void getProductSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         JSONObject productDetails = new JSONObject();
         if (request.getParameter("PRODUCT_NAME") != null) {
            String productName = request.getParameter("PRODUCT_NAME");
            if (IntegrationHandler.ME_PRODUCTS.get(productName) != null && !productName.equalsIgnoreCase("ela") && !"sdp-cloud".equalsIgnoreCase(productName)) {
               productDetails = IntegrationHandler.getAddOnList((String)IntegrationHandler.ME_PRODUCTS.get(productName));
               String meProductName = (String)IntegrationHandler.ME_PRODUCTS.get(productName);
               Long productId = productName != null ? CommonUtil.getProductId(meProductName) : null;
               JSONObject params = CommonUtil.getProductParamValue(productId);
               if (params.has("USERNAME")) {
                  productDetails.put("USERNAME", params.optString("USERNAME", null));
               }
            } else if ("sdp-cloud".equalsIgnoreCase(productName)) {
               SDPCloudHandler.getSDPCloudConfig(productDetails);
            } else if (productName.equalsIgnoreCase("ela") && LogForwardHandler.getInstance().getLogForwarderConfig("ELAForward") != null) {
               IntegrationHandler.fillELASettings(productDetails);
            } else if (productName.equalsIgnoreCase("syslog")) {
               IntegrationHandler.fillSyslogSettings(productDetails);
            } else if (productName.equalsIgnoreCase("splunk")) {
               IntegrationHandler.fillSplunkSettings(productDetails);
            } else if (productName.equalsIgnoreCase("hibp")) {
               productDetails.put("IS_HIBP_ENABLED", PPEHandler.isHIBPEnabled());
            }
         }

         responseObj.put("PRODUCT_SETTINGS", productDetails);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, ":: Exception in the getProductSettings:: " + var9.getMessage(), (Throwable)var9);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void updateProductSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         JSONObject requestObj = new JSONObject();
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObj);
         String status = "sSTATUS";
         String message = "adssp.admin.general.server_settgs.success_con_updated";
         if (requestObj.has("PRODUCT_NAME")) {
            String productName = requestObj.optString("PRODUCT_NAME", null);
            if (IntegrationHandler.ME_PRODUCTS.get(productName) != null) {
               requestObj.put("PRODUCT_NAME", IntegrationHandler.ME_PRODUCTS.get(productName));
               if (requestObj.has("PASSWORD")) {
                  requestObj.put("PASSWORD", ClientEncryptionHandler.getPlainText(requestObj.optString("PASSWORD")));
               }

               if (requestObj.has("API_KEY")) {
                  requestObj.put("API_KEY", ClientEncryptionHandler.getPlainText(requestObj.optString("API_KEY")));
               }

               if (productName.equalsIgnoreCase("ela")) {
                  message = "adssp.admin.integration_settings.ela.integration_success";
                  IntegrationHandler.saveELASettings(requestObj);
               } else if ("sdp-cloud".equalsIgnoreCase(productName)) {
                  requestObj.put("CLIENT_SECRET", ClientEncryptionHandler.getPlainText(requestObj.optString("CLIENT_SECRET")));
                  responseObj.put("SDP_CLOUD_DETAILS", SDPCloudHandler.saveSDPCloudConfig(requestObj, request));
                  message = "FETCH".equalsIgnoreCase(requestObj.optString("SDP_CLOUD_ACTION"))
                     ? "adssp.admin.integration.sdp_cloud.successfully_fetched"
                     : "adssp.admin.integration.sdp_cloud.successfully_configured";
               } else {
                  this.fillMEProductsForm(requestObj);
                  message = saveAddOnSettings(request, requestObj);
               }
            } else if (productName.equalsIgnoreCase("syslog")) {
               message = IntegrationHandler.saveSyslogSettings(requestObj);
               if (requestObj.has("CONFIG_ID")) {
                  responseObj.put("CONFIG_ID", requestObj.optString("CONFIG_ID", null));
               }
            } else if (productName.equalsIgnoreCase("splunk")) {
               requestObj.put("authenticationToken", ClientEncryptionHandler.getPlainText(requestObj.optString("authenticationToken", null)));
               if (requestObj.optString("authenticationToken").length() > 250) {
                  throw new ADSSPException("adssp.common.text.invalid_param_length");
               }

               message = IntegrationHandler.saveSplunkSettings(requestObj);
               if (requestObj.has("CONFIG_ID")) {
                  responseObj.put("CONFIG_ID", requestObj.optString("CONFIG_ID", null));
               }
            } else if (productName.equalsIgnoreCase("hibp")) {
               message = saveHIBP(requestObj);
            }

            if (!message.equalsIgnoreCase("adssp.admin.general.server_settgs.success_con_updated")
               && !message.equalsIgnoreCase("adssp.admin.general.server_settgs.success_updated")
               && !message.equalsIgnoreCase("adssp.common.text.enable_success")
               && !message.equalsIgnoreCase("adssp.common.text.disable_success")
               && !message.equalsIgnoreCase("adssp.admin.integration_settings.ela.integration_success")
               && !message.equalsIgnoreCase("adssp.admin.integration.sdp_cloud.successfully_configured")
               && !message.equalsIgnoreCase("adssp.admin.integration.sdp_cloud.successfully_fetched")) {
               throw new Exception(message);
            }
         }

         responseObj.put(status, message);
      } catch (Exception var8) {
         responseObj.put("eSTATUS", var8.getMessage());
         logger.log(Level.SEVERE, ":: Exception in the updateProductSettings:: " + var8.getMessage(), (Throwable)var8);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void removeProductSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         JSONObject requestObj = new JSONObject();
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObj);
         String status = "sSTATUS";
         String message = "adssp.common.text.success_deleted";
         if (requestObj.has("PRODUCT_NAME")) {
            String productName = request.getParameter("PRODUCT_NAME");
            if (IntegrationHandler.ME_PRODUCTS.get(productName) != null) {
               String pName = (String)IntegrationHandler.ME_PRODUCTS.get(productName);
               if (pName != null && pName.contains("ADManager Plus")) {
                  WorkflowConfigHandler.removeWorkflowConfigurations();
                  new JSONObject();
                  JSONObject var17 = JumpToHandler.getProductSettings(pName);
                  Iterator it = var17.keys();
                  if (it.hasNext()) {
                     JSONObject settings = var17.getJSONObject((String)it.next());
                     settings.put("UPDATE_TYPE", "remove");

                     try {
                        settings.put("SOURCE_PROTOCOL", request.getScheme());
                        settings.put("SOURCE_SERVER_NAME", request.getServerName());
                        settings.put("SOURCE_PORT", request.getServerPort());
                        settings.put("SOURCE_CONTEXT", request.getContextPath());
                        IntegrationHandler.updateProductDetails(settings, pName);
                     } catch (Exception var14) {
                        logger.log(Level.SEVERE, ":: Exception in the removeProductSettings:: " + var14.getMessage(), (Throwable)var14);
                     }
                  }

                  IntegrationHandler.deleteAddOnRow(pName);
                  CommonUtil.removeProductParam(CommonUtil.getProductId("ManageEngine ADManager Plus"), "USERNAME");
               } else if (!StringUtil.isEmpty(pName) && "ManageEngine ServiceDesk Plus Cloud".equalsIgnoreCase(pName)) {
                  SDPCloudHandler.removeSDPCloudConfig();
               } else if (pName != null && pName.contains("ManageEngine ServiceDesk Plus")) {
                  JumpToHandler.removeSettings("ManageEngine ServiceDesk Plus");
                  IntegrationHandler.disableSDPTicket();
               } else if (pName != null && pName.contains("ManageEngine EventLog Analyzer")) {
                  IntegrationHandler.removeELASettings();
                  if (ClusterUtil.isClusteringEnabled()) {
                     HashMap<String, Object> logForwardConfigData = ClusterUtil.constructData("REMOVE_LOG_FORWARDING");
                     ClusterManager.getInstance().sendMessage(logForwardConfigData, ClusterUtil.getAllNodeNames());
                  }
               }
            } else if (productName.equalsIgnoreCase("syslog") || productName.equalsIgnoreCase("splunk")) {
               String configId = requestObj.optString("CONFIG_ID", null);
               if (configId == null) {
                  throw new Exception("adssp.admin.integration.unable_to_remove");
               }

               try {
                  LogForwardHandler.getInstance().removeSyslogConfig(Long.parseLong(configId));
               } catch (Exception var13) {
                  logger.log(Level.SEVERE, ":: Exception in the removeProductSettings:: " + var13.getMessage(), (Throwable)var13);
               }
            }

            responseObj.put(status, message);
         }
      } catch (Exception var15) {
         responseObj.put("eSTATUS", "adssp.admin.integration.unable_to_remove");
         logger.log(Level.SEVERE, ":: Exception in the removeProductSettings:: " + var15.getMessage(), (Throwable)var15);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void fillMEProductsForm(JSONObject requestObj) {
      try {
         if (requestObj.has("HOST")) {
            requestObj.put("SERVER_NAME", requestObj.optString("HOST", null));
         }

         if (requestObj.has("PORT")) {
            requestObj.put("SERVER_PORT", requestObj.getInt("PORT"));
         }

         if (!requestObj.has("USERNAME")) {
            requestObj.put("USERNAME", "");
         }

         if (!requestObj.has("PASSWORD")) {
            requestObj.put("PASSWORD", "");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in the fillMEProductsForm:: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static String saveAddOnSettings(HttpServletRequest request, JSONObject jumpToSettings) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String pdtName = jumpToSettings.optString("PRODUCT_NAME", null);
      String protocol = jumpToSettings.optString("PROTOCOL", null);
      String hostName = jumpToSettings.optString("SERVER_NAME", null);
      Integer portNo = Integer.parseInt(jumpToSettings.optString("SERVER_PORT", null));
      Properties p = new Properties();
      String message = "adssp.admin.settings.connection.config_other_prod_timed_out";
      if (request.getParameter("ACCESS_URL") != null) {
         String context = request.getParameter("CONTEXT") != null ? request.getParameter("CONTEXT") : "";
         if (context.equals("")) {
            int index = hostName.indexOf("/");
            if (index >= 0) {
               context = hostName.substring(index);
               hostName = hostName.substring(0, index);
            }
         }

         p.put("CONTEXT", context);
         p.put("IS_ACCESS_URL", true);
      }

      if (portNo > 0 && portNo <= 65535) {
         p.put("productName", pdtName);
         p.put("HOST", hostName);
         p.put("PORT", portNo);
         p.put("USERNAME", jumpToSettings.optString("USERNAME", ""));
         p.put("PASSWORD", jumpToSettings.optString("PASSWORD", ""));
         p.put("TECHNICIAN_KEY", jumpToSettings.has("API_KEY") ? jumpToSettings.get("API_KEY") : "");
         p.put("PROTOCOL", protocol);
         BufferedInputStream is = null;
         HttpURLConnection connection = null;
         ByteArrayOutputStream bos = null;

         try {
            String serverhost = request.getServerName();
            if (serverhost.equals("localhost")) {
               serverhost = InetAddress.getLocalHost().getHostName();
            }

            int serverport = request.getServerPort();
            String serverProtocol = request.getRequestURL().toString();
            if (serverProtocol.contains(":")) {
               serverProtocol = serverProtocol.substring(0, serverProtocol.indexOf(":")).toLowerCase();
            }

            if (!"ManageEngine ADManager Plus".equalsIgnoreCase(pdtName)
               && !"ManageEngine Exchange Reporter Plus".equalsIgnoreCase(pdtName)
               && !"ManageEngine ADAudit Plus".equalsIgnoreCase(pdtName)) {
               if (IntegrationHandler.addProductDetails(pdtName, p)) {
                  message = "adssp.admin.general.server_settgs.success_con_updated";
               }

               logger.log(Level.INFO, "Local Host : " + serverhost + " : Local Port : " + serverport + " : Local protocol : " + serverProtocol);
            } else {
               String invokeServlet = protocol
                  + "://"
                  + hostName
                  + ":"
                  + portNo
                  + "/servlet/ProductConfig?host="
                  + serverhost
                  + "&port="
                  + serverport
                  + "&protocol="
                  + serverProtocol
                  + "&product=";
               String[] productNames = new String[]{URLEncoder.encode("ManageEngine ADSelfService Plus", "UTF-8"), "ADSelfServicePlus"};
               p.put("SOURCE_PROTOCOL", request.getScheme());
               p.put("SOURCE_SERVER_NAME", request.getServerName());
               p.put("SOURCE_PORT", request.getServerPort());
               p.put("SOURCE_CONTEXT", request.getContextPath());

               for (int i = 0; i < productNames.length; i++) {
                  logger.log(Level.INFO, "invoking servlet : " + invokeServlet + productNames[i]);
                  URL urlObj = new URL(invokeServlet + productNames[i]);
                  connection = ADSURLConnection.openADSURLGetConnection(urlObj);
                  connection.setDoInput(true);
                  connection.setDoOutput(true);
                  connection.setRequestMethod("GET");
                  connection.connect();
                  BufferedReader rd = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                  StringBuilder sb = new StringBuilder();
                  String line = null;

                  while ((line = rd.readLine()) != null) {
                     sb.append(line);
                  }

                  String serverResponse = sb.toString();
                  if ("Successfully Configured.".equalsIgnoreCase(serverResponse) && IntegrationHandler.addProductDetails(pdtName, p)) {
                     message = "adssp.admin.general.server_settgs.success_con_updated";
                     break;
                  }
               }
            }
         } catch (UnknownHostException var28) {
            logger.log(Level.SEVERE, ":: Exception in the saveAddOnSettings:: " + var28.getMessage(), (Throwable)var28);
            throw new Exception("adssp.admin.general.server_settgs.not_find_host");
         } catch (ConnectException var29) {
            logger.log(Level.SEVERE, ":: Exception in the saveAddOnSettings:: " + var29.getMessage(), (Throwable)var29);
            String errMsg = "adssp.admin.settings.connection.config_other_prod_timed_out";
            throw new Exception(MessageFormat.format(rb.getString(errMsg), hostName));
         } catch (Exception var30) {
            logger.log(Level.SEVERE, ":: Exception in the saveAddOnSettings:: " + var30.getMessage(), (Throwable)var30);
            String errMsgx = var30.getMessage();
            List<String> knownerrMsg = Arrays.asList(
               "adssp.admin.connection.api_key_not_found",
               "ads.login.common.error.invalid_login",
               "ads.login.authentication_error_no_such_account_configured_for_the_user",
               "ads.admin.integration_settings.message.authentication_required"
            );
            if (knownerrMsg.contains(errMsgx)) {
               throw new Exception(errMsgx);
            }

            throw new Exception("adssp.admin.settings.connection.config_other_prod_timed_out");
         } finally {
            com.manageengine.adssp.server.util.CommonUtil.closeResources(new Object[]{is, bos});
         }

         if ("adssp.admin.settings.connection.config_other_prod_timed_out".equals(message)) {
            message = MessageFormat.format(rb.getString("adssp.admin.settings.connection.config_other_prod_timed_out"), hostName);
            throw new Exception(message);
         } else {
            return message;
         }
      } else {
         throw new Exception("adssp.admin.general.connection.port_out_of_range");
      }
   }

   public static String saveHIBP(JSONObject requestObj) throws Exception {
      String status = "";
      Boolean isHIBPEnabled = !requestObj.optBoolean("HIBP_STATUS");
      PPEHandler.updateHIBPStatus(isHIBPEnabled);
      if (!PPEHandler.isHIBPEnabled() == isHIBPEnabled) {
         status = "adssp.common.text.unexpected_error";
      } else {
         status = isHIBPEnabled ? "adssp.common.text.enable_success" : "adssp.common.text.disable_success";
      }

      return status;
   }

   public void sdpCloudCheckAuthStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      Long productId = CommonUtil.getProductId("ManageEngine ServiceDesk Plus Cloud");
      if (Boolean.parseBoolean(request.getParameter("IS_INITIAL_CALL"))) {
         logger.log(Level.INFO, "IntegrationHandler :: sdpCloudCheckAuthStatus :: initialized");
         String uniqueState = StringUtil.getUniqueToken();
         JSONObject accessURLProperties = AccessURLHandler.getAccessURLProperties();
         String redirectURl = AccessURLHandler.computeAccessURL(accessURLProperties) + "/OAuthCallback";
         logger.log(Level.INFO, "IntegrationHandler :: sdpCloudCheckAuthStatus :: RedirectURL :: " + redirectURl);
         CommonUtil.removeProductParams(productId, new String[]{"AUTH_DC", "AUTH_TOKEN", "SDP_CLOUD_ERROR"});
         CommonUtil.setProductParamValue(productId.toString(), "SDP_CLOUD_URL_STATE", uniqueState);
         responseObj.put("REDIRECT_URL", redirectURl);
         responseObj.put("SDP_CLOUD_URL_STATE", uniqueState);
      } else {
         String authToken = CommonUtil.getProductParamValue(productId, "AUTH_TOKEN");
         String sdpCloudError = CommonUtil.getProductParamValue(productId, "SDP_CLOUD_ERROR");
         if (!StringUtil.isEmpty(authToken)) {
            responseObj.put("sSTATUS", "adssp.admin.integration.sdp_cloud.auth_code_generation_success");
            logger.log(Level.INFO, "IntegrationHandler :: sdpCloudCheckAuthStatus :: Successfully completed");
         } else if (!StringUtil.isEmpty(sdpCloudError)) {
            responseObj.put("eSTATUS", sdpCloudError);
            logger.log(Level.INFO, "IntegrationHandler :: sdpCloudCheckAuthStatus :: failure " + sdpCloudError);
         }
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }
}
