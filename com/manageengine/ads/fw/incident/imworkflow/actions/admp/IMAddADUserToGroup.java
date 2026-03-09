package com.manageengine.ads.fw.incident.imworkflow.actions.admp;

import com.manageengine.ads.fw.incident.imworkflow.actions.IMBlockAction;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.HashMap;
import java.util.Properties;
import org.json.JSONObject;

public class IMAddADUserToGroup extends IMBlockAction {
   @Override
   public JSONObject checkPrerequisites(JSONObject blockJson) {
      return IMADMPUtil.checkPrerequisites();
   }

   @Override
   protected void execute(HashMap inputs, Properties status) {
      String domainName = StrUtil.encodeURIComponent((String)inputs.get("domainName"));
      String userName = StrUtil.encodeURIComponent((String)inputs.get("userName"));
      String groupName = StrUtil.encodeURIComponent((String)inputs.get("groupName"));
      String destinationDevice = StrUtil.encodeURIComponent((String)inputs.get("destinationDevice"));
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

      if (userDomainNames[0] != null && userDomainNames[1] != null && groupName != null) {
         params.put("inputFormat", "[{'sAMAccountName':'" + userDomainNames[0] + "'}]");
         params.put("addGroup", "[" + groupName + "]");
         params.put("domainName", userDomainNames[1]);

         for (HashMap<String, Object> auditMessage : IMADMPUtil.execute("ADD_REMOVE_GROUPS", params, status)) {
            this.addExecutionAudit((Integer)auditMessage.get("execution_status"), (String)auditMessage.get("message"));
         }
      } else {
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.exec_status.unknown") + " " + rb.getString("ads.incident_workflow.error_occured"));
      }
   }
}
