package com.manageengine.ads.fw.incident.imworkflow.actions.admp;

import com.manageengine.ads.fw.incident.imworkflow.actions.IMBlockAction;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.HashMap;
import java.util.Properties;
import org.json.JSONObject;

public class IMUpdateADUser extends IMBlockAction {
   @Override
   public JSONObject checkPrerequisites(JSONObject blockJson) {
      return IMADMPUtil.checkPrerequisites();
   }

   @Override
   protected void execute(HashMap inputs, Properties status) {
      String domainName = StrUtil.encodeURIComponent((String)inputs.get("domainName"));
      String userName = StrUtil.encodeURIComponent((String)inputs.get("userName"));
      String destinationDevice = StrUtil.encodeURIComponent((String)inputs.get("destinationDevice"));
      String attribute = StrUtil.encodeURIComponent((String)inputs.get("attribute"));
      String value = StrUtil.encodeURIComponent((String)inputs.get("value"));
      String[] userDomainNames = IMADMPUtil.getUserDomainNames(userName, domainName, destinationDevice);
      Properties params = new Properties();
      if (userDomainNames[0] == null) {
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_username_provided"));
         status.put("status", "false");
      }

      if (userDomainNames[1] == null) {
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_domain_provided"));
         status.put("status", "false");
      }

      if (userDomainNames[0] != null && userDomainNames[1] != null) {
         params.put("inputFormat", "[{'sAMAccountName':'" + userDomainNames[0] + "','" + attribute + "':'" + value + "'}]");
         params.put("domainName", userDomainNames[1]);

         for (HashMap<String, Object> auditMessage : IMADMPUtil.execute("MODIFY_USER", params, status)) {
            this.addExecutionAudit((Integer)auditMessage.get("execution_status"), (String)auditMessage.get("message"));
         }
      }
   }
}
