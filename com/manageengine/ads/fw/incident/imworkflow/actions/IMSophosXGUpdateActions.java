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
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.ParserConfigurationException;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public class IMSophosXGUpdateActions extends IMBlockAction {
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

   private Map<String, String[]> getFirewallDetails(
      String protocol, String port, String firewallDevice, String name, String password, String firewallRuleName, boolean isEncoded
   ) {
      HttpURLConnection connection = null;
      Map<String, String[]> networkArrays = new HashMap<>();

      try {
         String url = protocol + "://" + firewallDevice + ":" + port + "/webconsole/APIController";
         StringBuilder requestBody = new StringBuilder();
         requestBody.append("<Request>");
         requestBody.append("<Get><FirewallRule><Filter><key name=\"Name\" criteria=\"like\">")
            .append(firewallRuleName)
            .append("</key></Filter></FirewallRule></Get>");
         requestBody.append("<Login><Username>").append(name).append("</Username>");
         if (isEncoded) {
            requestBody.append("<Password passwordform=\"encrypt\">").append(password).append("</Password>");
         } else {
            requestBody.append("<Password>").append(password).append("</Password>");
         }

         requestBody.append("</Login></Request>");
         String safeRequestBody = requestBody.toString().replaceAll("(?i)<Password[^>]*>.*?</Password>", "<Password>****</Password>");
         logger.log(Level.INFO, "Getting Firewall Details. URL: " + url + " | Request Body: " + safeRequestBody);
         connection = ADSURLConnection.openADSURLConnection(url, 75000, "POST");
         connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=---Boundary");
         connection.setDoOutput(true);
         String boundary = "---Boundary";
         String formData = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"reqxml\"\r\n\r\n" + requestBody + "\r\n--" + boundary + "--";

         try (OutputStream os = connection.getOutputStream()) {
            os.write(formData.getBytes("UTF-8"));
         }

         Integer responseCode = connection.getResponseCode();
         if (responseCode == 200) {
            Object sourceNetworkElement;
            try (BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream()))) {
               StringBuilder totalOutput = new StringBuilder();

               String output;
               while ((output = br.readLine()) != null) {
                  totalOutput.append(output);
               }

               logger.log(Level.INFO, "Response received => " + totalOutput);
               DocumentBuilder builder = CommonUtil.getSecurityDocumentBuilder();
               Document doc = builder.parse(new InputSource(new StringReader(totalOutput.toString())));
               Element element = doc.getDocumentElement();
               var loginElement = (Element & Element)element.getElementsByTagName("Login").item(0);
               if (loginElement == null) {
                  this.addExecutionAudit(
                     3,
                     rb.handleGetObject("ads.incident_workflow.failed")
                        + "."
                        + rb.handleGetObject("ads.incident_workflow.response", new String[]{element.getTextContent().trim()})
                  );
                  networkArrays.put("false", new String[]{"Login failed"});
                  return networkArrays;
               }

               String authResponse = loginElement.getTextContent().trim();
               if (!authResponse.equalsIgnoreCase("Authentication Successful")) {
                  this.addExecutionAudit(3, authResponse);
                  networkArrays.put("false", new String[]{"Authentication failed"});
                  return networkArrays;
               }

               Element firewallRule = (Element)element.getElementsByTagName("FirewallRule").item(0);
               String statusText = firewallRule.getElementsByTagName("Status").item(0).getTextContent().trim();
               if (!statusText.equalsIgnoreCase("No. of records Zero.")) {
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.rule_found") + " " + firewallRuleName);
                  Element sourceNetworkElementx = (Element)firewallRule.getElementsByTagName("SourceNetworks").item(0);
                  Element destinationNetworkElement = (Element)firewallRule.getElementsByTagName("DestinationNetworks").item(0);
                  networkArrays.put("sourceNetworkArray", this.extractNetworks(sourceNetworkElementx));
                  networkArrays.put("destinationNetworkArray", this.extractNetworks(destinationNetworkElement));
                  return networkArrays;
               }

               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.rule_not_found") + " " + firewallRuleName);
               networkArrays.put("false", new String[]{"No rule Found"});
               sourceNetworkElement = networkArrays;
            }

            return (Map<String, String[]>)sourceNetworkElement;
         } else {
            if (connection.getErrorStream() == null) {
               this.addExecutionAudit(
                  3,
                  rb.handleGetObject("ads.incident_workflow.error_code", new String[]{connection.getResponseCode() + " " + connection.getResponseMessage()})
                     + ". "
                     + rb.getString("ads.incident_workflow.check_the_details")
               );
               networkArrays.put("false", new String[]{"Error Response"});
               return networkArrays;
            }

            try (BufferedReader br1 = new BufferedReader(new InputStreamReader(connection.getErrorStream()))) {
               String jsonObject = br1.readLine();
               JSONObject jsonObject1 = new JSONObject(jsonObject);
               this.addExecutionAudit(3, jsonObject1.toString());
               networkArrays.put("false", new String[]{"Error Response"});
            }
         }
      } catch (Exception var84) {
         String errorMessage = "Error occurred: " + var84.getMessage();
         this.addExecutionAudit(3, errorMessage);
         networkArrays.put("false", new String[]{errorMessage});
      }

      return networkArrays;
   }

   private String[] extractNetworks(Element networkElement) {
      if (networkElement == null) {
         return new String[]{"Any"};
      } else {
         NodeList networkList = networkElement.getElementsByTagName("Network");
         String[] networkArray = new String[networkList.getLength()];

         for (int i = 0; i < networkList.getLength(); i++) {
            networkArray[i] = networkList.item(i).getTextContent().trim();
         }

         return networkArray;
      }
   }

   private boolean containsAny(String[] array) {
      for (String value : array) {
         if (value.equalsIgnoreCase("Any")) {
            return true;
         }
      }

      return false;
   }

   private boolean updateFirewallAccessRule(
      String protocol,
      String port,
      String firewallDevice,
      String sourceDeviceName,
      String destinationDeviceName,
      String userName,
      String password,
      boolean isEncrypted,
      String firewallRuleName,
      String action,
      String[] sourceNetworkArray,
      String[] destinationNetworkArray
   ) {
      StringBuilder requestBody = new StringBuilder();
      requestBody.append("<Request>");
      requestBody.append("<Set operation=\"update\">");
      requestBody.append("<FirewallRule>");
      requestBody.append("<Name>").append(firewallRuleName).append("</Name>");
      requestBody.append("<IPFamily>IPv4</IPFamily><Status>Enable</Status><Position>Top</Position>");
      requestBody.append("<PolicyType>Network</PolicyType>");
      requestBody.append("<NetworkPolicy><Action>").append(action).append("</Action>");
      requestBody.append("<LogTraffic>Disable</LogTraffic><SkipLocalDestined>Disable</SkipLocalDestined>");
      if (!sourceDeviceName.equalsIgnoreCase("any")) {
         requestBody.append("<SourceNetworks>");

         for (String sourceDevice : sourceNetworkArray) {
            requestBody.append("<Network>").append(sourceDevice).append("</Network>");
         }

         requestBody.append("<Network>").append(sourceDeviceName).append("</Network>");
         requestBody.append("</SourceNetworks>");
      }

      if (!destinationDeviceName.equalsIgnoreCase("any")) {
         requestBody.append("<DestinationNetworks>");

         for (String destinationDevice : destinationNetworkArray) {
            requestBody.append("<Network>").append(destinationDevice).append("</Network>");
         }

         requestBody.append("<Network>").append(destinationDeviceName).append("</Network>");
         requestBody.append("</DestinationNetworks>");
      }

      requestBody.append("</NetworkPolicy></FirewallRule></Set>");
      requestBody.append("<Login><Username>").append(userName).append("</Username>");
      if (isEncrypted) {
         requestBody.append("<Password passwordform=\"encrypt\">").append(password).append("</Password>");
      } else {
         requestBody.append("<Password>").append(password).append("</Password>");
      }

      requestBody.append("</Login></Request>");
      String url = protocol + "://" + firewallDevice + ":" + port + "/webconsole/APIController";
      String safeRequestBody = requestBody.toString().replaceAll("(?i)<Password[^>]*>.*?</Password>", "<Password>****</Password>");
      logger.log(Level.INFO, "Updating Firewall Access Rule. URL: " + url + " | Request Body: " + safeRequestBody);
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

         return this.handleResponseCode(connection, "FirewallRule", firewallRuleName);
      } catch (Exception var32) {
         logger.log(Level.SEVERE, "Error while updating firewall rule", (Throwable)var32);
         String message = var32.getMessage() != null ? var32.getMessage() : var32.toString();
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
      String firewallRuleName = StrUtil.encodeURIComponent((String)inputs.get("ruleName"));
      Properties credentialDetails = new Properties();
      credentialDetails.setProperty("destinationDevice", firewallDevice);
      credentialDetails.setProperty("credentialType", firewallType);
      Properties credentials = null;

      try {
         credentials = IMUtil.getCredentials(credentialDetails, false);
      } catch (Exception var22) {
         status.put("status", "false");
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.failed_to_obtain_creds") + " " + var22.getMessage());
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

      Map<String, String[]> networkArrays = this.getFirewallDetails(protocol, Port, firewallDevice, userName, password, firewallRuleName, isEncrypted);
      if (networkArrays.containsKey("false")) {
         status.put("status", "false");
      } else {
         String[] sourceNetworkArray = networkArrays.get("sourceNetworkArray");
         String[] destinationNetworkArray = networkArrays.get("destinationNetworkArray");
         if (this.containsAny(sourceNetworkArray) && this.containsAny(destinationNetworkArray)) {
            this.addExecutionAudit(3, "Firewall could not be upated, Please check the existing source and destination networks.");
            status.put("status", "false");
         } else {
            if (this.containsAny(sourceNetworkArray)) {
               sourceDevice = "Any";
            }

            if (this.containsAny(destinationNetworkArray)) {
               destinatonDevice = "Any";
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

               if (this.updateFirewallAccessRule(
                  protocol,
                  Port,
                  firewallDevice,
                  sourceDeviceName,
                  destDeviceName,
                  userName,
                  password,
                  isEncrypted,
                  firewallRuleName,
                  permit,
                  sourceNetworkArray,
                  destinationNetworkArray
               )) {
                  status.put("status", "true");
               } else {
                  status.put("status", "false");
               }
            }
         }
      }
   }
}
