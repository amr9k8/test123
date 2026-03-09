package com.manageengine.ads.fw.incident.imworkflow.actions.admp;

import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.incident.imworkflow.actions.IMBlockAction;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.regex.Pattern;
import org.json.JSONObject;

public class IMResetADUserPassword extends IMBlockAction {
   private static final Pattern PASSWORD_VALIDATE = Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@.#$!%*?&^])[A-Za-z\\d@.#$!%*?&]{0,}$");

   @Override
   public JSONObject checkPrerequisites(JSONObject blockJson) {
      return IMADMPUtil.checkPrerequisites();
   }

   @Override
   protected void execute(HashMap inputs, Properties status) {
      String domainName = StrUtil.encodeURIComponent((String)inputs.get("domainName"));
      String userName = StrUtil.encodeURIComponent((String)inputs.get("userName"));
      String destinationDevice = StrUtil.encodeURIComponent((String)inputs.get("destinationDevice"));
      JSONObject passwordTypeJson = new JSONObject((String)inputs.get("passwordType"));
      List<HashMap<String, Object>> auditMessages = null;
      String passwordType = null;
      if (passwordTypeJson != null) {
         passwordType = (String)passwordTypeJson.get("RADIO");
      }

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
         params.put("inputFormat", "[{'sAMAccountName':'" + userDomainNames[0] + "'}]");
         params.put("domainName", userDomainNames[1]);
         if (passwordType != null && passwordType.equalsIgnoreCase("custom")) {
            params.put("passwordType", "password");
            params.put("pwd", IMUtil.imWFInterface.decryptRequestString(passwordTypeJson.get("customText").toString()));
            if (this.validatePassword((String)params.get("pwd"))) {
               auditMessages = IMADMPUtil.execute("RESET_PASSWORD", params, status);
            } else {
               this.addExecutionAudit(3, rb.getString("ads.common.text.invalid_password").concat(rb.getString("ads.common.text.valid_password_combination")));
            }
         } else {
            params.put("passwordType", "generate");
            auditMessages = IMADMPUtil.execute("RESET_PASSWORD", params, status);
         }

         for (HashMap<String, Object> auditMessage : auditMessages) {
            this.addExecutionAudit((Integer)auditMessage.get("execution_status"), (String)auditMessage.get("message"));
         }
      }
   }

   boolean validatePassword(String password) {
      return PASSWORD_VALIDATE.matcher(password).matches();
   }
}
