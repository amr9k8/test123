package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.adk.fw.onpremise.jni.modules.libsnmputil.SNMPTrapJNIHandler;
import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;

public class IMSendSnmpTrap extends IMBlockAction {
   @Override
   protected void execute(HashMap input, Properties status) {
      this.sendTrap(input, status);
   }

   private void sendTrap(HashMap input, Properties status) {
      String destinationDevice = (String)input.get("destinationDevice");
      if (CommonUtil.isSameHost(destinationDevice)) {
         status.put("status", "false");
         this.addExecutionAudit(3, rb.handleGetObject("ads.incident_workflow.cannot_perform_localhost", new String[]{rb.getString("SNMP Trap")}));
      } else {
         try {
            Properties credentialDetails = new Properties();
            credentialDetails.setProperty("destinationDevice", destinationDevice);
            credentialDetails.setProperty("credentialType", "SNMP Trap");
            Properties credentials = IMUtil.getCredentials(credentialDetails, true);
            List<String> supportedVersions = Arrays.asList("1", "2", "3");
            String version = credentials.getProperty("VERSION", "");
            if (!supportedVersions.contains(version.toLowerCase())) {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_common_cred"));
            } else {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executing_with_common_cred"));
               boolean boolStatus = SNMPTrapJNIHandler.sendTrap(input, credentials);
               if (boolStatus) {
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.snmp_trap_sent"));
                  status.put("status", "true");
                  return;
               }
            }
         } catch (Exception var9) {
            logger.log(Level.WARNING, "sendTrap:: error occurred in send trap workflow", (Throwable)var9);
         }

         logger.log(Level.INFO, "sendTrap:: trap was not sent");
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured"));
         status.put("status", "false");
      }
   }
}
