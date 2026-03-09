package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.mail.MailAction;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import org.json.JSONObject;

public class IMEmailNotification extends IMBlockAction {
   @Override
   public void execute(HashMap input, Properties status) {
      try {
         if (IMUtil.isDailyLimitExceeded("EMAIL")) {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.daily_limit_exceeded"));
            return;
         }

         String toAddress = (String)input.get("toAddress");
         JSONObject mailProps = new JSONObject();
         mailProps.put("SUBJECT", (String)input.get("subject"));
         mailProps.put("MESSAGE", IMUtil.getEmailBody((String)input.get("message"), mailProps));
         mailProps.put("TO_ADDRESSES", toAddress);
         MailAction.sendMail(mailProps);
         status.put("status", "true");
         this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.email_success", new String[]{toAddress}));
         IMUtil.updateDailyCount("EMAIL");
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
         status.put("status", "false");
         this.addExecutionAudit(3, rb.getString(var5.getMessage()));
      }
   }
}
