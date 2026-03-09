package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.onpremise.logging.logforwarder.LogForwardInterface;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import org.json.JSONObject;

public class IMLogForwarder extends IMBlockAction {
   @Override
   protected void execute(HashMap input, Properties status) {
      String destinationDevice = (String)input.get("destinationDevice");
      if (CommonUtil.isSameHost(destinationDevice)) {
         status.put("status", "false");
         this.addExecutionAudit(
            3, rb.handleGetObject("ads.incident_workflow.cannot_perform_localhost", new String[]{rb.getString("ads.incident_workflow.forward_logs")})
         );
      } else {
         try {
            HashMap<String, String> config = new HashMap<>();
            config.put("HOST", destinationDevice);
            config.put("FORWARDER_CLASS", (String)input.get("forwarderClass"));
            config.put("PORT", (String)input.get("port"));
            config.put("TYPE", (String)input.get("type"));
            config.put("IS_ENABLED", "true");
            config.put("severity", (String)input.get("severity"));
            config.put("version", (String)input.get("version"));
            config.put("protocol", (String)input.get("protocol"));
            this.addExecutionAudit(
               2,
               rb.handleGetObject(
                  "ads.incident_workflow.log_forward_to",
                  new String[]{destinationDevice, (String)input.get("protocol"), (String)input.get("version"), (String)input.get("severity")}
               )
            );
            Class classobj = Class.forName((String)input.get("forwarderClass"));
            LogForwardInterface logForwardInterface = (LogForwardInterface)classobj.newInstance();
            boolean isSend = logForwardInterface.sendMessage(this.getMessage(new JSONObject((String)input.get("message"))), config);
            if (isSend) {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.log_forward_initiated"));
               status.put("status", "true");
            } else {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.log_forward_failed"));
               status.put("status", "false");
            }
         } catch (Exception var8) {
            logger.log(Level.INFO, "", (Throwable)var8);
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured"));
            status.put("status", "false");
         }
      }
   }

   private HashMap getMessage(JSONObject msg) {
      HashMap<String, String> map = new HashMap<>();

      try {
         Iterator<String> keys = msg.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            map.put(key, msg.get(key).toString());
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "IMLogForwarder.getMessage", (Throwable)var5);
      }

      return map;
   }
}
