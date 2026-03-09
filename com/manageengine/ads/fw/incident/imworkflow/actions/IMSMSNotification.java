package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.sms.SMSHandler;
import java.util.HashMap;
import java.util.Properties;

public class IMSMSNotification extends IMBlockAction {
   @Override
   public void execute(HashMap input, Properties status) {
      if (IMUtil.isDailyLimitExceeded("SMS")) {
         status.put("status", "false");
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.daily_limit_exceeded"));
      } else {
         String[] numbers = ((String)input.get("number")).split(",");
         String sms = (String)input.get("sms");
         String statusMsg = SMSHandler.sendSMS(numbers, sms);
         if (statusMsg != null && statusMsg.equals("ads.common.text.smssent")) {
            this.addExecutionAudit(2, rb.getString("ads.incident_workflow.sms_sent"));
            status.put("status", "true");
            IMUtil.updateDailyCount("SMS");
         } else {
            this.addExecutionAudit(3, rb.getString(statusMsg));
            status.put("status", "false");
         }
      }
   }
}
