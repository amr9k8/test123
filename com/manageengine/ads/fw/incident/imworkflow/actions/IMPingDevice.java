package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.util.PingUtil;
import java.util.HashMap;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.Vector;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class IMPingDevice extends IMBlockAction {
   private static final int PING_DEVICE = 0;
   private static final int TRACE_ROUTE = 1;
   private String windows_pattern = "(?:[1-9]|[12]\\d|30)(\\s+<?\\d*.\\d*\\sms|\\*)(\\s+<?\\d*.\\d*\\sms|\\*)(\\s+<?\\d*.\\d*\\sms|\\*)(?:.*)";
   private String linux_pattern = "(?:[1-9]|[12]\\d|30)(?:.*)(\\s+\\d*.\\d*\\sms|\\*)(\\s+\\d*.\\d*\\sms|\\*)(\\s+\\d*.\\d*\\sms|\\*)";

   @Override
   protected void execute(HashMap input, Properties status) {
      String operation = (String)input.get("operation");
      switch (Integer.parseInt(operation)) {
         case 0:
            this.pingDevice(input, status);
            break;
         case 1:
            this.traceRoute(input, status);
      }
   }

   private void pingDevice(HashMap input, Properties status) {
      try {
         Properties prop = new Properties();
         prop.put("noOfRequests", input.get("noOfRequests") == null ? "4" : (String)input.get("noOfRequests"));
         prop.put("timeOut", input.get("timeOut") == null ? "4" : (String)input.get("timeOut"));
         prop.put("packetSize", input.get("packetSize") == null ? "32" : (String)input.get("packetSize"));
         prop.put("retries", input.get("retries") == null ? "0" : (String)input.get("retries"));
         this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.attempt_ping_device", new String[]{(String)input.get("destinationDevice")}));
         Properties resultProp = PingUtil.getPingResult((String)input.get("destinationDevice"), prop);
         this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.cmdused", new String[]{resultProp.getProperty("command")}));
         String output = resultProp.getProperty("output");
         if (output != null) {
            this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.cmdoutput", new String[]{resultProp.getProperty("output")}));
         }

         boolean isReachable = Boolean.parseBoolean(resultProp.getProperty("result", "true"));
         if (!isReachable) {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.failed_unable_to_reach_device"));
            return;
         }
      } catch (Exception var7) {
         status.put("status", "false");
         this.addExecutionAudit(3, var7.toString());
         logger.log(Level.INFO, "", (Throwable)var7);
         return;
      }

      status.put("status", "true");
      this.addExecutionAudit(2, rb.getString("ads.incident_workflow.pingcmd.device_ping_success"));
   }

   private void traceRoute(HashMap input, Properties status) {
      try {
         Properties resultProp = PingUtil.traceRoute((String)input.get("destinationDevice"), (String)input.get("maxHops"), (String)input.get("timeOut"));
         this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.cmdused", new String[]{resultProp.getProperty("command")}));
         String output = resultProp.getProperty("output");
         if (this.isTraceRouteSuccess(output, (Integer)resultProp.get("exitCode"))) {
            status.put("status", "true");
            this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.traceroute_output", new String[]{output}));
         } else {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.handleGetObject("ads.incident_workflow.traceroute_output", new String[]{output}));
         }
      } catch (Exception var5) {
         status.put("status", "false");
         this.addExecutionAudit(3, var5.toString());
         logger.log(Level.INFO, "", (Throwable)var5);
      }
   }

   private boolean isTraceRouteSuccess(String output, int exitCode) {
      StringTokenizer tokens = new StringTokenizer(output, "\n");
      String line = "";
      boolean isSuccess = true;
      boolean isWindows = osName.toLowerCase().startsWith("windows");
      Vector<String> lines = new Vector<>();

      while (tokens.hasMoreElements()) {
         line = tokens.nextToken().trim();
         if (!line.equals("")) {
            lines.add(line);
         }
      }

      int size = lines.size();
      if (isWindows) {
         if (size < 4 || !lines.get(0).startsWith("Tracing route to") || !lines.get(size - 1).endsWith("Trace complete.")) {
            isSuccess = false;
         }
      } else if (size < 2 || !lines.get(0).startsWith("traceroute to")) {
         isSuccess = false;
      }

      if (isSuccess) {
         Pattern pattern = Pattern.compile(isWindows ? this.windows_pattern : this.linux_pattern);
         Matcher matcher = null;

         for (int i = 2; i < lines.size() - 1; i++) {
            matcher = pattern.matcher(lines.get(i));
            if (matcher.matches()) {
               if (matcher.group(1).equals("*") && matcher.group(2).equals("*") && matcher.group(3).equals("*")) {
                  isSuccess = false;
               } else {
                  isSuccess = true;
               }
            } else {
               isSuccess = false;
            }
         }
      } else if (exitCode == 0) {
         isSuccess = true;
      }

      return isSuccess;
   }
}
