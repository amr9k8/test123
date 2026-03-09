package com.manageengine.ads.fw.ha;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.api.RestAPIKey;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class HAClusterHandler extends HAConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static Hashtable clusterApiHash = new Hashtable();

   public static JSONObject enableCluster(JSONObject settings) throws Exception {
      JSONObject statusMsg = new JSONObject();
      if (validateClusterSettings(settings, statusMsg)) {
         logger.log(Level.INFO, "HAClusterHandler.enableCluster(Settings) -> validateClusterSettings passed");
         if (createCluster("MASTER", settings, statusMsg)) {
            logger.log(Level.INFO, "HAClusterHandler.enableCluster(Settings) -> createCluster for master passed");
            settings.put("WRAPPER_PROPS", getWrapperProperties("MASTER", settings));
            if (createCluster("SLAVE", settings, statusMsg)) {
               logger.log(Level.INFO, "HAClusterHandler.enableCluster(Settings) -> createCluster for slave passed");
               statusMsg = HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_enabled");
               setHandshakeKey(settings);
               if (!notifyChildProducts("MASTER", "ads_admin_product_settings_ha_enabled", settings)) {
                  statusMsg = HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_child_notification_failed");
               }
            } else {
               JSONObject dStatus = new JSONObject();
               deleteCluster("MASTER", settings, dStatus);
            }
         }
      }

      return statusMsg;
   }

   public static JSONObject disableCluster(JSONObject settings) throws Exception {
      JSONObject statusMsg = HAErrorHandler.getStatusMsg("ads_admin_product_settings_ha_cluster_exception");
      Boolean masterDown = true;
      JSONObject status = null;
      if (!isServerUp("SLAVE", settings)) {
         statusMsg = HAErrorHandler.getStatusMsg("ads_admin_product_settings_ha_settings_not_disabled");
         return isServerUp("MASTER", settings)
            ? HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_down")
            : HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_slave_down");
      } else {
         status = deleteCluster("MASTER", settings, statusMsg);
         if (status.has("STATUS") && status.optString("STATUS").equalsIgnoreCase("success")) {
            masterDown = false;
            logger.log(Level.INFO, "HAClusterHandler.disableCluster(Settings) -> deleteCluster for master passed");
            statusMsg = HAErrorHandler.getStatusMsg("ads_admin_product_settings_ha_disabled");
            if (!notifyChildProducts("MASTER", "ads_admin_product_settings_ha_disabled", settings)) {
               statusMsg = HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_child_notification_failed");
            }
         }

         status = deleteCluster("SLAVE", settings, statusMsg);
         if (status.has("STATUS") && status.optString("STATUS").equalsIgnoreCase("success")) {
            logger.log(Level.INFO, "HAClusterHandler.disableCluster(Settings) -> deleteCluster for slave passed");
            statusMsg = HAErrorHandler.getStatusMsg("ads_admin_product_settings_ha_disabled");
            if (masterDown && !notifyChildProducts("SLAVE", "ads_admin_product_settings_ha_disabled", settings)) {
               statusMsg = HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_child_notification_failed");
            }
         }

         if (status.has("AUTH_ERROR")) {
            statusMsg = HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_config_auth_error");
         }

         return statusMsg;
      }
   }

   public static boolean validateClusterSettings(JSONObject settings, JSONObject statusMsg) throws Exception {
      if (!isServerUp("MASTER", settings)) {
         HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_down");
         return false;
      } else if (!isServerUp("SLAVE", settings)) {
         HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_down");
         return false;
      } else if (!isSameContext("MASTER", "SLAVE", settings)) {
         HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_slave_context_error");
         return false;
      } else if (isBindAddressConfigured("MASTER", settings)) {
         if (isBindAddressConfigured("SLAVE", settings)) {
            HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_slave_bindaddress_error");
         } else {
            HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_bindaddress_error");
         }

         return false;
      } else if (isBindAddressConfigured("SLAVE", settings)) {
         HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_bindaddress_error");
         return false;
      } else if (isSameHost("MASTER", settings.optString("SLAVE_SERVER_NAME"), settings)) {
         HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_master_same");
         return false;
      } else if (!validateCredentials("SLAVE", settings) && !validateCredentials("MASTER", settings)) {
         HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_both_invalid_credential");
         return false;
      } else if (!validateCredentials("SLAVE", settings) || !validateCredentials("MASTER", settings)) {
         HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_invalid_credential");
         return false;
      } else if (!isSameDomain("MASTER", "SLAVE", settings)) {
         HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_slave_domain_error");
         return false;
      } else if (isPublicIpInSameNetwork("MASTER", settings) && isPublicIpInSameNetwork("SLAVE", settings)) {
         JSONObject masterDetails = getServerDetails("MASTER", settings);
         JSONObject masterServiceDetails = masterDetails.has("SERVICE_DETAILS")
            ? new JSONObject(masterDetails.optString("SERVICE_DETAILS", null))
            : masterDetails;
         logger.log(Level.INFO, "HAMaster details : " + masterDetails);
         JSONObject slaveDetails = getServerDetails("SLAVE", settings);
         JSONObject slaveServiceDetails = slaveDetails.has("SERVICE_DETAILS") ? new JSONObject(slaveDetails.optString("SERVICE_DETAILS", null)) : slaveDetails;
         logger.log(Level.INFO, "HASlave details : " + slaveDetails);
         if (masterDetails.optString("IS_BUNDLED_DB").equalsIgnoreCase("true")
            && masterDetails.has("DB_TYPE")
            && !masterDetails.optString("DB_TYPE").equalsIgnoreCase("Postgres")) {
            HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_inbuilt_db_mismatch_error");
            return false;
         } else if (!slaveDetails.optString("PRODUCT_NAME").equalsIgnoreCase(masterDetails.optString("PRODUCT_NAME", null))) {
            HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_wrong_product");
            return false;
         } else if (masterDetails == null || !masterDetails.has("HA_SUPPORTED") || !Boolean.valueOf(masterDetails.optString("HA_SUPPORTED", "false"))) {
            HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_not_supported_master");
            return false;
         } else if (slaveDetails != null && slaveDetails.has("HA_SUPPORTED") && Boolean.valueOf(slaveDetails.optString("HA_SUPPORTED", "false"))) {
            if (!slaveDetails.optString("BUILD_NUMBER").equalsIgnoreCase(masterDetails.optString("BUILD_NUMBER", null))) {
               HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_version_error");
               return false;
            } else if (!slaveDetails.optString("BUILD_ARCHITECTURE").equalsIgnoreCase(masterDetails.optString("BUILD_ARCHITECTURE", null))) {
               HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_architecture_error");
               return false;
            } else {
               if (!masterDetails.optBoolean("INSTALLED_AS_SERVICE")) {
                  HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_service_not_installed");
                  if (!slaveDetails.optBoolean("INSTALLED_AS_SERVICE")) {
                     HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_service_not_installed");
                     return false;
                  }

                  if (!slaveServiceDetails.has("SERVICE_CREDENTIAL")) {
                     return false;
                  }

                  JSONObject serviceCred = slaveServiceDetails.getJSONObject("SERVICE_CREDENTIAL");
                  installService("MASTER", JSONUtil.appendJSON(settings, serviceCred));
               } else if (!slaveDetails.optBoolean("INSTALLED_AS_SERVICE")) {
                  HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_service_not_installed");
                  if (!masterServiceDetails.has("SERVICE_CREDENTIAL")) {
                     return false;
                  }

                  JSONObject serviceCred = masterServiceDetails.getJSONObject("SERVICE_CREDENTIAL");
                  installService("SLAVE", JSONUtil.appendJSON(settings, serviceCred));
               }

               if (masterServiceDetails.optBoolean("RUNNING_AS_SERVICE")) {
                  Boolean servicePrivileged = masterServiceDetails.optBoolean("SERVICE_ACCOUNT_PRIVILEGED", true);
                  if (!servicePrivileged) {
                     HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_service_not_privileged");
                     servicePrivileged = slaveServiceDetails.optBoolean("SERVICE_ACCOUNT_PRIVILEGED", true);
                     if (!servicePrivileged) {
                        HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_service_not_privileged");
                     }

                     return false;
                  } else if (slaveServiceDetails.optBoolean("RUNNING_AS_SERVICE")) {
                     servicePrivileged = slaveServiceDetails.optBoolean("SERVICE_ACCOUNT_PRIVILEGED", true);
                     if (!servicePrivileged) {
                        HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_service_not_privileged");
                        return false;
                     } else {
                        if (masterDetails.has("DB_TYPE")
                           && masterDetails.optString("DB_TYPE").equalsIgnoreCase("mssql")
                           && slaveDetails.has("DB_TYPE")
                           && !slaveDetails.optString("DB_TYPE").equalsIgnoreCase("mssql")) {
                           logger.log(Level.INFO, "Master running in MSSQL but Slave is not So need to check SQL Server Native Client");
                           if (!isNativeClientInstalled("SLAVE", settings)) {
                              HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_mssql_native_client_not_installed");
                              return false;
                           }
                        }

                        if (masterDetails.optString("IS_BUNDLED_DB").equalsIgnoreCase("false")
                           && masterDetails.has("DB_TYPE")
                           && !masterDetails.optString("DB_TYPE").equalsIgnoreCase("Postgres")
                           && !checkSlaveDBConnection(settings)) {
                           HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_db_connection_error");
                           return false;
                        } else if (isClusterExists("MASTER", settings)) {
                           HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_cluster_exists");
                           return false;
                        } else if (isClusterExists("SLAVE", settings)) {
                           HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_cluster_exists");
                           return false;
                        } else if (isSameHost("MASTER", settings.optString("PUBLIC_IP", null), settings)) {
                           HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_pip_same_as_master");
                           return false;
                        } else if (isSameHost("SLAVE", settings.optString("PUBLIC_IP", null), settings)) {
                           HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_pip_same_as_slave");
                           return false;
                        } else if (HAHandler.isPublicIpUsed(settings.optString("PUBLIC_IP", null))) {
                           HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_pip_already_used");
                           return false;
                        } else if (!settings.optString("VIRTUAL_HOST_NAME").equals("")
                           && isSameHost("MASTER", settings.optString("VIRTUAL_HOST_NAME"), settings)) {
                           HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_virtual_master_same");
                           return false;
                        } else if (!settings.optString("VIRTUAL_HOST_NAME").equals("")
                           && isSameHost("SLAVE", settings.optString("VIRTUAL_HOST_NAME"), settings)) {
                           HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_virtual_slave_same");
                           return false;
                        } else {
                           return true;
                        }
                     }
                  } else {
                     HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_not_running_as_service");
                     return false;
                  }
               } else {
                  HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_not_running_as_service");
                  if (!slaveServiceDetails.optBoolean("RUNNING_AS_SERVICE")) {
                     HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_not_running_as_service");
                     return false;
                  } else {
                     return false;
                  }
               }
            }
         } else {
            HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_not_supported_slave");
            return false;
         }
      } else {
         HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_pip_range_error");
         return false;
      }
   }

   public static void restartServer(JSONObject settings) throws Exception {
      String mTCall = "restart";

      try {
         boolean serverDown = true;
         String productName = settings.optString("HA_PRODUCT", CommonUtil.getProductName());
         Long productId = CommonUtil.getProductId(productName);
         if (!FeatureUtil.isFeatureEnabled(productId, "ENABLE_SECURE_HA")) {
            if (!clusterApiHash.containsKey(productName)) {
               JSONObject credentials = HAHandler.getCredentials(productName);
               if (credentials != null) {
                  setHACredential(credentials.optString("TECHNICIAN_NAME", null), credentials.optString("TECHNICIAN_PASSWORD", null), productName);
               }
            }

            if (settings.optBoolean("RESTART_MASTER") && isServerUp("MASTER", settings)) {
               serverDown = false;
               String url = constructURL("MASTER_SERVER_URL", settings);
               String params = constructParam(settings);
               if (!params.equals("")) {
                  params = params + "&";
               }

               params = params + "MTCALL=" + mTCall + "&HS_KEY=" + getHandshakeKey(settings) + "&CLUSTER_SETTINGS=";
               executeRestAPI(url, params, settings, mTCall);
            }

            if (settings.optBoolean("RESTART_SLAVE") && isServerUp("SLAVE", settings)) {
               serverDown = false;
               String url = constructURL("SLAVE_SERVER_URL", settings);
               String params = constructParam(settings);
               if (!params.equals("")) {
                  params = params + "&";
               }

               params = params + "MTCALL=" + mTCall + "&HS_KEY=" + getHandshakeKey(settings) + "&CLUSTER_SETTINGS=";
               executeRestAPI(url, params, settings, mTCall);
            }

            if (serverDown) {
               throw new Exception("HA_SERVER : Seems Down");
            }
         } else {
            String authKey = CommonUtil.getProductParamValue(productId, "HA_RESTART_AUTH_KEY");
            if (settings.optBoolean("RESTART_MASTER") && isServerUp("MASTER", settings)) {
               serverDown = false;
               String restartUrl = constructURL("MASTER_SERVER_URL", settings);
               String restartParams = "haAuthKey="
                  + authKey
                  + "&productName="
                  + HAClusterUtil.encodeBase64Param(productName)
                  + "&MTCALL="
                  + mTCall
                  + "&CLUSTER_SETTINGS=";
               executeRestAPI(restartUrl, restartParams, settings, mTCall);
            }

            if (settings.optBoolean("RESTART_SLAVE") && isServerUp("SLAVE", settings)) {
               serverDown = false;
               String url = constructURL("SLAVE_SERVER_URL", settings);
               String params = "haAuthKey=" + authKey + "&productName=" + HAClusterUtil.encodeBase64Param(productName);
               if (!params.isEmpty()) {
                  params = params + "&";
               }

               params = params + "MTCALL=" + mTCall + "&CLUSTER_SETTINGS=";
               executeRestAPI(url, params, settings, mTCall);
               CommonUtil.removeProductParam(productId, "HA_RESTART_AUTH_KEY");
            }

            if (serverDown) {
               throw new Exception("HA_SERVER : Seems Down");
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.restartServer -> " + var8.getMessage());
         throw var8;
      }
   }

   public static void setHandshakeKey(JSONObject settings) {
      String mTCall = "setHandshakeKey";

      try {
         RestAPIKey.getInstance();
         String hsKey = RestAPIKey.getKey();
         String url = constructURL("MASTER_SERVER_URL", settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + mTCall + "&HS_KEY=" + hsKey;
         RestAPIUtil.getConnectionResult(url, params);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.setHandshakeKey -> " + var5.getMessage());
      }
   }

   public static String getHandshakeKey(JSONObject settings) {
      String mTCall = "getHandshakeKey";
      String hsKey = "";

      try {
         String serverUrl = settings.optString("MASTER_SERVER_URL", null);
         String url = constructURL("MASTER_SERVER_URL", settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + mTCall + "&HANDSHAKE=false";
         String result = RestAPIUtil.getConnectionResult(url, params);
         hsKey = new JSONObject(result).optString("HS_KEY", null);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.getHandshakeKey -> " + var7.getMessage());
      }

      return hsKey;
   }

   public static boolean isSameContext(String haMaster, String haSlave, JSONObject settings) {
      boolean sameContext = true;

      try {
         String url = constructURL(haMaster + "_SERVER_URL", settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + "getDomain" + "&SERVER=" + haMaster;
         new JSONObject(RestAPIUtil.getConnectionResult(url, params));
         url = constructURL(haSlave + "_SERVER_URL", settings);
         new JSONObject(RestAPIUtil.getConnectionResult(url, params));
      } catch (FileNotFoundException var7) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.isSameContext -> " + var7.getMessage());
         sameContext = false;
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.isSameContext -> " + var8.getMessage());
      }

      return sameContext;
   }

   public static boolean isSameDomain(String haMaster, String haSlave, JSONObject settings) {
      boolean sameDomain = false;

      try {
         JSONObject masterDomainInfo = getDomainDetails(haMaster, settings);
         JSONObject slaveDomainInfo = getDomainDetails(haSlave, settings);
         if (masterDomainInfo.optString("DOMAIN_NAME").equalsIgnoreCase(slaveDomainInfo.optString("DOMAIN_NAME", null))) {
            sameDomain = true;
            settings.put(haMaster + "_DOMAIN_DETAILS", masterDomainInfo);
            settings.put(haSlave + "_DOMAIN_DETAILS", slaveDomainInfo);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.isSameDomain(haMaster,haSlave,settings) -> " + var6.getMessage());
      }

      return sameDomain;
   }

   public static JSONObject getDomainDetails(String server, JSONObject settings) {
      JSONObject domainDetails = new JSONObject();
      String mTCall = "getDomain";

      try {
         String url = constructURL(server + "_SERVER_URL", settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + mTCall + "&SERVER=" + server;
         JSONObject response = new JSONObject(RestAPIUtil.getConnectionResult(url, params));
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            domainDetails = response.getJSONObject("DOMAIN_DETAILS");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.isSameHost(server,hostName,settings) -> " + var7.getMessage());
      }

      return domainDetails;
   }

   public static boolean isSameHost(String server, String hostName, JSONObject settings) {
      boolean sameHost = false;
      String mTCall = "samehost";

      try {
         String url = constructURL(server + "_SERVER_URL", settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + mTCall + "&HOST_NAME=" + HAClusterUtil.encodeBase64Param(hostName);
         JSONObject response = new JSONObject(RestAPIUtil.getConnectionResult(url, params));
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            sameHost = true;
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.isSameHost(server,hostName,settings) -> " + var8.getMessage());
      }

      return sameHost;
   }

   public static boolean isClusterExists(String server, JSONObject settings) {
      boolean clusterExists = false;
      String mTCall = "exists";

      try {
         String url = constructURL(server + "_SERVER_URL", settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + mTCall;
         JSONObject response = new JSONObject(RestAPIUtil.getConnectionResult(url, params));
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            clusterExists = true;
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.isClusterExists(" + server + ",settings) -> " + var7.getMessage());
      }

      return clusterExists;
   }

   public static JSONObject getServerDetails(String server, JSONObject settings) {
      JSONObject details = null;

      try {
         String url = settings.optString(server + "_SERVER_URL", null) + "/servlet/GetProductVersion";
         StringBuilder paramsStr = new StringBuilder();
         if (settings.has("SLAVE_ADMIN_NAME") && settings.has("SLAVE_ADMIN_PASSWORD")) {
            paramsStr.append("USERNAME=" + CommonUtil.encodeUrl(settings.optString("SLAVE_ADMIN_NAME")));
            paramsStr.append("&PASSWORD=" + CommonUtil.encodeUrl(settings.optString("SLAVE_ADMIN_PASSWORD")));
            if (AuthUtil.getUserCredential() != null) {
               Credential userCredential = AuthUtil.getUserCredential();
               String domainName = userCredential.getDomainName();
               paramsStr.append("&domainName=" + CommonUtil.encodeUrl(domainName));
               paramsStr.append("&isProductUser" + (domainName.equals(CommonUtil.getApplicationDomainName()) ? "=true" : "=false"));
            }
         }

         String responseText = RestAPIUtil.getConnectionResult(url, paramsStr.toString());
         details = new JSONObject(responseText);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.getServerDetails(" + server + "settings) -> " + var7.getMessage());
      }

      return details;
   }

   public static boolean isServerUp(String server, JSONObject settings) {
      boolean isUp = false;

      try {
         String url = settings.optString(server + "_SERVER_PROTOCOL", null)
            + "://"
            + settings.optString(server + "_SERVER_NAME", null)
            + ":"
            + settings.get(server + "_SERVER_PORT");
         String context = settings.optString("SERVER_CONTEXT_PATH", null);
         if (context != null) {
            url = url + "/" + context;
         }

         isUp = JumpToHandler.testConnection(url);
         String productName = settings.optString("HA_PRODUCT", null);
         if (productName.equalsIgnoreCase("ManageEngine Exchange Reporter Plus")) {
            url = url + "/exchange";
         }

         settings.put(server + "_SERVER_URL", url);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.isServerUp(" + server + ",settings) -> " + var6.getMessage());
      }

      return isUp;
   }

   public static boolean validateCredentials(String server, JSONObject settings) {
      boolean isAuthenticated = false;
      String mTCall = "authenticate";

      try {
         String url = constructURL(server + "_SERVER_URL", settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         String domainName = null;
         if (AuthUtil.getUserCredential() != null) {
            Credential userCredential = AuthUtil.getUserCredential();
            domainName = userCredential.getDomainName();
            domainName = domainName.equals(CommonUtil.getApplicationDomainName()) ? null : domainName;
         }

         params = params
            + "MTCALL="
            + mTCall
            + "&USER_NAME="
            + settings.optString(server + "_ADMIN_NAME", null)
            + "&PASSWORD="
            + HAClusterUtil.encodeBase64Param(settings.optString(server + "_ADMIN_PASSWORD", null));
         if (domainName != null) {
            params = params + "&DOMAIN=" + HAClusterUtil.encodeBase64Param(domainName);
         }

         JSONObject response = new JSONObject(RestAPIUtil.getConnectionResult(url, params));
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            isAuthenticated = true;
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.validateCredentials(" + server + ",settings) -> " + var8.getMessage());
      }

      return isAuthenticated;
   }

   public static boolean checkSlaveDBConnection(JSONObject settings) {
      boolean dbConnection = false;
      String mTCall = "checkDBConnection";

      try {
         String url = settings.optString("SLAVE_SERVER_PROTOCOL", null)
            + "://"
            + settings.optString("SLAVE_SERVER_NAME", null)
            + ":"
            + settings.get("SLAVE_SERVER_PORT");
         String context = settings.optString("SERVER_CONTEXT_PATH", null);
         if (context != null) {
            url = url + "/" + context;
         }

         url = url + constructURL(null, settings);
         String params = constructParam(settings);
         new JSONObject();
         JSONObject dbProps;
         if (CommonUtil.getProductName().equalsIgnoreCase(settings.optString("HA_PRODUCT"))) {
            Properties dbProp = PersistenceInitializer.getDBProps(getFilePath(HA_DB_PARAMS));
            dbProp.setProperty("url", dbProp.getProperty("url").replace("localhost", settings.getJSONObject("MASTER_LOCAL_IP").optString("LOCAL_IP", null)));
            dbProps = JSONUtil.getJSONObject(dbProp);
         } else {
            dbProps = getDBProps(settings);
         }

         HAClusterUtil.splitDBUrl(dbProps);
         String productName = settings.optString("HA_PRODUCT", CommonUtil.getProductName());
         Long productId = CommonUtil.getProductId(productName);
         if (FeatureUtil.isFeatureEnabled(productId, "ENABLE_SECURE_HA")) {
            dbProps.put("password", HAClusterUtil.encodeBase64Param(dbProps.optString("password")));
            dbProps.put("username", HAClusterUtil.encodeBase64Param(dbProps.optString("username")));
         }

         settings.put("DB_PROP", dbProps);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + mTCall + "&CLUSTER_SETTINGS=";
         JSONObject response = executeRestAPI(url, params, settings, mTCall);
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            dbConnection = true;
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.checkSlaveDBConnection(SLAVE ,settings) - > " + var10.getMessage());
      }

      return dbConnection;
   }

   public static JSONObject getDBProps(JSONObject settings) {
      JSONObject dbProps = new JSONObject();
      String mTCall = "getDBProps";

      try {
         String url = settings.optString("MASTER_SERVER_PROTOCOL", null)
            + "://"
            + settings.optString("MASTER_SERVER_NAME", null)
            + ":"
            + settings.get("MASTER_SERVER_PORT");
         String context = settings.optString("SERVER_CONTEXT_PATH", null);
         if (context != null) {
            url = url + "/" + context;
         }

         url = url + constructURL(null, settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + mTCall;
         dbProps = new JSONObject(RestAPIUtil.getConnectionResult(url, params));
         dbProps.put("url", dbProps.optString("url").replace("localhost", settings.getJSONObject("MASTER_LOCAL_IP").optString("LOCAL_IP", null)));
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.checkSlaveDBConnection(SLAVE ,settings) - > " + var6.getMessage());
      }

      return dbProps;
   }

   public static boolean installService(String server, JSONObject settings) {
      boolean isServiceInstalled = false;
      String mTCall = "installService";

      try {
         String url = settings.optString(server + "_SERVER_PROTOCOL", null)
            + "://"
            + settings.optString(server + "_SERVER_NAME", null)
            + ":"
            + settings.get(server + "_SERVER_PORT");
         String context = settings.optString("SERVER_CONTEXT_PATH", null);
         if (context != null) {
            url = url + "/" + context;
         }

         url = url + constructURL(null, settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         if (settings.has("DOMAIN_NAME")) {
            params = params
               + "MTCALL="
               + mTCall
               + "&USER_NAME="
               + HAClusterUtil.encodeBase64Param(settings.optString("USER_NAME", null))
               + "&DOMAIN="
               + settings.optString("DOMAIN_NAME", null)
               + "&PASSWORD="
               + HAClusterUtil.encodeBase64Param(settings.optString("PASSWORD", null));
         } else {
            params = params + "MTCALL=" + mTCall;
         }

         JSONObject response = new JSONObject(RestAPIUtil.getConnectionResult(url, params));
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            isServiceInstalled = true;
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.installService(" + server + ",settings) - > " + var8.getMessage());
      }

      return isServiceInstalled;
   }

   public static boolean updateServiceCredentials(String server, JSONObject settings) {
      boolean isServicePrivileged = false;
      String mTCall = "updateServiceCredentials";

      try {
         String url = settings.optString(server + "_SERVER_PROTOCOL", null)
            + "://"
            + settings.optString(server + "_SERVER_NAME", null)
            + ":"
            + settings.get(server + "_SERVER_PORT");
         String context = settings.optString("SERVER_CONTEXT_PATH", null);
         if (context != null) {
            url = url + "/" + context;
         }

         url = url + constructURL(null, settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         if (settings.has("DOMAIN_NAME")) {
            params = params
               + "MTCALL="
               + mTCall
               + "&USER_NAME="
               + HAClusterUtil.encodeBase64Param(settings.optString("USER_NAME", null))
               + "&DOMAIN="
               + settings.optString("DOMAIN_NAME", null)
               + "&PASSWORD="
               + HAClusterUtil.encodeBase64Param(settings.optString("PASSWORD", null));
         } else {
            params = params + "MTCALL=" + mTCall;
         }

         JSONObject response = new JSONObject(RestAPIUtil.getConnectionResult(url, params));
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            isServicePrivileged = true;
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.updateServiceCredentials(" + server + ",settings) - > " + var8.getMessage());
      }

      return isServicePrivileged;
   }

   public static boolean isPublicIpInSameNetwork(String server, JSONObject settings) {
      boolean isSameNetwork = false;
      String mTCall = "ipRange";

      try {
         String url = constructURL(server + "_SERVER_URL", settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + mTCall + "&CLUSTER_SETTINGS=";
         JSONObject response = executeRestAPI(url, params, settings, mTCall);
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            isSameNetwork = true;
            settings.put(server + "_LOCAL_IP", response.getJSONObject("LOCAL_IP_DETAILS"));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.isPublicIpInSameNetwork(" + server + ",settings) -> " + var7.getMessage());
      }

      return isSameNetwork;
   }

   public static boolean createCluster(String server, JSONObject settings, JSONObject statusMsg) {
      String mTCall = "createCluster";

      try {
         String url = constructURL(server + "_SERVER_URL", settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + mTCall + "&SERVER=" + server + "&CLUSTER_SETTINGS=";
         statusMsg = executeRestAPI(url, params, settings, mTCall);
         if (statusMsg.optString("STATUS").equalsIgnoreCase("success")) {
            if (server.equalsIgnoreCase("MASTER")) {
               settings.put("DB_CONF", statusMsg.getJSONObject("DB_CONF"));
            }

            return true;
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.createCluster(" + server + ",settings,statusMsg) -> " + var6.getMessage());
      }

      return false;
   }

   public static JSONObject deleteCluster(String server, JSONObject settings, JSONObject statusMsg) {
      String mTCall = "deleteCluster";

      try {
         if (!isServerUp(server, settings)) {
            if (server.equalsIgnoreCase("MASTER")) {
               HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_master_down");
            } else {
               HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_slave_down");
            }

            return statusMsg;
         }

         String url = constructURL(server + "_SERVER_URL", settings);
         String params = constructParam(settings);
         String currentProductName = CommonUtil.getProductName();
         String productName = settings.optString("HA_PRODUCT");
         Long productId = CommonUtil.getProductId(productName);
         if (!currentProductName.equals(productName) && CommonUtil.isParentProduct() && FeatureUtil.isFeatureEnabled(productId, "ENABLE_SECURE_HA")) {
            String haRemovalAuthKey = CommonUtil.getProductParamValue(productId, "HA_REMOVAL_AUTH_KEY");
            String pointProductParams = "haAuthKey=" + haRemovalAuthKey + "&productName=" + HAClusterUtil.encodeBase64Param(productName);
            pointProductParams = pointProductParams + "&MTCALL=" + mTCall + "&SERVER=" + server + "&CLUSTER_SETTINGS=";
            return executeRestAPI(url, pointProductParams, settings, mTCall);
         }

         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + mTCall + "&SERVER=" + server + "&CLUSTER_SETTINGS=";
         statusMsg = executeRestAPI(url, params, settings, mTCall);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.deleteCluster(" + server + ",settings,statusMsg) -> " + var11.getMessage());
      }

      return statusMsg;
   }

   public static boolean notifyChildProducts(String server, String message, JSONObject settings) {
      String mTCall = "notify";

      try {
         String url = constructURL(server + "_SERVER_URL", settings);
         String params = constructParam(settings);
         String currentProductName = CommonUtil.getProductName();
         String productName = settings.optString("HA_PRODUCT");
         Long productId = CommonUtil.getProductId(productName);
         if (!currentProductName.equals(productName)
            && CommonUtil.isParentProduct()
            && message.equalsIgnoreCase("ads_admin_product_settings_ha_disabled")
            && FeatureUtil.isFeatureEnabled(productId, "ENABLE_SECURE_HA")) {
            String haRemovalAuthKey = CommonUtil.getProductParamValue(productId, "HA_REMOVAL_AUTH_KEY");
            String pointProductParams = "haAuthKey=" + haRemovalAuthKey + "&productName=" + HAClusterUtil.encodeBase64Param(productName);
            pointProductParams = pointProductParams + "&MTCALL=" + mTCall + "&MESSAGE=" + message + "&CLUSTER_SETTINGS=";
            JSONObject response = executeRestAPI(url, pointProductParams, settings, mTCall);
            if (response.optString("STATUS").equalsIgnoreCase("success")) {
               return true;
            }
         }

         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + mTCall + "&MESSAGE=" + message + "&CLUSTER_SETTINGS=";
         JSONObject response = executeRestAPI(url, params, settings, mTCall);
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            return true;
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.notifyChildProducts(" + server + ",settings) -> " + var12.getMessage());
      }

      return false;
   }

   public static void updateHASettings(JSONObject settings) throws Exception {
      String server = null;
      if (isServerUp("MASTER", settings)) {
         server = "MASTER";
      } else if (isServerUp("SLAVE", settings)) {
         server = "SLAVE";
      }

      String mTCall = "update";
      String url = constructURL(server + "_SERVER_URL", settings);
      String params = constructParam(settings);
      if (!params.equals("")) {
         params = params + "&";
      }

      params = params + "MTCALL=" + mTCall + "&CLUSTER_SETTINGS=";
      JSONObject response = executeRestAPI(url, params, settings, mTCall);
      if (!response.optString("STATUS").equalsIgnoreCase("success")) {
         throw new Exception("Unable to save the settings.");
      }
   }

   public static void removeHASettings(JSONObject settings) throws Exception {
      if (isServerUp("SLAVE", settings)) {
         String mTCall = "remove";
         String url = constructURL("SLAVE_SERVER_URL", settings);
         String params = constructParam(settings);
         String currentProductName = CommonUtil.getProductName();
         String productName = settings.optString("HA_PRODUCT");
         Long productId = CommonUtil.getProductId(productName);
         if (!currentProductName.equals(productName) && CommonUtil.isParentProduct() && FeatureUtil.isFeatureEnabled(productId, "ENABLE_SECURE_HA")) {
            String haRemovalAuthKey = CommonUtil.getProductParamValue(productId, "HA_REMOVAL_AUTH_KEY");
            String pointProductParams = "haAuthKey=" + haRemovalAuthKey + "&productName=" + HAClusterUtil.encodeBase64Param(productName);
            pointProductParams = pointProductParams + "&MTCALL=" + mTCall + "&CLUSTER_SETTINGS=";
            JSONObject response = executeRestAPI(url, pointProductParams, settings, mTCall);
            if (!response.optString("STATUS").equalsIgnoreCase("success")) {
               throw new Exception("Unable to remove the settings.");
            }
         } else {
            if (!params.equals("")) {
               params = params + "&";
            }

            params = params + "MTCALL=" + mTCall + "&CLUSTER_SETTINGS=";
            JSONObject response = executeRestAPI(url, params, settings, mTCall);
            if (!response.optString("STATUS").equalsIgnoreCase("success")) {
               throw new Exception("Unable to remove the settings.");
            }
         }
      }
   }

   public static boolean isNativeClientInstalled(String server, JSONObject settings) {
      boolean nativeClient = false;
      String mTCall = "nativeClient";

      try {
         String url = constructURL(server + "_SERVER_URL", settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + mTCall;
         JSONObject response = new JSONObject(RestAPIUtil.getConnectionResult(url, params));
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            nativeClient = true;
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.isNativeClientInstalled(" + server + ",settings) -> " + var7.getMessage());
      }

      return nativeClient;
   }

   public static void notifyParent(JSONObject settings, boolean status) {
      try {
         String host = status ? settings.optString("MASTER_SERVER_NAME", null) : settings.optString("PUBLIC_IP", null);
         int port = settings.getInt("MASTER_SERVER_PORT");
         String protocol = settings.optString("MASTER_SERVER_PROTOCOL", null);
         String url = constructURL(null, settings);
         url = CommonUtil.constructURL(protocol, host, port, settings.optString("SERVER_CONTEXT_PATH", null), url).toString();
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + "notifyParentProduct";
         params = params + "&PRODUCT_NAME=" + settings.optString("HA_PRODUCT", null);
         params = params + "&STATUS=" + status;
         JSONObject response = new JSONObject(RestAPIUtil.getConnectionResult(url, params));
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            logger.log(Level.SEVERE, "Parent Product Table Updated Successfully");
         } else {
            logger.log(Level.SEVERE, "Parent Product Not updated");
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception Occured while notifying parent product");
      }
   }

   public static JSONObject getWrapperProperties(String haMaster, JSONObject settings) {
      JSONObject wrapperProp = new JSONObject();

      try {
         String url = constructURL(haMaster + "_SERVER_URL", settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + "getWrapperProperties";
         String responseText = RestAPIUtil.getConnectionResult(url, params);
         wrapperProp = new JSONObject(responseText);
         logger.log(Level.INFO, "HAClusterHandler.getWrapperProperties -> " + wrapperProp);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in HAClusterHandler.getWrapperProperties -> " + var6.getMessage());
      }

      return wrapperProp;
   }

   public static boolean isBindAddressConfigured(String server, JSONObject settings) {
      boolean result = false;

      try {
         String url = constructURL(server + "_SERVER_URL", settings);
         String params = constructParam(settings);
         if (!params.equals("")) {
            params = params + "&";
         }

         params = params + "MTCALL=" + "isBindAddressConfigured";
         JSONObject response = new JSONObject(RestAPIUtil.getConnectionResult(url, params));
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            result = true;
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.isSameContext -> " + var6.getMessage());
      }

      return result;
   }

   public static void setHACredential(String userName, String password, String productName) {
      try {
         JSONObject credentialObjs = new JSONObject();
         credentialObjs.put("TECHNICIAN_NAME", userName);
         credentialObjs.put("TECHNICIAN_PASSWORD", password);
         String domainName = null;
         if (AuthUtil.getUserCredential() != null) {
            Credential userCredential = AuthUtil.getUserCredential();
            domainName = userCredential.getDomainName();
            if (!domainName.equals(CommonUtil.getApplicationDomainName())) {
               credentialObjs.put("DOMAIN", domainName);
            }
         }

         String credential = credentialObjs.toString();
         String haClusterApi = "/servlet/ADSHACluster?credential=" + HAClusterUtil.encodeBase64Param(credential);
         clusterApiHash.put(productName, haClusterApi);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static String constructURL(String url) {
      String haClusterApi = "/servlet/ADSHACluster";
      return url + haClusterApi;
   }

   public static String constructURL(String param, JSONObject settings) {
      String haClusterApi = "/servlet/ADSHACluster";
      String url = "";

      try {
         if (param != null && settings.has(param)) {
            url = settings.optString(param, null);
         }

         haClusterApi = url + haClusterApi;
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return haClusterApi;
   }

   public static String constructParam(JSONObject settings) {
      String productName = settings.get("HA_PRODUCT") != null ? settings.optString("HA_PRODUCT", null) : CommonUtil.getProductName();
      return constructParam(productName);
   }

   public static String constructParam(String productName) {
      String haClusterApiParam = "";
      JSONObject credentials = null;
      String hsKey = null;

      try {
         if (!CommonUtil.isSameProduct(productName)) {
            credentials = HAHandler.getCredentials(productName);
            if (!JSONUtil.isNullOrEmpty(credentials)) {
               setHACredential(credentials.optString("TECHNICIAN_NAME", null), credentials.optString("TECHNICIAN_PASSWORD", null), productName);
            }
         }

         if (clusterApiHash.containsKey(productName)) {
            haClusterApiParam = (String)clusterApiHash.get(productName);
            haClusterApiParam = haClusterApiParam.substring(haClusterApiParam.indexOf("?") + 1);
         }

         boolean isHAEnabled = HAHandler.isHAEnabled(productName);
         if (isHAEnabled) {
            RestAPIKey.getInstance();
            hsKey = RestAPIKey.getKey();
            CommonUtil.setProductParamValue(String.valueOf(CommonUtil.getProductId(productName)), "HA_AUTH_KEY", hsKey);
            if (haClusterApiParam.contains("credential")) {
               haClusterApiParam = haClusterApiParam + "&haAuthKey=" + hsKey + "&productName=" + HAClusterUtil.encodeBase64Param(productName);
            } else if (haClusterApiParam.isEmpty()) {
               haClusterApiParam = "haAuthKey=" + hsKey + "&productName=" + HAClusterUtil.encodeBase64Param(productName);
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return haClusterApiParam;
   }

   private static JSONObject executeRestAPI(String url, String params, JSONObject clusterSettings, String mTCall) throws Exception {
      JSONObject response;
      try {
         response = new JSONObject(RestAPIUtil.getConnectionResult(url, params + filterClusterSettingsParam(clusterSettings, mTCall)));
      } catch (Exception var10) {
         JSONObject tempClusterSettings = new JSONObject(clusterSettings.toString());
         JSONObject dbProp = tempClusterSettings.has("DB_PROP") ? tempClusterSettings.getJSONObject("DB_PROP") : null;
         if (dbProp != null) {
            JSONObject tempDbProp = new JSONObject(dbProp.toString());
            String dbUrl = HAClusterUtil.contructDBurl(tempDbProp.optJSONObject("url"), tempDbProp.optString("drivername"));
            tempDbProp.put("url", dbUrl);
            tempClusterSettings.put("DB_PROP", tempDbProp);
         }

         response = new JSONObject(RestAPIUtil.getConnectionResult(url, params + HAClusterUtil.encodeBase64Param(tempClusterSettings.toString())));
      }

      return response;
   }

   protected static JSONObject filterClusterSettingsParam(JSONObject clusterSettings, String mTCall) {
      JSONObject filterParams = new JSONObject();
      ArrayList<String> encodeParamsList = new ArrayList<>();
      if (mTCall.equals("restart")) {
         String[] requiredParams = new String[]{
            "HA_PRODUCT", "MASTER_SERVER_NAME", "SLAVE_SERVER_NAME", "RESTART_SLAVE", "COMMON_DB_NAME", "MASTER_SERVER_URL"
         };
         filterParams(clusterSettings, filterParams, requiredParams, encodeParamsList);
      }

      if (mTCall.equals("checkDBConnection")) {
         String[] requiredParams = new String[]{"DB_PROP"};
         filterParams(clusterSettings, filterParams, requiredParams, encodeParamsList);
      }

      if (mTCall.equals("ipRange")) {
         String[] requiredParams = new String[]{"PUBLIC_IP", "USED_PUBLIC_IPS"};
         filterParams(clusterSettings, filterParams, requiredParams, encodeParamsList);
      }

      if (mTCall.equals("createCluster")) {
         String[] requiredParams = new String[]{
            "MASTER_SERVER_NAME",
            "SLAVE_SERVER_NAME",
            "MASTER_LOCAL_IP",
            "SLAVE_LOCAL_IP",
            "PUBLIC_IP",
            "MASTER_DOMAIN_DETAILS",
            "SLAVE_DOMAIN_DETAILS",
            "DB_CONF",
            "WRAPPER_PROPS",
            "VIRTUAL_HOST_NAME",
            "MASTER_SERVER_PROTOCOL",
            "MASTER_SERVER_PORT"
         };
         filterParams(clusterSettings, filterParams, requiredParams, encodeParamsList);
      }

      if (mTCall.equals("deleteCluster")) {
         String[] requiredParams = new String[]{"PUBLIC_IP", "SLAVE_SERVER_NAME"};
         filterParams(clusterSettings, filterParams, requiredParams, encodeParamsList);
      }

      if (mTCall.equals("notify")) {
         String[] requiredParams = new String[]{"MASTER_SERVER_NAME", "PUBLIC_IP", "VIRTUAL_HOST_NAME", "MASTER_SERVER_PROTOCOL", "MASTER_SERVER_PORT"};
         filterParams(clusterSettings, filterParams, requiredParams, encodeParamsList);
      }

      if (mTCall.equals("update")) {
         String[] encodeParams = getClusterUpdateEncodeParams();
         encodeParamsList = new ArrayList<>(Arrays.asList(encodeParams));
         String[] requiredParams = new String[]{
            "HA_PRODUCT",
            "MASTER_SERVER_NAME",
            "SLAVE_SERVER_NAME",
            "PUBLIC_IP",
            "MASTER_ADMIN_NAME",
            "MASTER_ADMIN_PASSWORD",
            "USERNAME",
            "PASSWORD",
            "VIRTUAL_HOST_NAME",
            "DB_CONF"
         };
         filterParams(clusterSettings, filterParams, requiredParams, encodeParamsList);
      }

      if (mTCall.equals("remove")) {
         String[] requiredParams = new String[]{"HA_PRODUCT"};
         filterParams(clusterSettings, filterParams, requiredParams, encodeParamsList);
      }

      return filterParams;
   }

   private static void filterParams(JSONObject clusterSettings, JSONObject filterParams, String[] allowedParams, ArrayList<String> encodeParams) {
      for (int i = 0; i < allowedParams.length; i++) {
         if (clusterSettings.has(allowedParams[i])) {
            if (encodeParams.contains(allowedParams[i])) {
               String productName = clusterSettings.optString("HA_PRODUCT", CommonUtil.getProductName());
               Long productId = CommonUtil.getProductId(productName);
               if (FeatureUtil.isFeatureEnabled(productId, "ENABLE_SECURE_HA")) {
                  filterParams.put(allowedParams[i], HAClusterUtil.encodeBase64Param(clusterSettings.getString(allowedParams[i])));
               } else {
                  filterParams.put(allowedParams[i], CommonUtil.encodeUrl(clusterSettings.getString(allowedParams[i])));
               }
            } else {
               filterParams.put(allowedParams[i], clusterSettings.get(allowedParams[i]));
            }
         }
      }
   }

   protected static String[] getClusterUpdateEncodeParams() {
      return new String[]{"MASTER_ADMIN_NAME", "MASTER_ADMIN_PASSWORD", "USERNAME", "PASSWORD"};
   }

   public static void storeAuthKey(JSONObject settings) {
      try {
         storeRestartAuthKey(settings);
         storeRemovalAuthKey(settings);
         clusterApiHash.clear();
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.storeAuthKey -> " + var2.getMessage());
      }
   }

   private static void storeRestartAuthKey(JSONObject settings) throws Exception {
      String mTCallStoreHARestartAuthKey = "storeHARestartAuthKey";

      try {
         String productName = settings.optString("HA_PRODUCT", CommonUtil.getProductName());
         Long productId = CommonUtil.getProductId(productName);
         String slaveURL = settings.optString("MASTER_SERVER_PROTOCOL")
            + "://"
            + settings.optString("SLAVE_SERVER_NAME")
            + ":"
            + settings.optString("MASTER_SERVER_PORT");
         String url = constructURL(slaveURL);
         String params = constructParam(settings);
         if (!params.isEmpty()) {
            params = params + "&";
         }

         params = params + "MTCALL=" + mTCallStoreHARestartAuthKey + "&CLUSTER_SETTINGS=";
         String currentProductName = CommonUtil.getProductName();
         if (!currentProductName.equals(productName) && CommonUtil.isParentProduct()) {
            String restartAuthKey = CommonUtil.getProductParamValue(productId, "HA_AUTH_KEY");
            CommonUtil.setProductParamValue(String.valueOf(productId), "HA_RESTART_AUTH_KEY", restartAuthKey);
         }

         executeRestAPI(url, params, settings, mTCallStoreHARestartAuthKey);
         String masterUrl = settings.optString("MASTER_SERVER_PROTOCOL")
            + "://"
            + settings.optString("MASTER_SERVER_NAME")
            + ":"
            + settings.optString("MASTER_SERVER_PORT");
         String masterURL = constructURL(masterUrl);
         executeRestAPI(masterURL, params, settings, mTCallStoreHARestartAuthKey);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.storeRestartAuthKey -> " + var10.getMessage());
      }
   }

   private static void storeRemovalAuthKey(JSONObject settings) throws Exception {
      String mTCallStoreHARemovalAuthKey = "storeHARemovalAuthKey";

      try {
         String productName = settings.optString("HA_PRODUCT", CommonUtil.getProductName());
         Long productId = CommonUtil.getProductId(productName);
         String currentProductName = CommonUtil.getProductName();
         if (!currentProductName.equals(productName) && CommonUtil.isParentProduct()) {
            String removalAuthKeyStoreParams = constructParam(settings);
            String removalAuthKey = CommonUtil.getProductParamValue(productId, "HA_AUTH_KEY");
            CommonUtil.setProductParamValue(String.valueOf(productId), "HA_REMOVAL_AUTH_KEY", removalAuthKey);
            if (!removalAuthKeyStoreParams.isEmpty()) {
               removalAuthKeyStoreParams = removalAuthKeyStoreParams + "&";
            }

            removalAuthKeyStoreParams = removalAuthKeyStoreParams + "MTCALL=" + mTCallStoreHARemovalAuthKey + "&CLUSTER_SETTINGS=";
            String masterUrl = settings.optString("MASTER_SERVER_PROTOCOL")
               + "://"
               + settings.optString("MASTER_SERVER_NAME")
               + ":"
               + settings.optString("MASTER_SERVER_PORT");
            String masterURL = constructURL(masterUrl);
            executeRestAPI(masterURL, removalAuthKeyStoreParams, settings, mTCallStoreHARemovalAuthKey);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in HAClusterHandler.storeRemovalAuthKey -> " + var9.getMessage());
      }
   }
}
