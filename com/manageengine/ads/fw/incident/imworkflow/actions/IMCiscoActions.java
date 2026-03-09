package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import sun.misc.BASE64Encoder;

public class IMCiscoActions extends IMBlockAction {
   String firewallType = "";

   @Override
   public JSONObject checkPrerequisites(JSONObject blockJson) {
      try {
         JSONArray inputDetails = blockJson.getJSONArray("inputDetails");

         for (int i = 0; i < inputDetails.length(); i++) {
            JSONObject attributeDetails = inputDetails.getJSONObject(i);
            if (attributeDetails != null) {
               String attribName = attributeDetails.optString("ATTRIB_NAME", "");
               if (attribName.equalsIgnoreCase("firewallType")) {
                  this.firewallType = attributeDetails.optString("VALUE", "");
               }
            }
         }
      } catch (JSONException var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }

      boolean notificationNeeded = IMUtil.checkCredentials(this.firewallType);
      if (notificationNeeded) {
         this.prerequisiteObject = new JSONObject();

         try {
            rb = I18N.getInstance().getBundle();
            this.prerequisiteObject.put("prerequisiteText", rb.getString("ads.incident_workflow.ciscoPrerequisiteText"));
            this.prerequisiteObject.put("helpUrl", rb.getString("ads.incident_workflow.cisco_help_url"));
         } catch (Exception var6) {
            logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
         }

         return this.prerequisiteObject;
      } else {
         return null;
      }
   }

   @Override
   protected void execute(HashMap inputs, Properties status) {
      HttpURLConnection conn = null;

      try {
         String firewallDevice = StrUtil.encodeURIComponent((String)inputs.get("deviceIP"));
         String sourceDevice = StrUtil.encodeURIComponent((String)inputs.get("sourceIP"));
         String destinatonDevice = StrUtil.encodeURIComponent((String)inputs.get("destinationIP"));
         String service = StrUtil.encodeURIComponent((String)inputs.get("service"));
         String interfaceUsed = StrUtil.encodeURIComponent((String)inputs.get("interface"));
         boolean permit = Boolean.valueOf(StrUtil.encodeURIComponent((String)inputs.get("permit")));
         String accessRule = StrUtil.encodeURIComponent((String)inputs.get("accessRule"));
         String httpsPort = StrUtil.encodeURIComponent((String)inputs.get("httpsPort"));
         String hostOs = (String)inputs.get("firewallType");
         Properties credentialDetails = new Properties();
         credentialDetails.setProperty("destinationDevice", firewallDevice);
         credentialDetails.setProperty("credentialType", hostOs);
         Properties credentials = IMUtil.getCredentials(credentialDetails, false);
         String username = credentials.getProperty("USERNAME", "");
         String password = credentials.getProperty("PASSWORD", "");
         if (username == "" || password == "") {
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_common_cred"));
            this.addExecutionAudit(2, rb.getString("ads.incident_workflow.could_not_get_cred_try_anyway"));
         } else if (credentials.get("isCommonCred") != null && (Boolean)credentials.get("isCommonCred") && !username.equalsIgnoreCase("")) {
            this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executing_with_common_cred"));
         }

         String url = "";
         if (interfaceUsed.equalsIgnoreCase("-")) {
            url = "https://" + firewallDevice + ":" + httpsPort + "/api/access/global/rules";
         } else {
            url = "https://"
               + firewallDevice
               + ":"
               + httpsPort
               + "/api/access/"
               + (accessRule.equalsIgnoreCase("inbound") ? "in/" : "out/")
               + interfaceUsed
               + "/rules";
         }

         conn = ADSURLConnection.openADSURLConnection(url, 75000, "POST");
         conn.setRequestProperty("Content-Type", "application/json");
         conn.setDoOutput(true);
         conn.setRequestProperty("Accept", "application/json");
         String authString = username + ":" + password;
         String authStringEnc = new BASE64Encoder().encode(authString.getBytes());
         conn.setRequestProperty("Authorization", "Basic " + authStringEnc);
         JSONObject requestBody = new JSONObject();
         if (sourceDevice.equalsIgnoreCase("-")) {
            requestBody.put("sourceAddress", getRESTApiObject("AnyIPAddress", sourceDevice));
         } else if (!sourceDevice.contains("/") && !sourceDevice.contains("\\")) {
            requestBody.put("sourceAddress", getRESTApiObject("IPv4Address", sourceDevice));
         } else {
            requestBody.put("sourceAddress", getRESTApiObject("IPv4Network", sourceDevice));
         }

         if (destinatonDevice.equalsIgnoreCase("any") || destinatonDevice.equalsIgnoreCase("-")) {
            destinatonDevice = "-";
            requestBody.put("destinationAddress", getRESTApiObject("AnyIPAddress", destinatonDevice));
         } else if (!destinatonDevice.contains("/") && !destinatonDevice.contains("\\")) {
            requestBody.put("destinationAddress", getRESTApiObject("IPv4Address", destinatonDevice));
         } else {
            requestBody.put("destinationAddress", getRESTApiObject("IPv4Network", destinatonDevice));
         }

         requestBody.put("sourceService", getRESTApiObject("NetworkProtocol", service));
         requestBody.put("destinationService", getRESTApiObject("NetworkProtocol", service));
         requestBody.put("permit", permit);
         requestBody.put("active", true);
         requestBody.put("position", 1);

         try (OutputStream os = conn.getOutputStream()) {
            byte[] input = requestBody.toString().getBytes("utf-8");
            os.write(input, 0, input.length);
         }

         if (conn.getResponseCode() != 400) {
            if (conn.getResponseCode() == 503) {
               status.put("status", "false");
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.rest_api_agent_not_installed"));
               return;
            }

            if (conn.getResponseCode() == 401) {
               status.put("status", "false");
               this.addExecutionAudit(3, rb.getString("ela.report.Authentication_Failure"));
               return;
            }

            if (conn.getResponseCode() == 500) {
               status.put("status", "false");
               this.addExecutionAudit(
                  3,
                  rb.handleGetObject("ads.incident_workflow.error_code", new String[]{conn.getResponseCode() + " " + conn.getResponseMessage()})
                     + ". "
                     + rb.getString("ads.incident_workflow.check_the_details")
               );
               return;
            }

            if (conn.getResponseCode() != 200 && conn.getResponseCode() != 201 && conn.getResponseCode() != 202) {
               throw new RuntimeException("Failed : HTTP error code : " + conn.getResponseCode() + " " + conn.getResponseMessage());
            }

            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            String totalOutput = "";

            String output;
            while ((output = br.readLine()) != null) {
               totalOutput = totalOutput + output;
            }

            status.put("status", "true");
            this.addExecutionAudit(
               2, rb.getString("ads.incident_workflow.executed") + " " + totalOutput + " " + rb.getString("ads.incident_workflow.access_rule_added")
            );
            return;
         }

         if (conn.getErrorStream() != null) {
            BufferedReader br1 = new BufferedReader(new InputStreamReader(conn.getErrorStream()));
            String jsonObject = br1.readLine();
            JSONObject jsonObject1 = new JSONObject(jsonObject);
            JSONObject messages = ((JSONArray)jsonObject1.get("messages")).getJSONObject(0);
            if (messages.optString("code", "No Code").equalsIgnoreCase("duplicate")) {
               status.put("status", "true");
               this.addExecutionAudit(2, rb.getString(rb.getString("ads.incident_workflow.access_rule_already_present")));
            } else {
               status.put("status", "false");
               this.addExecutionAudit(
                  3,
                  rb.getString("ads.incident_workflow.failed")
                     + " : Level->"
                     + messages.optString("level", "No Level")
                     + " code: "
                     + messages.optString("code", "No Code")
                     + " detials: "
                     + messages.optString("details", "No details")
               );
            }
         } else {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ListRemote.Failed"));
         }
      } catch (Exception var42) {
         status.put("status", "false");
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.failed") + " " + var42.getMessage());
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.check_the_details"));
         return;
      } finally {
         if (conn != null) {
            conn.disconnect();
         }
      }
   }

   private static JSONObject getRESTApiObject(String key, String value) throws JSONException {
      return new JSONObject("{\"kind\":\"" + key + "\",\"value\":\"" + value + "\"}");
   }
}
