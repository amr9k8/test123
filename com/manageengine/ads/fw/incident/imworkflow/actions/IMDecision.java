package com.manageengine.ads.fw.incident.imworkflow.actions;

import java.util.HashMap;
import java.util.Properties;
import org.json.JSONObject;

public class IMDecision extends IMBlockAction {
   @Override
   public void execute(HashMap input, Properties status) {
      JSONObject blockAuditProps = new JSONObject();
      String prevBlockStatus = (String)input.get("status");
      String[] rbArray = new String[]{(String)input.get("prevBlockName"), null};
      if (prevBlockStatus.equalsIgnoreCase("true")) {
         rbArray[1] = rb.getString("ads.incident_workflow.success");
      } else {
         rbArray[1] = rb.getString("ads.incident_workflow.failed");
      }

      status.put("status", "true");
      status.put("statusInternal", prevBlockStatus);
      blockAuditProps.put("admp.deleg.hdt_deleg.result_message", rb.handleGetObject("ads.incident_workflow.decision_result", rbArray));
      this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.decision_result", rbArray), blockAuditProps);
   }
}
