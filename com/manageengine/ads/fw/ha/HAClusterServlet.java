package com.manageengine.ads.fw.ha;

import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.authentication.ADSProductAuthenticator;
import com.manageengine.ads.fw.dbsync.DBSyncLogHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ssl.HostVerifier;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.WrapperUtil;
import com.manageengine.ads.startup.util.ServerHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.tanukisoftware.wrapper.WrapperManager;

public class HAClusterServlet extends HttpServlet {
   private static final long serialVersionUID = 1089560829163955389L;
   private static Logger logger = Logger.getLogger("ADSLogger");

   public void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      String server = null;
      JSONObject clusterSettings = null;
      JSONObject status = new JSONObject();
      JSONObject credentialObj = null;
      boolean isAllowed = false;
      JSONObject authStatus = null;

      try {
         String mTCall = request.getParameter("MTCALL");
         String credential = request.getParameter("credential") != null ? HAClusterUtil.decodeBase64Param(request.getParameter("credential")) : "";
         String haAuthKey = request.getParameter("haAuthKey") != null ? request.getParameter("haAuthKey") : "";
         String productName = request.getParameter("productName") != null
            ? HAClusterUtil.decodeBase64Param(request.getParameter("productName"))
            : CommonUtil.getProductName();
         if (credential != null && !credential.equals("") && credential.length() != 0) {
            credentialObj = new JSONObject(credential);
         }

         if (credentialObj != null && credentialObj.length() != 0) {
            String adminUserName = credentialObj.get("TECHNICIAN_NAME") != null ? (String)credentialObj.get("TECHNICIAN_NAME") : "";
            String adminPassword = credentialObj.get("TECHNICIAN_PASSWORD") != null ? (String)credentialObj.get("TECHNICIAN_PASSWORD") : "";
            String domainName = credentialObj.has("DOMAIN") ? (String)credentialObj.get("DOMAIN") : CommonUtil.getApplicationDomainName();
            authStatus = this.authenticate(adminUserName, adminPassword, domainName);
            isAllowed = ((String)authStatus.get("STATUS")).equals("success");
            authStatus.put("AUTH_ERROR", true);
         } else if (haAuthKey != null && !haAuthKey.equals("")) {
            Long productId = CommonUtil.getProductId(productName);
            String uniqueKey = CommonUtil.getProductParamValue(productId, "HA_AUTH_KEY");
            if (uniqueKey != null && haAuthKey.equals(uniqueKey)) {
               isAllowed = true;
            }
         }

         if (!isAllowed) {
            if (mTCall.equalsIgnoreCase("restart")) {
               Long productId = CommonUtil.getProductId(productName);
               String uniqueKey = CommonUtil.getProductParamValue(productId, "HA_RESTART_AUTH_KEY");
               if (uniqueKey != null && haAuthKey.equals(uniqueKey)) {
                  isAllowed = true;
               }
            }

            if (mTCall.equalsIgnoreCase("deleteCluster") || mTCall.equalsIgnoreCase("notify") || mTCall.equalsIgnoreCase("remove")) {
               Long productId = CommonUtil.getProductId(productName);
               String uniqueKey = CommonUtil.getProductParamValue(productId, "HA_REMOVAL_AUTH_KEY");
               if (uniqueKey != null && haAuthKey.equals(uniqueKey)) {
                  isAllowed = true;
               }
            }
         }

         if (isAllowed) {
            if (mTCall.equalsIgnoreCase("exists")) {
               status = this.isClusterExists();
            } else if (mTCall.equalsIgnoreCase("samehost")) {
               String hostName = HAClusterUtil.decodeBase64Param(request.getParameter("HOST_NAME"));
               status = this.isSameHost(hostName);
            } else if (mTCall.equalsIgnoreCase("ipRange")) {
               clusterSettings = new JSONObject(request.getParameter("CLUSTER_SETTINGS"));
               status = this.isSameNetwork(clusterSettings);
            } else if (mTCall.equalsIgnoreCase("authenticate")) {
               String userName = request.getParameter("USER_NAME");
               String password = HAClusterUtil.decodeBase64Param(request.getParameter("PASSWORD"));
               String domainName = request.getParameter("DOMAIN") != null
                  ? HAClusterUtil.decodeBase64Param(request.getParameter("DOMAIN"))
                  : CommonUtil.getApplicationDomainName();
               status = this.authenticate(userName, password, domainName);
            } else if (mTCall.equalsIgnoreCase("installService")) {
               status = this.installService(request);
            } else if (mTCall.equalsIgnoreCase("updateServiceCredentials")) {
               status = this.updateServiceCredentials(request);
            } else if (mTCall.equalsIgnoreCase("createCluster")) {
               server = request.getParameter("SERVER");
               clusterSettings = new JSONObject(request.getParameter("CLUSTER_SETTINGS"));
               status = HAClusterUtil.createCluster(server, clusterSettings);
            } else if (mTCall.equalsIgnoreCase("deleteCluster")) {
               server = request.getParameter("SERVER");
               clusterSettings = new JSONObject(request.getParameter("CLUSTER_SETTINGS"));
               status = HAClusterUtil.deleteCluster(server, clusterSettings);
            } else if (mTCall.equalsIgnoreCase("notify")) {
               String message = request.getParameter("MESSAGE");
               clusterSettings = new JSONObject(request.getParameter("CLUSTER_SETTINGS"));
               status = notifyChildProducts(message, clusterSettings, request);
            } else if (mTCall.equalsIgnoreCase("update")) {
               clusterSettings = new JSONObject(request.getParameter("CLUSTER_SETTINGS"));
               status = this.updateHASettings(clusterSettings);
            } else if (mTCall.equalsIgnoreCase("remove")) {
               clusterSettings = new JSONObject(request.getParameter("CLUSTER_SETTINGS"));
               status = this.removeHASettings(clusterSettings);
            } else if (mTCall.equalsIgnoreCase("restart")) {
               clusterSettings = new JSONObject(request.getParameter("CLUSTER_SETTINGS"));
               String hsKey = request.getParameter("HS_KEY");
               this.restartServer(clusterSettings, hsKey, haAuthKey);
            } else if (mTCall.equalsIgnoreCase("setHandshakeKey")) {
               String hsKey = request.getParameter("HS_KEY");
               status = this.setHandshakeKey(hsKey);
            } else if (mTCall.equalsIgnoreCase("getHandshakeKey")) {
               String handshake = request.getParameter("HANDSHAKE");
               status = this.getHandshakeKey(Boolean.valueOf(handshake));
            } else if (mTCall.equalsIgnoreCase("getDomain")) {
               boolean isSecureHA = false;
               if (request.getParameterMap().containsKey("SERVER")) {
                  isSecureHA = true;
                  status = this.getDomainDetails(isSecureHA);
               } else {
                  status = this.getDomainDetails(isSecureHA);
               }
            } else if (mTCall.equalsIgnoreCase("checkDBConnection")) {
               clusterSettings = new JSONObject(request.getParameter("CLUSTER_SETTINGS"));
               status = this.checkDBConnection(clusterSettings);
            } else if (mTCall.equalsIgnoreCase("nativeClient")) {
               status = this.checkForNativeClient();
            } else if (mTCall.equalsIgnoreCase("notifyParentProduct")) {
               status = notifyParentProduct(request.getParameter("PRODUCT_NAME"), request.getParameter("STATUS"));
            } else if (mTCall.equalsIgnoreCase("getWrapperProperties")) {
               status = getWrapperProperties();
            } else if (mTCall.equalsIgnoreCase("isBindAddressConfigured")) {
               status = isBindAddressConfigured();
            } else if (mTCall.equals("getDBProps")) {
               status = getDBProps();
            } else if (mTCall.equals("storeHARestartAuthKey")) {
               Long productId = CommonUtil.getProductId(productName);
               status = storeHARestartAuthKey(productId, haAuthKey);
            } else if (mTCall.equals("storeHARemovalAuthKey")) {
               Long productId = CommonUtil.getProductId(productName);
               status = storeHARemovalAuthKey(productId, haAuthKey);
            }
         } else {
            if (authStatus == null) {
               authStatus = new JSONObject();
            }

            authStatus.put("STATUS", "error");
            status = authStatus;
         }

         response.setContentType("application/json");
         PrintWriter out = response.getWriter();
         out.println(status);
         out.flush();
      } catch (Exception var16) {
         logger.log(Level.INFO, " ", (Throwable)var16);
      }
   }

   private JSONObject checkForNativeClient() {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", HAClusterUtil.isMSSQLNativeClientInstalled() ? "success" : "error");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "HAClusterServlet.checkForNativeClient() -> ", (Throwable)var3);
      }

      return status;
   }

   private JSONObject checkDBConnection(JSONObject settings) {
      JSONObject status = new JSONObject();

      try {
         JSONObject dbProp = settings.getJSONObject("DB_PROP");
         String dbUrl = HAClusterUtil.contructDBurl(dbProp.optJSONObject("url"), dbProp.optString("drivername"));
         Class.forName(dbProp.optString("drivername", null));
         String productName = settings.optString("HA_PRODUCT", CommonUtil.getProductName());
         Long productId = CommonUtil.getProductId(productName);
         String userName = null;
         String password = null;
         if (FeatureUtil.isFeatureEnabled(productId, "ENABLE_SECURE_HA")) {
            userName = HAClusterUtil.decodeBase64Param(dbProp.optString("username", null));
            password = HAClusterUtil.decodeBase64Param(dbProp.optString("password", null));
         } else {
            userName = dbProp.optString("username", null);
            password = dbProp.optString("password", null);
         }

         Connection conn = null;

         try {
            conn = DriverManager.getConnection(dbUrl, userName != null ? userName : "", password != null ? password : "");
            status.put("STATUS", "success");
         } catch (Exception var15) {
            status.put("STATUS", "error");
         } finally {
            if (conn != null && !conn.isClosed()) {
               conn.close();
            }
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "HAClusterServlet.checkDBConnection() - > ", (Throwable)var17);
      }

      return status;
   }

   private JSONObject getDomainDetails(boolean isParentNewFlow) {
      JSONObject status = new JSONObject();
      if (!isParentNewFlow) {
         status.put("STATUS", "error");
         logger.log(
            Level.SEVERE,
            "HAClusterServlet.getDomainDetails() -> High Availability configuration is not possible due to point product is updated to new HA flow and parent product in old"
         );
         return status;
      } else {
         try {
            status.put("STATUS", "error");
            JSONObject domainDetails = new JSONObject();
            Properties systemDetails = ADSNativeHandler.GetSystemDetails();
            domainDetails.put("DOMAIN_NAME", systemDetails.getProperty("DOMAIN_FLAT_NAME"));
            domainDetails.put("MACHINE_NAME", systemDetails.getProperty("MACHINE_NAME"));
            domainDetails.put("USER_NAME", System.getProperty("user.name"));
            status.put("STATUS", "success");
            status.put("DOMAIN_DETAILS", domainDetails);
         } catch (Exception var5) {
            logger.log(Level.SEVERE, "HAClusterServlet.getDomainDetails() -> ", (Throwable)var5);
         }

         return status;
      }
   }

   private void restartServer(JSONObject clusterSettings, String hsKey, String haAuthKey) {
      try {
         String productName = clusterSettings.optString("HA_PRODUCT", CommonUtil.getProductName());
         Long productId = CommonUtil.getProductId(productName);
         if (!FeatureUtil.isFeatureEnabled(productId, "ENABLE_SECURE_HA")) {
            String mTCall = "getHandshakeKey";
            String url = HAClusterHandler.constructURL("MASTER_SERVER_URL", clusterSettings);
            String params = HAClusterHandler.constructParam(clusterSettings);
            if (!params.equals("")) {
               params = params + "&";
            }

            params = params + "MTCALL=" + mTCall;
            if (clusterSettings.has("RESTART_SLAVE")) {
               params = params + "&HANDSHAKE=true&haAuthKey=" + haAuthKey;
            } else {
               params = params + "&HANDSHAKE=false";
            }

            JSONObject response = new JSONObject(RestAPIUtil.getConnectionResult(url, params));
            JSONObject status = this.isClusterExists();
            if (status.optString("STATUS").equalsIgnoreCase("success") && response.optString("HS_KEY").equalsIgnoreCase(hsKey)) {
               if (clusterSettings.has("COMMON_DB_NAME") && "Postgres".equalsIgnoreCase(clusterSettings.optString("COMMON_DB_NAME", null))) {
                  PersistenceInitializer.stopDB();
               }

               WrapperManager.restartAndReturn();
            }
         } else {
            JSONObject status = this.isClusterExists();
            if (status.optString("STATUS").equalsIgnoreCase("success")) {
               if (clusterSettings.has("COMMON_DB_NAME") && "Postgres".equalsIgnoreCase(clusterSettings.optString("COMMON_DB_NAME", null))) {
                  PersistenceInitializer.stopDB();
               }

               WrapperManager.restartAndReturn();
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "HAClusterServlet.restartServer() - > ", (Throwable)var11);
      }
   }

   private JSONObject setHandshakeKey(String hsKey) {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", "error");
         HAClusterUtil.setHandshakeKey(hsKey);
         status.put("STATUS", "success");
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in HAClusterServlet.setHandshakeKey() - > " + var4.getMessage());
      }

      return status;
   }

   private JSONObject getHandshakeKey(boolean returnAndDelete) {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", "error");
         String hsKey = HAClusterUtil.getHandshakeKey(returnAndDelete);
         status.put("STATUS", "success");
         status.put("HS_KEY", hsKey);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in HAClusterServlet.getHandshakeKey() - > " + var4.getMessage());
      }

      return status;
   }

   private JSONObject updateHASettings(JSONObject settings) {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", "error");
         HAHandler.updateHASettings(this.decodeEncodedParams(settings));
         status.put("STATUS", "success");
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in HAClusterServlet.updateHASettings() -> " + var4.getMessage());
      }

      return status;
   }

   private JSONObject decodeEncodedParams(JSONObject settings) {
      String[] decodeParams = HAClusterHandler.getClusterUpdateEncodeParams();

      for (int i = 0; i < decodeParams.length; i++) {
         if (settings.has(decodeParams[i])) {
            settings.put(decodeParams[i], HAClusterUtil.decodeBase64Param(settings.getString(decodeParams[i])));
         }
      }

      return settings;
   }

   private JSONObject removeHASettings(JSONObject settings) {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", "error");
         HAHandler.removeHASettings(settings.optString("HA_PRODUCT", null));
         status.put("STATUS", "success");
         String productName = settings.optString("HA_PRODUCT", CommonUtil.getProductName());
         Long productId = CommonUtil.getProductId(productName);
         CommonUtil.removeProductParam(productId, "HA_REMOVAL_AUTH_KEY");
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in HAClusterServlet.removeHASettings() -> " + var5.getMessage());
      }

      return status;
   }

   private JSONObject isSameHost(String hostName) {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", CommonUtil.isSameHost(hostName) ? "success" : "error");
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in HAClusterServlet.isSameHost() -> " + var4.getMessage());
      }

      return status;
   }

   private JSONObject isClusterExists() {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", HAHandler.isHAEnabled() ? "success" : "error");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in HAClusterServlet.isClusterExists() -> " + var3.getMessage());
      }

      return status;
   }

   private JSONObject isSameNetwork(JSONObject settings) {
      JSONObject status = new JSONObject();

      try {
         JSONObject localIp = HAClusterUtil.getValidLocalIp(settings);
         if (localIp.has("LOCAL_IP")) {
            status.put("STATUS", "success");
            status.put("LOCAL_IP_DETAILS", localIp);
         } else {
            status.put("STATUS", "error");
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in HAClusterServlet.isSameNetwork(publicIp) -> " + var4.getMessage());
      }

      return status;
   }

   private JSONObject authenticate(String userName, String password, String domainName) throws Exception {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", "error");
         String authenticatorClass = CommonUtil.getProductParamValue("PRODUCT_AUTHENTICATION_CLASS");
         ADSProductAuthenticator authenticator = authenticatorClass == null
            ? new ADSProductAuthenticator()
            : (ADSProductAuthenticator)Class.forName(authenticatorClass).newInstance();
         if (authenticator.isSuperAdmin(userName, password, domainName, false)) {
            status.put("STATUS", "success");
         }
      } catch (Exception var7) {
         status.put("STATUS", "error");
         logger.log(Level.SEVERE, "Exception in HAClusterServlet.authenticate() -> " + var7.getMessage());
      }

      return status;
   }

   private JSONObject installService(HttpServletRequest request) {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", "error");
         if (request.getParameter("DOMAIN") != null) {
            JSONObject cred = new JSONObject();
            cred.put("ACCOUNT_NAME", HAClusterUtil.decodeBase64Param(request.getParameter("USER_NAME")));
            cred.put("PASSWORD", HAClusterUtil.decodeBase64Param(request.getParameter("PASSWORD")));
            cred.put("DOMAIN", request.getParameter("DOMAIN"));
            if (WrapperUtil.installServiceWithCredentials(cred)) {
               status.put("STATUS", "success");
            }
         } else {
            WrapperUtil.installAsService();
            status.put("STATUS", "success");
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in HAClusterServlet.installService() - > " + var4.getMessage());
      }

      return status;
   }

   private JSONObject updateServiceCredentials(HttpServletRequest request) {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", "error");
         if (request.getParameter("DOMAIN") != null) {
            JSONObject cred = new JSONObject();
            cred.put("ACCOUNT_NAME", HAClusterUtil.decodeBase64Param(request.getParameter("USER_NAME")));
            cred.put("PASSWORD", HAClusterUtil.decodeBase64Param(request.getParameter("PASSWORD")));
            cred.put("DOMAIN", request.getParameter("DOMAIN"));
            if (WrapperUtil.updateServiceCredentials(cred)) {
               status.put("STATUS", "success");
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in HAClusterServlet.updateServiceCredentials() - > " + var4.getMessage());
      }

      return status;
   }

   public static JSONObject notifyChildProducts(String message, JSONObject settings, HttpServletRequest request) throws JSONException {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", "success");
         String hostName = null;
         if (message.equalsIgnoreCase("ads_admin_product_settings_ha_disabled")) {
            hostName = settings.optString("MASTER_SERVER_NAME", null);
         } else {
            hostName = settings.optString("PUBLIC_IP", null);
            if (settings.has("VIRTUAL_HOST_NAME") && !settings.optString("VIRTUAL_HOST_NAME").equals("")) {
               hostName = settings.optString("VIRTUAL_HOST_NAME", null);
            }
         }

         JSONArray childProducts = HAHandler.getIntegratedProducts();

         for (int i = 0; i < childProducts.length(); i++) {
            JSONObject product = childProducts.getJSONObject(i);

            try {
               String responseText = null;
               if (!RestAPIUtil.checkApiExists(product.getLong("PRODUCT_ID"), "HA_UPDATE_HOST_CHILD_PRODUCT")) {
                  String url = CommonUtil.constructURL(product) + "/servlet/UpdateProductDetails";
                  StringBuilder params = new StringBuilder();
                  params.append("INTEGRATED_PRODUCT_NAME=" + CommonUtil.getProductName());
                  params.append("&PROTOCOL=" + settings.optString("MASTER_SERVER_PROTOCOL").toUpperCase());
                  params.append("&SERVER_NAME=" + hostName);
                  params.append("&PORT=" + settings.optString("MASTER_SERVER_PORT", null));
                  params.append("&CONTEXT=" + request.getContextPath());
                  params.append("&UPDATE_TYPE=update");
                  params.append("&EVENT_INDEX=" + DBSyncLogHandler.getLatestIndex());
                  params.append(
                     "&HOST="
                        + HostVerifier.getValidHostName(
                           settings.optString("MASTER_SERVER_PROTOCOL", null),
                           hostName,
                           Integer.parseInt(settings.optString("MASTER_SERVER_PORT", null)),
                           request.getContextPath()
                        )
                  );
                  params.append("&RESET_DB_SYNC_LOG=false");
                  params.append("&UPDATE_HA_VIRTUAL_HOST=true");
                  responseText = RestAPIUtil.getConnectionResult(url, params.toString());
               } else {
                  RestAPI restAPI = new RestAPI();
                  Properties params = new Properties();
                  params.put("HOST", hostName);
                  restAPI.execute(product.getLong("PRODUCT_ID"), "HA_UPDATE_HOST_CHILD_PRODUCT", params);
                  responseText = restAPI.getResponseText();
               }

               if (!responseText.equalsIgnoreCase("success")) {
                  status.put("STATUS", "error");
               }
            } catch (Exception var11) {
               status.put("STATUS", "error");
               logger.log(Level.SEVERE, "Exception in HAClusterServlet.notifyChildProducts() -> Exception : " + var11.getMessage());
            }
         }
      } catch (Exception var12) {
         status.put("STATUS", "error");
         logger.log(Level.SEVERE, "Exception in HAClusterServlet.notifyChildProducts() -> " + var12.getMessage());
      }

      return status;
   }

   public static JSONObject notifyParentProduct(String productName, String enableStatus) throws JSONException {
      JSONObject status = new JSONObject();

      try {
         RestAPI api = new RestAPI();
         Properties params = new Properties();
         params.put("HA_PRODUCT", productName);
         params.put("CLUSTER_SETTINGS", HAClusterUtil.encodeBase64Param(HAHandler.getSettings(productName).toString()));
         params.put("ACTION", enableStatus.equalsIgnoreCase("true") ? "update" : "remove");
         api.execute(CommonUtil.getProductId(CommonUtil.getParentAppName()), "HA_UPDATE_PRODUCT_DETAILS", params);
         status = api.getResponseJSON();
      } catch (Exception var5) {
         status.put("STATUS", "error");
         logger.log(Level.SEVERE, "Exception while notifying Parent Product() - > " + var5.getMessage());
         var5.printStackTrace();
      }

      return status;
   }

   public static JSONObject getWrapperProperties() {
      JSONObject wrapperDetails = new JSONObject();

      try {
         Properties props = StartupUtil.getProperties(HAConstants.getFilePath(HAConstants.HA_WRAPPER));
         wrapperDetails.put("wrapper.java.maxmemory", props.getProperty("wrapper.java.maxmemory"));
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in getWrapperProperties() - > " + var2.getMessage());
      }

      return wrapperDetails;
   }

   public static JSONObject isBindAddressConfigured() {
      JSONObject status = new JSONObject();

      try {
         String bindAddress = ServerHandler.getWebServerAddress(null);
         if (bindAddress != null && bindAddress != "") {
            status.put("STATUS", "success");
         } else {
            status.put("STATUS", "error");
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in isBindAddressConfigured() - > " + var2.getMessage());
      }

      return status;
   }

   public static JSONObject getDBProps() {
      JSONObject dbProps = new JSONObject();

      try {
         dbProps = JSONUtil.getJSONObject(PersistenceInitializer.getDBProps(HAConstants.getFilePath(HAConstants.HA_DB_PARAMS)));
         HAClusterUtil.splitDBUrl(dbProps);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in getDBProps() - > " + var2.getMessage());
      }

      return dbProps;
   }

   public static JSONObject storeHARestartAuthKey(Long productId, String haAuthKey) {
      JSONObject status = new JSONObject();

      try {
         CommonUtil.setProductParamValue(String.valueOf(productId), "HA_RESTART_AUTH_KEY", haAuthKey);
         status.put("STATUS", "success");
      } catch (Exception var4) {
         status.put("STATUS", "error");
         logger.log(Level.SEVERE, "Exception in storeAuthKey - > " + var4.getMessage());
         var4.printStackTrace();
      }

      return status;
   }

   public static JSONObject storeHARemovalAuthKey(Long productId, String haAuthKey) {
      JSONObject status = new JSONObject();

      try {
         CommonUtil.setProductParamValue(String.valueOf(productId), "HA_REMOVAL_AUTH_KEY", haAuthKey);
         status.put("STATUS", "success");
      } catch (Exception var4) {
         status.put("STATUS", "error");
         logger.log(Level.SEVERE, "Exception in storeHARemovalAuthKey - > " + var4.getMessage());
         var4.printStackTrace();
      }

      return status;
   }

   static {
      System.setProperty("java.net.preferIPv4Stack", "true");
   }
}
