package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class IMDisableUSBDevice extends IMBlockAction {
   private static final String SCRIPTNAME = "blockUSB.vbs";

   @Override
   public void execute(HashMap input, Properties status) {
      try {
         String destinationDevice = (String)input.get("destinationDevice");
         String dismount = (String)input.get("dismount");
         Properties credentialDetails = new Properties();
         credentialDetails.setProperty("credentialType", "windows");
         credentialDetails.setProperty("destinationDevice", destinationDevice);
         if (input.get("domainName") != null) {
            credentialDetails.setProperty("domainName", (String)input.get("domainName"));
         }

         Properties credentials = IMUtil.getCredentials(credentialDetails, false);
         String password = null;
         ArrayList<String> runtimeInputs = new ArrayList<>();
         StringBuilder command = new StringBuilder();
         command.append("\"" + System.getProperty("server.home") + File.separator + "bin" + File.separator + "adsf" + File.separator + "blockUSB.vbs" + "\"");
         command.append(" \"//Nologo\"");
         command.append(" \"/deviceName:" + destinationDevice + "\"");
         command.append(" \"/dismount:" + dismount + "\"");
         if (credentials != null && !credentials.isEmpty() && credentials.get("USERNAME") != null) {
            command.append(" \"/userName:" + credentials.getProperty("USERNAME") + "\"");
            password = credentials.getProperty("PASSWORD");
            if (password != null && password.length() > 0) {
               command.append(" \"/runtimePassword\"");
               runtimeInputs.add(password);
            }
         } else {
            command.append(" \"/userName:no_login\"");
            command.append(" \"/password:no_login\"");
            this.addExecutionAudit(2, rb.getString("ads.incident_workflow.could_not_get_cred_try_anyway"));
         }

         this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.disable_usb_on", new String[]{destinationDevice}));
         ArrayList resultArr = ProcessUtil.executeAndGetOutput(false, "cscript", command.toString(), runtimeInputs);
         this.processOutput(resultArr, status);
      } catch (Exception var11) {
         status.put("status", "false");
         this.addExecutionAudit(3, var11.toString());
         logger.log(Level.INFO, "", (Throwable)var11);
      }
   }

   protected void processOutput(ArrayList resultArr, Properties status) {
      String resultStr = resultArr.toString();
      if (resultStr.indexOf("Error #") != -1 && resultStr.indexOf("Error #  NO INSTANCE") == -1) {
         new String();

         for (int i = 0; i < resultArr.size(); i++) {
            String result = (String)resultArr.get(i);
            if (result.indexOf("Error #") != -1 && result.indexOf("Error #  NO INSTANCE") == -1) {
               status.put("status", "false");
               this.addExecutionAudit(3, result);
               return;
            }
         }
      } else if (resultArr != null && resultArr.size() != 0 && ((String)resultArr.get(0)).startsWith("Block_USB:")) {
         Matcher m = Pattern.compile(": Ret Code:([\\d]+) - (.*)").matcher((String)resultArr.get(0));
         if (m.find()) {
            if (Integer.parseInt(m.group(1)) == 0) {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.disable_usb"));
               status.put("status", "true");
            } else {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + ". " + m.group(2));
               status.put("status", "false");
            }
         }
      } else {
         status.put("status", "false");
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured"));
         logger.log(Level.INFO, "Disable USB error :: " + resultArr.toString());
      }
   }
}
