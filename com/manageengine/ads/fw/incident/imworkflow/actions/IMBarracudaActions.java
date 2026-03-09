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

public class IMBarracudaActions extends IMBlockAction {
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
            this.prerequisiteObject.put("helpUrl", rb.getString("ads.incident_workflow.barracuda_help_url"));
         } catch (Exception var7) {
            logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
         }

         return this.prerequisiteObject;
      } else {
         return null;
      }
   }

   private JSONObject addJSONObject(String key, Object value) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put(key, value);
      return jsonObject;
   }

   private JSONObject addServices(String serviceList) {
      JSONObject serviceJSONObject = new JSONObject();
      JSONObject references = this.addJSONObject("references", serviceList);
      JSONArray entriesArray = new JSONArray();
      entriesArray.put(references);
      JSONObject entriesObject = this.addJSONObject("entries", entriesArray);
      serviceJSONObject.put("explicit", entriesObject);
      return serviceJSONObject;
   }

   private JSONObject addAddressAndInterface(String interfaceName, String ip) {
      JSONObject explicitJSONObject = new JSONObject();
      JSONObject includedJSONObject = new JSONObject();
      JSONArray includedJSONArray = new JSONArray();
      JSONObject entryJSONObject = new JSONObject();
      JSONObject entryObject = new JSONObject();
      if (!interfaceName.equalsIgnoreCase("any")) {
         entryObject.put("interface", interfaceName);
      }

      if (!ip.equalsIgnoreCase("any")) {
         entryObject.put("ip", ip);
      }

      entryJSONObject.put("entry", entryObject);
      includedJSONArray.put(entryJSONObject);
      includedJSONObject.put("included", includedJSONArray);
      includedJSONObject.put("type", "generic");
      explicitJSONObject.put("explicit", includedJSONObject);
      return explicitJSONObject;
   }

   private boolean handleResponseCode(HttpURLConnection connection, String accessRuleName, String accessRuleType) throws IOException {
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
            rb.handleGetObject("ads.incident_workflow." + accessRuleType + "_access_rule_added", new String[]{accessRuleName})
               + rb.handleGetObject("ads.incident_workflow.response_code", new String[]{jsonResponse.optString("code", "")})
               + " "
               + rb.handleGetObject("ads.incident_workflow.response_message", new String[]{jsonResponse.optString("message", "")})
         );
         return true;
      } else if (responseCode == 204) {
         logger.log(Level.INFO, "204 Response received => Empty Response");
         this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow." + accessRuleType + "_access_rule_added", new String[]{accessRuleName}));
         return true;
      } else if (responseCode == 409) {
         logger.log(Level.INFO, "409 Duplicate Rule Name. Cannot add rule: " + accessRuleName);
         this.addExecutionAudit(3, rb.handleGetObject("ads.incident_workflow.access_rule_already_present") + accessRuleName);
         return false;
      } else if (responseCode != 500) {
         if (responseCode == 401) {
            this.addExecutionAudit(
               3,
               rb.handleGetObject("ads.incident_workflow.error_code", new String[]{connection.getResponseCode() + " " + connection.getResponseMessage()})
                  + ". "
                  + rb.getString("ela.report.Authorization_failed")
                  + ":"
                  + rb.getString("ela.statuscode.displaytext.invalidcredentials")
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
            String output = "";

            while ((output = br1.readLine()) != null) {
               totalOutput = totalOutput + output;
            }

            JSONObject jsonObject1 = new JSONObject(totalOutput);
            this.addExecutionAudit(
               3,
               rb.handleGetObject("ads.incident_workflow.unknown_error", new String[]{jsonObject1.get("code").toString(), jsonObject1.optString("message", "")})
            );
         }

         return false;
      }
   }

   private boolean addFirewallAddress(
      String protocol,
      String httpsPort,
      String firewallDevice,
      String sourceDevice,
      String srcInterface,
      String destinatonDevice,
      String destInterface,
      String accessRuleName,
      String permit,
      String accessRuleType,
      String restAccessToken
   ) {
      StringBuilder addAddressUrl = new StringBuilder();
      addAddressUrl.append(protocol + "://" + firewallDevice + ":" + httpsPort);
      if (accessRuleType.equalsIgnoreCase("inbound")) {
         addAddressUrl.append("/rest/config/v1/box/firewall/rules?emergencyOverride=true&envelope=false");
      } else {
         addAddressUrl.append("/rest/config/v1/box/firewall/rules/lists/Outbound?emergencyOverride=true&envelope=false");
      }

      HttpURLConnection connection = null;
      logger.log(Level.INFO, "Adding " + accessRuleType + "Firewall Address. Url Formed => " + addAddressUrl);

      try {
         connection = ADSURLConnection.openADSURLConnection(addAddressUrl.toString(), 75000, "POST");
         connection.setDoOutput(true);
         connection.setRequestProperty("X-API-Token", restAccessToken);
         connection.setRequestProperty("Content-Type", "application/json");
         JSONObject requestBody = new JSONObject();
         JSONObject actionType = this.addJSONObject("type", permit);
         requestBody.put("name", accessRuleName);
         requestBody.put("action", actionType);
         requestBody.put("deactivated", false);
         JSONObject sourceEntryObject = this.addAddressAndInterface(srcInterface, sourceDevice);
         requestBody.put("source", sourceEntryObject);
         JSONObject destEntryObject = this.addAddressAndInterface(destInterface, destinatonDevice);
         requestBody.put("destination", destEntryObject);
         requestBody.put("dynamic", false);
         requestBody.put("ipVersion", "IPv4");
         JSONObject position = this.addJSONObject("placement", "top");
         requestBody.put("position", position);
         JSONObject serviceObject = this.addServices("Any");
         requestBody.put("service", serviceObject);
         logger.log(Level.INFO, "URL Formed: " + addAddressUrl + "=> Request Body: " + requestBody.toString());

         try (OutputStream os = connection.getOutputStream()) {
            byte[] input = requestBody.toString().getBytes("utf-8");
            os.write(input, 0, input.length);
         }

         return this.handleResponseCode(connection, accessRuleName, accessRuleType);
      } catch (Exception var33) {
         logger.log(Level.INFO, "", (Throwable)var33);
         String message = var33.getMessage();
         if (message == null) {
            message = var33.toString();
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
      String accessRuleType = StrUtil.encodeURIComponent((String)inputs.get("type"));
      Properties credentialDetails = new Properties();
      credentialDetails.setProperty("destinationDevice", firewallDevice);
      credentialDetails.setProperty("credentialType", firewallType);
      Properties credentials = null;

      try {
         credentials = IMUtil.getCredentials(credentialDetails, false);
      } catch (Exception var19) {
         status.put("status", "false");
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.failed_to_obtain_creds") + " " + var19.getMessage());
         return;
      }

      String userName = credentials.getProperty("USERNAME", "");
      String restAccessToken = credentials.getProperty("PASSWORD", "");
      if (userName.equalsIgnoreCase("") || restAccessToken.equalsIgnoreCase("")) {
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_common_cred"));
         this.addExecutionAudit(2, rb.getString("ads.incident_workflow.could_not_get_cred_try_anyway"));
      } else if (credentials.get("isCommonCred") != null && (Boolean)credentials.get("isCommonCred") && !userName.equalsIgnoreCase("")) {
         this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executing_with_common_cred"));
      }

      if (sourceDevice.equalsIgnoreCase("any") && destinatonDevice.equalsIgnoreCase("any")) {
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.source_dest_empty"));
         logger.log(Level.INFO, "Source and Destination Hosts details not available");
         status.put("status", "false");
      } else if (sourceDevice.equalsIgnoreCase("any") && srcInterface.equalsIgnoreCase("any")) {
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.source_src_interface_empty"));
         logger.log(Level.INFO, "Source IP and Source Interface details not available");
         status.put("status", "false");
      } else if (destinatonDevice.equalsIgnoreCase("any") && destInterface.equalsIgnoreCase("any")) {
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.destination_dest_interface_empty"));
         logger.log(Level.INFO, "Destination IP and Destination Interface details not available");
         status.put("status", "false");
      } else {
         String addedTime = String.valueOf(System.currentTimeMillis());
         String accessRuleName = "MEAccessRule" + addedTime;
         if (this.addFirewallAddress(
            protocol,
            httpsPort,
            firewallDevice,
            sourceDevice,
            srcInterface,
            destinatonDevice,
            destInterface,
            accessRuleName,
            permit,
            accessRuleType,
            restAccessToken
         )) {
            status.put("status", "true");
            this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executed") + " " + rb.getString("ads.incident_workflow.access_rule_added"));
         } else {
            status.put("status", "false");
         }
      }
   }
}
