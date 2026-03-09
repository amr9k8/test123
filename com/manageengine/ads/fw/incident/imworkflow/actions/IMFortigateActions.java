package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IMFortigateActions extends IMBlockAction {
   @Override
   public JSONObject checkPrerequisites(JSONObject blockJson) {
      String firewallType = "";

      try {
         JSONArray inputDetails = blockJson.getJSONArray("inputDetails");

         for (int i = 0; i < inputDetails.length(); i++) {
            JSONObject attributeDetails = inputDetails.getJSONObject(i);
            if (attributeDetails != null) {
               String attribName = attributeDetails.optString("ATTRIB_NAME", "");
               if (attribName.equalsIgnoreCase("firewallType")) {
                  firewallType = attributeDetails.optString("VALUE", "");
               }
            }
         }
      } catch (JSONException var8) {
         logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }

      boolean notificationNeeded = IMUtil.checkCredentials(firewallType);
      if (notificationNeeded) {
         this.prerequisiteObject = new JSONObject();

         try {
            rb = I18N.getInstance().getBundle();
            this.prerequisiteObject.put("prerequisiteText", rb.getString("ads.incident_workflow.restApiPrerequisiteText"));
            this.prerequisiteObject.put("helpUrl", rb.getString("ads.incident_workflow.fortigate_help_url"));
         } catch (Exception var7) {
            logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
         }

         return this.prerequisiteObject;
      } else {
         return null;
      }
   }

   private boolean handleResponseCode(HttpURLConnection connection, String objectName, String objectType) throws IOException {
      Integer responseCode = connection.getResponseCode();
      if (responseCode == 200) {
         BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream()));
         String totalOutput = "";

         String output;
         while ((output = br.readLine()) != null) {
            totalOutput = totalOutput + output;
         }

         logger.log(Level.INFO, "Response received => " + totalOutput);
         JSONObject jsonResponse = new JSONObject(totalOutput);
         this.addExecutionAudit(
            2,
            rb.handleGetObject(
               "ads.incident_workflow." + objectType.replace(' ', '_').toLowerCase() + "_added_to_path",
               new String[]{jsonResponse.getString("path"), jsonResponse.getString("name"), jsonResponse.getString("vdom"), objectName}
            )
         );
         return true;
      } else if (responseCode != 500) {
         if (responseCode == 403) {
            this.addExecutionAudit(
               3,
               rb.handleGetObject("ads.incident_workflow.error_code", new String[]{connection.getResponseCode() + " " + connection.getResponseMessage()})
                  + ". "
                  + rb.getString("ads.incident_workflow.user_permission_not_enough")
            );
            return false;
         } else if (responseCode == 401) {
            this.addExecutionAudit(
               3,
               rb.handleGetObject("ads.incident_workflow.error_code", new String[]{connection.getResponseCode() + " " + connection.getResponseMessage()})
                  + ". "
                  + rb.getString("ads.incident_workflow.report.Authorization_failed")
                  + ":"
                  + rb.getString("ads.incident_workflow.statuscode.displaytext.invalidcredentials")
            );
            return false;
         } else if (responseCode == 429) {
            this.addExecutionAudit(
               3,
               rb.handleGetObject("ads.incident_workflow.error_code", new String[]{connection.getResponseCode() + " " + connection.getResponseMessage()})
                  + ". "
                  + rb.getString("ads.incident_workflow.too_many_requests_disable_rule")
            );
            return false;
         } else {
            this.addExecutionAudit(
               3, rb.handleGetObject("ads.incident_workflow.error_code", new String[]{connection.getResponseCode() + " " + connection.getResponseMessage()})
            );
            return false;
         }
      } else {
         if (connection.getErrorStream() != null) {
            BufferedReader br1 = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
            String totalOutput = "";

            String output;
            while ((output = br1.readLine()) != null) {
               totalOutput = totalOutput + output;
            }

            JSONObject jsonResponse = new JSONObject(totalOutput);
            String cli_error = jsonResponse.optString("cli_error");
            logger.log(Level.INFO, "Error Response received => " + totalOutput);
            if (cli_error != null) {
               this.addExecutionAudit(3, cli_error);
               if (cli_error.contains("Return code")) {
                  return false;
               }
            }
         }

         this.addExecutionAudit(
            3,
            rb.handleGetObject("ads.incident_workflow.error_code", new String[]{connection.getResponseCode() + " " + connection.getResponseMessage()})
               + ". "
               + rb.getString("ads.incident_workflow.check_the_details")
         );
         return false;
      }
   }

   private JSONArray putJSONObjectValueIntoJSONArray(String jsonObjKey, String value) {
      JSONArray jsonArray = new JSONArray();
      JSONObject jsonObject = new JSONObject();
      jsonObject.put(jsonObjKey, value);
      jsonArray.put(jsonObject);
      return jsonArray;
   }

   private boolean addAddressToMemberGroup(String protocol, String port, String firewallDevice, String restAPIKey, String ipAddress, String namePrefix) {
      HttpURLConnection connection = null;
      String addAddressUrl = protocol + "://" + firewallDevice + ":" + port + "/api/v2/cmdb/firewall/address?datasource=1&vdom=root";
      logger.log(Level.INFO, "Adding address object. URL Formed=> " + addAddressUrl);

      try {
         connection = ADSURLConnection.openADSURLConnection(addAddressUrl, 75000, "POST");
         connection.setDoOutput(true);
         connection.setRequestProperty("Authorization", "Bearer " + restAPIKey);
         JSONObject requestBody = new JSONObject();
         requestBody.put("name", namePrefix);
         if (!ipAddress.contains("/")) {
            requestBody.put("subnet", ipAddress + "/32");
         } else {
            requestBody.put("subnet", ipAddress);
         }

         requestBody.put("color", "0");
         logger.log(Level.INFO, requestBody.toString());

         try (OutputStream os = connection.getOutputStream()) {
            byte[] input = requestBody.toString().getBytes("utf-8");
            os.write(input, 0, input.length);
         }

         return this.handleResponseCode(connection, namePrefix, "address object");
      } catch (Exception var23) {
         logger.log(Level.INFO, "", (Throwable)var23);
         String message = var23.getMessage();
         if (message == null) {
            message = var23.toString();
         }

         this.addExecutionAudit(3, rb.getString(message));
         return false;
      }
   }

   public boolean addFirewallRule(
      String protocol,
      String port,
      String firewallDevice,
      String restAPIKey,
      String sourceName,
      String destinationName,
      String firewallRuleName,
      String srcInterface,
      String destInterface,
      String permit
   ) {
      HttpURLConnection connection = null;
      String addAddressUrl = protocol + "://" + firewallDevice + ":" + port + "/api/v2/cmdb/firewall/policy?with_meta=1&datasource=1&vdom=root";
      logger.log(Level.INFO, "Adding Firewall Address. Url Formed => " + addAddressUrl);

      try {
         connection = ADSURLConnection.openADSURLConnection(addAddressUrl, 75000, "POST");
         connection.setDoOutput(true);
         connection.setRequestProperty("Authorization", "Bearer " + restAPIKey);
         JSONObject requestBody = new JSONObject();
         requestBody.put("name", firewallRuleName);
         requestBody.put("srcintf", this.putJSONObjectValueIntoJSONArray("name", srcInterface));
         requestBody.put("dstintf", this.putJSONObjectValueIntoJSONArray("name", destInterface));
         requestBody.put("srcaddr", this.putJSONObjectValueIntoJSONArray("name", sourceName));
         requestBody.put("dstaddr", this.putJSONObjectValueIntoJSONArray("name", destinationName));
         requestBody.put("service", this.putJSONObjectValueIntoJSONArray("name", "ALL"));
         JSONObject qOriginKey = new JSONObject();
         qOriginKey.put("q_origin_key", "always");
         requestBody.put("schedule", qOriginKey);
         requestBody.put("logtraffic", permit);
         requestBody.put("nat", "enable");

         try (OutputStream os = connection.getOutputStream()) {
            byte[] input = requestBody.toString().getBytes("utf-8");
            os.write(input, 0, input.length);
         }

         logger.log(Level.INFO, requestBody.toString());
         return this.handleResponseCode(connection, firewallRuleName, "Firewall Rule");
      } catch (Exception var28) {
         logger.log(Level.INFO, "", (Throwable)var28);
         String message = var28.getMessage();
         if (message == null) {
            message = var28.toString();
         }

         this.addExecutionAudit(3, rb.getString(message));
         return false;
      }
   }

   @Override
   protected void execute(HashMap inputs, Properties status) {
      String firewallDevice = StrUtil.encodeURIComponent((String)inputs.get("deviceIP"));
      String sourceDevice = StrUtil.encodeURIComponent((String)inputs.get("sourceIP"));
      String destinatonDevice = StrUtil.encodeURIComponent((String)inputs.get("destinationIP"));
      String srcInterface = StrUtil.encodeURIComponent((String)inputs.get("sourceInterface"));
      String destInterface = StrUtil.encodeURIComponent((String)inputs.get("destinationInterface"));
      String permit = StrUtil.encodeURIComponent((String)inputs.get("permit"));
      String protocol = StrUtil.encodeURIComponent((String)inputs.get("protocol"));
      String httpsPort = StrUtil.encodeURIComponent((String)inputs.get("port"));
      String firewallType = (String)inputs.get("firewallType");
      Properties credentialDetails = new Properties();
      credentialDetails.setProperty("destinationDevice", firewallDevice);
      credentialDetails.setProperty("credentialType", firewallType);
      logger.log(Level.INFO, "Fortigate RESTAPI Webhook triggered");
      Properties credentials = null;

      try {
         credentials = IMUtil.getCredentials(credentialDetails, false);
      } catch (Exception var23) {
         status.put("status", "false");
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.failed_to_obtain_creds") + " " + var23.getMessage());
         return;
      }

      String userName = credentials.getProperty("USERNAME", "");
      String restAPIKey = credentials.getProperty("PASSWORD", "");
      if (userName.equalsIgnoreCase("") || restAPIKey.equalsIgnoreCase("")) {
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_common_cred"));
         this.addExecutionAudit(2, rb.getString("ads.incident_workflow.could_not_get_cred_try_anyway"));
      } else if (credentials.get("isCommonCred") != null && (Boolean)credentials.get("isCommonCred") && !userName.equalsIgnoreCase("")) {
         this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executing_with_common_cred"));
      }

      if (restAPIKey == "") {
         status.put("status", "false");
         this.addExecutionAudit(
            3,
            rb.getString("ads.incident_workflow.report.Authorization_failed")
               + ":"
               + rb.getString("ads.incident_workflow.statuscode.displaytext.invalidcredentials")
         );
      } else {
         String sourceDeviceName = "";
         String destDeviceName = "";
         String addedTime = String.valueOf(System.currentTimeMillis());
         if (sourceDevice.equalsIgnoreCase("any") && destinatonDevice.equalsIgnoreCase("any")) {
            logger.log(Level.INFO, "Source and Destination Hosts details not available");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.source_dest_empty"));
            status.put("status", "false");
         } else if (!srcInterface.equalsIgnoreCase("-") && !destInterface.equalsIgnoreCase("-")) {
            if (sourceDevice.equalsIgnoreCase("any")) {
               sourceDeviceName = "all";
            } else {
               if (!sourceDevice.contains("/")) {
                  sourceDevice = sourceDevice + "/32";
               }

               sourceDeviceName = "ME_Alert_Source_" + sourceDevice;
               sourceDeviceName = sourceDeviceName.replace(".", "_").replace("/", "_");

               try {
                  if (this.isAddressAlreadyExists(protocol, httpsPort, firewallDevice, restAPIKey, sourceDeviceName)
                     && !this.addAddressToMemberGroup(protocol, httpsPort, firewallDevice, restAPIKey, sourceDevice, sourceDeviceName)) {
                     status.put("status", "false");
                     return;
                  }
               } catch (IOException var22) {
                  logger.log(Level.SEVERE, "Failed to check if source address already exists", (Throwable)var22);
               }
            }

            if (destinatonDevice.equalsIgnoreCase("any")) {
               destDeviceName = "all";
            } else {
               if (!destinatonDevice.contains("/")) {
                  destinatonDevice = destinatonDevice + "/32";
               }

               destDeviceName = "ME_Alert_Destination_" + destinatonDevice;
               destDeviceName = destDeviceName.replace(".", "_").replace("/", "_");

               try {
                  if (this.isAddressAlreadyExists(protocol, httpsPort, firewallDevice, restAPIKey, destDeviceName)
                     && !this.addAddressToMemberGroup(protocol, httpsPort, firewallDevice, restAPIKey, destinatonDevice, destDeviceName)) {
                     status.put("status", "false");
                     return;
                  }
               } catch (IOException var21) {
                  logger.log(Level.SEVERE, "Failed to check if destination address already exists", (Throwable)var21);
               }
            }

            try {
               String firewallRuleName = "ME_Alert_Block_Rule_" + addedTime;
               if (this.isPolicyAlreadyExists(
                  protocol, httpsPort, firewallDevice, restAPIKey, sourceDeviceName, destDeviceName, srcInterface, destInterface, firewallRuleName
               )) {
                  if (this.addFirewallRule(
                     protocol, httpsPort, firewallDevice, restAPIKey, sourceDeviceName, destDeviceName, firewallRuleName, srcInterface, destInterface, permit
                  )) {
                     status.put("status", "true");
                     this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executed") + rb.getString("ads.incident_workflow.access_rule_added"));
                  } else {
                     status.put("status", "false");
                  }
               }
            } catch (IOException var20) {
               logger.log(Level.SEVERE, "Failed to check if policy already exists", (Throwable)var20);
            }
         } else {
            logger.log(Level.INFO, "Source and/or Destination Interface details not available");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.source_dest_interface_empty"));
            status.put("status", "false");
         }
      }
   }

   public boolean isPolicyAlreadyExists(
      String protocol,
      String httpsPort,
      String firewallDevice,
      String restAPIKey,
      String sourceDeviceName,
      String destDeviceName,
      String srcInterface,
      String destInterface,
      String firewallRuleName
   ) throws IOException {
      HttpURLConnection connection = null;
      String addAddressUrl = protocol
         + "://"
         + firewallDevice
         + ":"
         + httpsPort
         + "/api/v2/cmdb/firewall/policy?filter=srcintf=="
         + srcInterface
         + "&filter=dstintf=="
         + destInterface
         + "&filter=srcaddr=="
         + sourceDeviceName
         + "&filter=dstaddr=="
         + destDeviceName
         + "&filter=action==deny";
      logger.log(Level.INFO, "Checking if firewall policy already exists " + addAddressUrl);

      try {
         connection = ADSURLConnection.openADSURLConnection(addAddressUrl, 75000, "GET");
         connection.setDoOutput(true);
         connection.setRequestProperty("Authorization", "Bearer " + restAPIKey);
         return this.handleResponseCodeForDuplicateEntries(connection, firewallRuleName, "Firewall Policy");
      } catch (Exception var14) {
         logger.log(Level.INFO, "", (Throwable)var14);
         String message = var14.getMessage();
         if (message == null) {
            message = var14.toString();
         }

         this.addExecutionAudit(3, rb.getString(message));
         return false;
      }
   }

   public boolean isAddressAlreadyExists(String protocol, String httpsPort, String firewallDevice, String restAPIKey, String address) throws IOException {
      HttpURLConnection connection = null;
      String addAddressUrl = protocol + "://" + firewallDevice + ":" + httpsPort + "/api/v2/cmdb/firewall/address?filter=name==" + address;
      logger.log(Level.INFO, "Checking if address already exists " + addAddressUrl);

      try {
         connection = ADSURLConnection.openADSURLConnection(addAddressUrl, 75000, "GET");
         connection.setDoOutput(true);
         connection.setRequestProperty("Authorization", "Bearer " + restAPIKey);
         return this.handleResponseCodeForDuplicateEntries(connection, address, "address");
      } catch (Exception var10) {
         logger.log(Level.INFO, "", (Throwable)var10);
         String message = var10.getMessage();
         if (message == null) {
            message = var10.toString();
         }

         this.addExecutionAudit(3, rb.getString(message));
         return false;
      }
   }

   private boolean handleResponseCodeForDuplicateEntries(HttpURLConnection connection, String objectName, String objectType) throws IOException {
      Integer responseCode = connection.getResponseCode();
      if (responseCode == 200) {
         BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream()));
         String totalOutput = "";

         String output;
         while ((output = br.readLine()) != null) {
            totalOutput = totalOutput + output;
         }

         logger.log(Level.INFO, "Response received => " + totalOutput);
         JSONObject jsonResponse = new JSONObject(totalOutput);
         String name = jsonResponse.optString("name");
         JSONArray results = jsonResponse.optJSONArray("results");
         if (results == null || results.length() <= 0) {
            return true;
         } else if (name.equalsIgnoreCase("address")) {
            this.addExecutionAudit(3, objectName + " " + objectType + " " + rb.getString("ads.incident_workflow.already_exists"));
            return false;
         } else if (name.equalsIgnoreCase("policy")) {
            this.addExecutionAudit(3, objectType + " " + rb.getString("ads.incident_workflow.policy_already_exists"));
            return false;
         } else {
            return false;
         }
      } else if (responseCode != 500) {
         if (responseCode == 403) {
            this.addExecutionAudit(
               3,
               rb.handleGetObject("ads.incident_workflow.error_code", new String[]{connection.getResponseCode() + " " + connection.getResponseMessage()})
                  + ". "
                  + rb.getString("ads.incident_workflow.user_permission_not_enough")
            );
            return false;
         } else if (responseCode == 401) {
            this.addExecutionAudit(
               3,
               rb.handleGetObject("ads.incident_workflow.error_code", new String[]{connection.getResponseCode() + " " + connection.getResponseMessage()})
                  + ". "
                  + rb.getString("ads.incident_workflow.report.Authorization_failed")
                  + ":"
                  + rb.getString("ads.incident_workflow.statuscode.displaytext.invalidcredentials")
            );
            return false;
         } else if (responseCode == 429) {
            this.addExecutionAudit(
               3,
               rb.handleGetObject("ads.incident_workflow.error_code", new String[]{connection.getResponseCode() + " " + connection.getResponseMessage()})
                  + ". "
                  + rb.getString("ads.incident_workflow.too_many_requests_disable_rule")
            );
            return false;
         } else {
            this.addExecutionAudit(
               3, rb.handleGetObject("ads.incident_workflow.error_code", new String[]{connection.getResponseCode() + " " + connection.getResponseMessage()})
            );
            return false;
         }
      } else {
         if (connection.getErrorStream() != null) {
            BufferedReader br1 = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
            String totalOutput = "";

            String outputx;
            while ((outputx = br1.readLine()) != null) {
               totalOutput = totalOutput + outputx;
            }

            JSONObject jsonResponse = new JSONObject(totalOutput);
            String cli_error = jsonResponse.optString("cli_error");
            logger.log(Level.INFO, "Error Response received => " + totalOutput);
            if (cli_error != null) {
               this.addExecutionAudit(3, cli_error);
               if (cli_error.contains("Return code")) {
                  return false;
               }
            }
         }

         this.addExecutionAudit(
            3,
            rb.handleGetObject("ads.incident_workflow.error_code", new String[]{connection.getResponseCode() + " " + connection.getResponseMessage()})
               + ". "
               + rb.getString("ads.incident_workflow.check_the_details")
         );
         return false;
      }
   }
}
