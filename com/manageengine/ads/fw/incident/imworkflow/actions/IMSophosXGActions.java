package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.ParserConfigurationException;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public class IMSophosXGActions extends IMBlockAction {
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
            this.prerequisiteObject.put("helpUrl", rb.getString("ads.incident_workflow.sophosXG_help_url"));
         } catch (Exception var7) {
            logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
         }

         return this.prerequisiteObject;
      } else {
         return null;
      }
   }

   private boolean handleResponseCode(HttpURLConnection connection, String address_object, String objectName) throws IOException, ParserConfigurationException, SAXException {
      Integer responseCode = connection.getResponseCode();
      if (responseCode != 200) {
         if (connection.getErrorStream() != null) {
            BufferedReader br1 = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
            String jsonObject = br1.readLine();
            JSONObject jsonObject1 = new JSONObject(jsonObject);
            this.addExecutionAudit(3, jsonObject1.toString());
         }

         this.addExecutionAudit(
            3,
            rb.handleGetObject("ads.incident_workflow.error_code", new String[]{connection.getResponseCode() + " " + connection.getResponseMessage()})
               + ". "
               + rb.getString("ads.incident_workflow.check_the_details")
         );
         return false;
      } else {
         BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream()));
         String totalOutput = "";

         String output;
         while ((output = br.readLine()) != null) {
            totalOutput = totalOutput + output;
         }

         logger.log(Level.INFO, "Response received => " + totalOutput);
         DocumentBuilder builder = CommonUtil.getSecurityDocumentBuilder();
         Document doc = builder.parse(new InputSource(new StringReader(totalOutput)));
         Element element = doc.getDocumentElement();
         var loginElement = (Element & Element)element.getElementsByTagName("Login").item(0);
         if (loginElement == null) {
            this.addExecutionAudit(
               3,
               rb.handleGetObject("ads.incident_workflow.failed")
                  + "."
                  + rb.handleGetObject("ads.incident_workflow.response", new String[]{element.getTextContent().trim()})
            );
            return false;
         } else {
            String authResponse = loginElement.getTextContent().trim();
            if (authResponse.equalsIgnoreCase("Authentication Successful")) {
               Element ipHost = (Element)element.getElementsByTagName(address_object).item(0);
               Element status = (Element)ipHost.getElementsByTagName("Status").item(0);
               String statusCode = status.getAttribute("code");
               String statusText = ipHost.getElementsByTagName("Status").item(0).getTextContent().trim();
               if (statusCode.equalsIgnoreCase("200")) {
                  this.addExecutionAudit(
                     2, rb.handleGetObject("ads.incident_workflow." + address_object.toLowerCase() + "_added_status", new String[]{objectName, statusText})
                  );
                  return true;
               } else {
                  this.addExecutionAudit(3, rb.handleGetObject("ads.incident_workflow.object_add_failed", new String[]{statusCode, statusText, objectName}));
                  return false;
               }
            } else {
               this.addExecutionAudit(3, authResponse);
               return false;
            }
         }
      }
   }

   private boolean addFirewallAccessRule(
      String protocol,
      String port,
      String firewallDevice,
      String sourceDeviceName,
      String destinationDeviceName,
      String userName,
      String password,
      boolean isEncrypted,
      String firewallRuleName,
      String action
   ) {
      StringBuilder requestBody = new StringBuilder();
      requestBody.append("<Request>");
      requestBody.append("<Set><FirewallRule><Name>")
         .append(firewallRuleName)
         .append("</Name><IPFamily>IPv4</IPFamily><Status>Enable</Status><Position>Top</Position>");
      requestBody.append("<PolicyType>Network</PolicyType><NetworkPolicy><Action>")
         .append(action)
         .append("</Action><LogTraffic>Disable</LogTraffic><SkipLocalDestined>Disable</SkipLocalDestined>");
      if (!sourceDeviceName.equalsIgnoreCase("any")) {
         requestBody.append("<SourceNetworks><Network>").append(sourceDeviceName).append("</Network></SourceNetworks>");
      }

      if (!destinationDeviceName.equalsIgnoreCase("any")) {
         requestBody.append("<DestinationNetworks><Network>").append(destinationDeviceName).append("</Network></DestinationNetworks>");
      }

      requestBody.append("</NetworkPolicy></FirewallRule></Set>");
      requestBody.append("<Login><Username>").append(userName).append("</Username>");
      if (isEncrypted) {
         requestBody.append("<Password passwordform=\"encrypt\">").append(password).append("</Password>");
      } else {
         requestBody.append("<Password>").append(password).append("</Password>");
      }

      requestBody.append("</Login></Request>");
      HttpURLConnection connection = null;

      try {
         String url = protocol + "://" + firewallDevice + ":" + port + "/webconsole/APIController";
         connection = ADSURLConnection.openADSURLConnection(url, 75000, "POST");
         connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=---Boundary");
         connection.setDoOutput(true);
         String boundary = "---Boundary";
         String formData = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"reqxml\"\r\n\r\n" + requestBody + "\r\n--" + boundary + "--";

         try (OutputStream os = connection.getOutputStream()) {
            os.write(formData.getBytes("UTF-8"));
         }

         String safeRequestBody = requestBody.toString().replaceAll("(?i)<Password[^>]*>.*?</Password>", "<Password>****</Password>");
         logger.log(Level.INFO, "Adding Firewall Rule. URL: " + url + " | Request Body: " + safeRequestBody);
         return this.handleResponseCode(connection, "FirewallRule", firewallRuleName);
      } catch (Exception var29) {
         logger.log(Level.INFO, "Exception while adding firewall rule", (Throwable)var29);
         String message = var29.getMessage() == null ? var29.toString() : var29.getMessage();
         this.addExecutionAudit(3, rb.getString(message));
         return false;
      }
   }

   private boolean addAddressToIPHostGroup(
      String protocol, String port, String firewallDevice, String deviceIp, String userName, String password, boolean isEncoded, String addressObjectName
   ) {
      StringBuilder requestBody = new StringBuilder();
      requestBody.append("<Request>");
      requestBody.append("<Set>");
      requestBody.append("<IPHost>");
      requestBody.append("<Name>").append(addressObjectName).append("</Name>");
      requestBody.append("<IPFamily>IPv4</IPFamily>");
      requestBody.append("<HostType>IP</HostType>");
      requestBody.append("<IPAddress>").append(deviceIp).append("</IPAddress>");
      requestBody.append("</IPHost></Set>");
      requestBody.append("<Login><Username>").append(userName).append("</Username>");
      if (isEncoded) {
         requestBody.append("<Password passwordform=\"encrypt\">").append(password).append("</Password>");
      } else {
         requestBody.append("<Password>").append(password).append("</Password>");
      }

      requestBody.append("</Login></Request>");
      String url = protocol + "://" + firewallDevice + ":" + port + "/webconsole/APIController";
      String safeRequestBody = requestBody.toString().replaceAll("(?i)<Password[^>]*>.*?</Password>", "<Password>****</Password>");
      logger.log(Level.INFO, "Adding Address to IP Host Group. URL: " + url + " | Request Body: " + safeRequestBody);
      HttpURLConnection connection = null;

      try {
         connection = ADSURLConnection.openADSURLConnection(url, 75000, "POST");
         connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=---Boundary");
         connection.setDoOutput(true);
         String boundary = "---Boundary";
         String formData = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"reqxml\"\r\n\r\n" + requestBody + "\r\n--" + boundary + "--";

         try (OutputStream os = connection.getOutputStream()) {
            os.write(formData.getBytes("UTF-8"));
         }

         return this.handleResponseCode(connection, "IPHost", addressObjectName);
      } catch (Exception var28) {
         logger.log(Level.SEVERE, "Error while adding address to IP host group", (Throwable)var28);
         String message = var28.getMessage() != null ? var28.getMessage() : var28.toString();
         this.addExecutionAudit(3, rb.getString(message));
         return false;
      }
   }

   @Override
   protected void execute(HashMap inputs, Properties status) {
      String firewallDevice = StrUtil.encodeURIComponent((String)inputs.get("deviceIP"));
      String sourceDevice = StrUtil.encodeURIComponent((String)inputs.get("sourceIP"));
      String destinatonDevice = StrUtil.encodeURIComponent((String)inputs.get("destinationIP"));
      String protocol = StrUtil.encodeURIComponent((String)inputs.get("protocol"));
      String Port = StrUtil.encodeURIComponent((String)inputs.get("port"));
      String permit = StrUtil.encodeURIComponent((String)inputs.get("permit"));
      Boolean isEncrypted = Boolean.valueOf(StrUtil.encodeURIComponent((String)inputs.get("isPWEncrypted")));
      String firewallType = (String)inputs.get("firewallType");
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
      String password = credentials.getProperty("PASSWORD", "");
      if (userName.equalsIgnoreCase("") || password.equalsIgnoreCase("")) {
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_common_cred"));
         this.addExecutionAudit(2, rb.getString("ads.incident_workflow.could_not_get_cred_try_anyway"));
      } else if (credentials.get("isCommonCred") != null && (Boolean)credentials.get("isCommonCred") && !userName.equalsIgnoreCase("")) {
         this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executing_with_common_cred"));
      }

      if (sourceDevice.equalsIgnoreCase("any") && destinatonDevice.equalsIgnoreCase("any")) {
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.source_dest_empty"));
         logger.log(Level.INFO, "Source and Destination Hosts details not available");
         status.put("status", "false");
      } else {
         String sourceDeviceName = "any";
         String destDeviceName = "any";
         String addedTime = String.valueOf(System.currentTimeMillis());
         if (!sourceDevice.equalsIgnoreCase("any")) {
            sourceDeviceName = "ME_Alert_Source_" + addedTime;
            if (!this.addAddressToIPHostGroup(protocol, Port, firewallDevice, sourceDevice, userName, password, isEncrypted, sourceDeviceName)) {
               status.put("status", "false");
               return;
            }
         }

         if (!destinatonDevice.equalsIgnoreCase("any")) {
            destDeviceName = "ME_Alert_Destination_" + addedTime;
            if (!this.addAddressToIPHostGroup(protocol, Port, firewallDevice, destinatonDevice, userName, password, isEncrypted, destDeviceName)) {
               status.put("status", "false");
               return;
            }
         }

         String firewallRuleName = "ME_Alert_Access_Rule_" + addedTime;
         if (this.addFirewallAccessRule(
            protocol, Port, firewallDevice, sourceDeviceName, destDeviceName, userName, password, isEncrypted, firewallRuleName, permit
         )) {
            status.put("status", "true");
         } else {
            status.put("status", "false");
         }
      }
   }
}
