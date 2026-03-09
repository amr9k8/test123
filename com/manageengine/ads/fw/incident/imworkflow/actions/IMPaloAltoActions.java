package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.adventnet.iam.security.SecurityUtil;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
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
import sun.misc.BASE64Encoder;

public class IMPaloAltoActions extends IMBlockAction {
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
            this.prerequisiteObject.put("helpUrl", rb.getString("ads.incident_workflow.paloAlto_help_url"));
         } catch (Exception var7) {
            logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
         }

         return this.prerequisiteObject;
      } else {
         return null;
      }
   }

   private boolean handleResponseCode(HttpURLConnection connection, String objectName, String address_object) throws IOException, ParserConfigurationException, SAXException {
      Integer responseCode = connection.getResponseCode();
      if (responseCode != 200) {
         if (connection.getErrorStream() != null && responseCode != 406) {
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
         DocumentBuilder builder = SecurityUtil.getDocumentBuilder();
         Document doc = builder.parse(new InputSource(new StringReader(totalOutput)));
         Element element = (Element)doc.getElementsByTagName("response").item(0);
         String status = element.getAttribute("status");
         String code = element.getAttribute("code");
         if (code.equalsIgnoreCase("14")) {
            String message = element.getElementsByTagName("msg").item(0).getTextContent();
            this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.commit_message", new String[]{status, message}));
            return true;
         } else if (code.equalsIgnoreCase("19") || code.equalsIgnoreCase("20")) {
            String message = element.getElementsByTagName("msg").item(0).getTextContent();
            if (objectName != null) {
               this.addExecutionAudit(
                  2, rb.handleGetObject("ads.incident_workflow.object_added_successfull", new String[]{address_object, objectName, status, message})
               );
            } else {
               this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.commit_message", new String[]{status, message}));
            }

            return true;
         } else if (code.equalsIgnoreCase("403")) {
            this.addExecutionAudit(
               3,
               rb.getString("ads.incident_workflow.report.Authorization_failed")
                  + ":"
                  + rb.getString("ads.incident_workflow.statuscode.displaytext.invalidcredentials")
            );
            return false;
         } else {
            if (code.equalsIgnoreCase("400")) {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.report.HTTP_Bad_Request"));
            } else if (!code.equalsIgnoreCase("14") && !code.equalsIgnoreCase("15") && !code.equalsIgnoreCase("16")) {
               this.addExecutionAudit(3, rb.handleGetObject("ads.incident_workflow.unknown_error", new String[]{code, element.getTextContent()}));
            } else {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.user_permission_not_enough"));
            }

            return false;
         }
      }
   }

   private boolean commitFirewallChanges(String protocol, String port, String firewallDevice, String authStringEnc) {
      String addAddressUrl = protocol + "://" + firewallDevice + ":" + port + "/api/?type=commit&cmd=<commit></commit>";
      HttpURLConnection connection = null;
      logger.log(Level.INFO, "Commiting Firewall Changes. Url Formed => " + addAddressUrl);

      try {
         connection = ADSURLConnection.openADSURLConnection(addAddressUrl, 75000, "POST");
         connection.setDoOutput(true);
         connection.setRequestProperty("Authorization", "Basic " + authStringEnc);
         return this.handleResponseCode(connection, null, "Commit Action");
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
         String message = var9.getMessage();
         if (message == null) {
            message = var9.toString();
         }

         this.addExecutionAudit(3, rb.getString(message));
         return false;
      }
   }

   private boolean moveFirewallPolicyToTop(String protocol, String port, String firewallDevice, String authStringEnc, String accessRuleName) {
      String addAddressUrl = protocol
         + "://"
         + firewallDevice
         + ":"
         + port
         + "/api?type=config&action=move&xpath=/config/devices/entry/vsys/entry[@name='vsys1']/rulebase/security/rules/entry[@name='"
         + accessRuleName
         + "']&where=top";
      HttpURLConnection connection = null;
      logger.log(Level.INFO, "Moving Firewall Changes to top. Url Formed => " + addAddressUrl);

      try {
         connection = ADSURLConnection.openADSURLConnection(addAddressUrl, 75000, "POST");
         connection.setDoOutput(true);
         connection.setRequestProperty("Authorization", "Basic " + authStringEnc);
         return this.handleResponseCode(connection, accessRuleName, " Firewall Access Rule Moved to Top, ");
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

   private boolean addFirewallAddress(
      String protocol,
      String port,
      String firewallAddress,
      String authStringEnc,
      String srcDeviceName,
      String destDeviceName,
      String accessRuleName,
      String permit,
      String srcZone,
      String destZone,
      String type
   ) {
      String xPath = "/config/devices/entry/vsys/entry/rulebase/security/rules/entry[@name='" + accessRuleName + "']";
      String element = "<source><member>"
         + srcDeviceName
         + "</member></source><destination><member>"
         + destDeviceName
         + "</member></destination><action>"
         + permit
         + "</action><from><member>"
         + srcZone
         + "</member></from><to><member>"
         + destZone
         + "</member></to><service><member>any</member></service><application><member>any</member></application><rule-type>"
         + type
         + "</rule-type>";
      String addAddressUrl = protocol + "://" + firewallAddress + ":" + port + "/api/?type=config&action=set&xpath=" + xPath + "&element=" + element;
      HttpURLConnection connection = null;
      logger.log(Level.INFO, "Adding Firewall Address. Url Formed => " + addAddressUrl);

      try {
         connection = ADSURLConnection.openADSURLConnection(addAddressUrl, 75000, "POST");
         connection.setDoOutput(true);
         connection.setRequestProperty("Authorization", "Basic " + authStringEnc);
         return this.handleResponseCode(connection, accessRuleName, "Firewall Access Rule");
      } catch (Exception var18) {
         logger.log(Level.INFO, "", (Throwable)var18);
         String message = var18.getMessage();
         if (message == null) {
            message = var18.toString();
         }

         this.addExecutionAudit(3, rb.getString(message));
         return false;
      }
   }

   private boolean addSourceToMemberObject(String protocol, String port, String firewallAddress, String ipAddress, String objectName, String authStringEnc) {
      String xPath = "/config/devices/entry/vsys/entry[@name='vsys1']/address/entry[@name='" + objectName + "']";
      String ipNetmaskXML = "<ip-netmask>" + ipAddress + "</ip-netmask>";
      String addAddressUrl = protocol + "://" + firewallAddress + ":" + port + "/api?type=config&action=set&xpath=" + xPath + "&element=" + ipNetmaskXML;
      logger.log(Level.INFO, "Adding address object. URL Formed=> " + addAddressUrl);
      HttpURLConnection connection = null;

      try {
         connection = ADSURLConnection.openADSURLConnection(addAddressUrl, 75000, "POST");
         connection.setDoOutput(true);
         connection.setRequestProperty("Authorization", "Basic " + authStringEnc);
         return this.handleResponseCode(connection, objectName, "address object");
      } catch (Exception var13) {
         logger.log(Level.INFO, "", (Throwable)var13);
         String message = var13.getMessage();
         if (message == null) {
            message = var13.toString();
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
      String srcZone = StrUtil.encodeURIComponent((String)inputs.get("sourceZone"));
      String destZone = StrUtil.encodeURIComponent((String)inputs.get("destZone"));
      String permit = StrUtil.encodeURIComponent((String)inputs.get("permit"));
      String type = StrUtil.encodeURIComponent((String)inputs.get("type"));
      String firewallType = (String)inputs.get("firewallType");
      logger.log(Level.INFO, "PaloAlto RESTAPI Webhook triggered");
      if (sourceDevice.equalsIgnoreCase("-") && destinatonDevice.equalsIgnoreCase("-")) {
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.source_dest_empty"));
         logger.log(Level.INFO, "Source and Destination Hosts details not available");
         status.put("status", "false");
      } else {
         String protocol = (String)inputs.get("protocol");
         String Port = (String)inputs.get("port");
         Properties credentialDetails = new Properties();
         credentialDetails.setProperty("destinationDevice", firewallDevice);
         credentialDetails.setProperty("credentialType", firewallType);
         Properties credentials = null;

         try {
            credentials = IMUtil.getCredentials(credentialDetails, false);
         } catch (Exception var23) {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.failed_to_obtain_creds") + " " + var23.getMessage());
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

         String authString = userName + ":" + password;
         String authStringEnc = new BASE64Encoder().encode(authString.getBytes());
         String sourceDeviceName = "any";
         String destDeviceName = "any";
         String addedTime = String.valueOf(System.currentTimeMillis());
         if (!sourceDevice.equalsIgnoreCase("any")) {
            sourceDeviceName = "ME_Alert_Source_" + addedTime;
            if (!this.addSourceToMemberObject(protocol, Port, firewallDevice, sourceDevice, sourceDeviceName, authStringEnc)) {
               status.put("status", "false");
               return;
            }
         }

         if (!destinatonDevice.equalsIgnoreCase("any")) {
            destDeviceName = "ME_Alert_Destination_" + addedTime;
            if (!this.addSourceToMemberObject(protocol, Port, firewallDevice, destinatonDevice, destDeviceName, authStringEnc)) {
               status.put("status", "false");
               return;
            }
         }

         String accessRuleName = "MEAccessRule_" + addedTime;
         if (this.addFirewallAddress(
            protocol, Port, firewallDevice, authStringEnc, sourceDeviceName, destDeviceName, accessRuleName, permit, srcZone, destZone, type
         )) {
            if (this.moveFirewallPolicyToTop(protocol, Port, firewallDevice, authStringEnc, accessRuleName)) {
               if (this.commitFirewallChanges(protocol, Port, firewallDevice, authStringEnc)) {
                  status.put("status", "true");
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executed") + rb.getString("ads.incident_workflow.access_rule_added"));
               }
            } else {
               status.put("status", "false");
            }
         } else {
            status.put("status", "false");
         }
      }
   }
}
