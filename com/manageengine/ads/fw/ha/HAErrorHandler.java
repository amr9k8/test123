package com.manageengine.ads.fw.ha;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class HAErrorHandler extends HAConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONObject getStatusMsg(String errorCode) {
      return getStatusMsg(null, errorCode);
   }

   public static JSONObject getStatusMsg(JSONObject status, String errorCode) {
      JSONObject statusMsg = status;
      if (status == null) {
         statusMsg = new JSONObject();
      }

      logger.log(Level.INFO, "HAErrorHandler.getStatusMsg() - > " + errorCode);

      try {
         if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_enabled")) {
            statusMsg.put("CLUSTER_STATUS", "success");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_enabled");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_disabled")) {
            statusMsg.put("CLUSTER_STATUS", "success");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_disabled");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_not_supported_master")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_not_supported_master");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_not_supported_slave")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_not_supported_slave");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_master_service_not_installed")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_master_service_not_installed");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_slave_service_not_installed")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_slave_service_not_installed");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_master_not_running_as_service")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_master_not_running_as_service");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_not_running_as_service")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_not_running_as_service");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_service_not_installed")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_service_not_installed");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_slave_not_running_as_service")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_slave_not_running_as_service");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_master_service_not_privileged")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_master_service_not_privileged");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_slave_service_not_privileged")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_slave_service_not_privileged");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_service_not_privileged")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_service_not_privileged");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_master_down")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_master_down");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_slave_down")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_slave_down");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_master_slave_down")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_master_slave_down");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_slave_master_same")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_slave_master_same");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_virtual_master_same")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_virtual_master_same");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_virtual_slave_same")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_virtual_slave_same");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_slave_wrong_product")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_slave_wrong_product");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_slave_version_error")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_slave_version_error");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_slave_architecture_error")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_slave_architecture_error");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_slave_invalid_credential")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_slave_invalid_credential");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_invalid_credential")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_invalid_credential");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_both_invalid_credential")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_both_invalid_credential");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_pip_already_used")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_pip_already_used");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_pip_same_as_master")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_pip_same_as_master");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_pip_same_as_slave")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_pip_same_as_slave");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_pip_range_error")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_pip_range_error");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_master_slave_domain_error")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_master_slave_domain_error");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_master_cluster_exists")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_master_cluster_exists");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_slave_cluster_exists")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_slave_cluster_exists");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_cluster_exception")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_cluster_exception");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_slave_db_connection_error")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_slave_db_connection_error");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_slave_mssql_native_client_not_installed")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_slave_mssql_native_client_not_installed");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_master_child_notification_failed")) {
            statusMsg.put("NOTIFY_STATUS", "warning");
            statusMsg.put("NOTIFY_MESSAGE", "ads_admin_product_settings_ha_master_child_notification_failed");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_settings_disabled")) {
            statusMsg.put("STATUS", "success");
            statusMsg.put("MESSAGE", "ads_admin_product_settings_ha_settings_disabled");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_settings_not_disabled")) {
            statusMsg.put("STATUS", "error");
            statusMsg.put("MESSAGE", "ads_admin_product_settings_ha_settings_not_disabled");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_settings_already_disabled")) {
            statusMsg.put("STATUS", "error");
            statusMsg.put("MESSAGE", "ads_admin_product_settings_ha_settings_already_disabled");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_settings_configured")) {
            statusMsg.put("STATUS", "success");
            statusMsg.put("MESSAGE", "ads_admin_product_settings_ha_settings_configured");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_settings_not_configured")) {
            statusMsg.put("STATUS", "error");
            statusMsg.put("MESSAGE", "ads_admin_product_settings_ha_settings_not_configured");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_settings_already_configured")) {
            statusMsg.put("STATUS", "error");
            statusMsg.put("MESSAGE", "ads_admin_product_settings_ha_settings_already_configured");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_master_slave_context_error")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_master_slave_context_error");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_master_slave_bindaddress_error")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_master_slave_bindaddress_error");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_master_bindaddress_error")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_master_bindaddress_error");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_slave_bindaddress_error")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_slave_bindaddress_error");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_master_inbuilt_db_mismatch_error")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_master_inbuilt_db_mismatch_error");
         } else if (errorCode.equalsIgnoreCase("ads_admin_product_settings_ha_config_auth_error")) {
            statusMsg.put("CLUSTER_STATUS", "error");
            statusMsg.put("CLUSTER_MESSAGE", "ads_admin_product_settings_ha_config_auth_error");
         } else {
            statusMsg.put("STATUS", "error");
            statusMsg.put("MESSAGE", "ads_admin_product_settings_ha_exception");
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage());
      }

      return statusMsg;
   }
}
