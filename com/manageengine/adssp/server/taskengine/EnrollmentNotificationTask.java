package com.manageengine.adssp.server.taskengine;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.sym.adsm.common.server.admin.SoonToExpireHandler;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.configuration.EnrollmentNotifyHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.util.JSONUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class EnrollmentNotificationTask implements Task {
   private static Logger logger = Logger.getLogger(EnrollmentNotificationTask.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         logger.log(Level.INFO, "Scheduling the Enrollment Notification Starting............");
         Properties mailProp = ADSMPersUtil.getMailServerSettings();
         String mail_server = (String)mailProp.get("MAIL_SERVER");
         Long scheduleId = taskContext.getScheduleID();
         Criteria schCrit = new Criteria(Column.getColumn("SSPEnrollmentScheduler", "SCHEDULE_ID"), scheduleId, 0);
         Long loginId = (Long)DBUtil.getColumnValue("SSPEnrollmentScheduler", "LOGIN_ID", schCrit);
         JSONObject props = EnrollmentNotifyHandler.getSchedulerProps(scheduleId, loginId);
         Properties mailConfig = new Properties();
         mailConfig.put("SCHEDULE_NAME", props.get("SCHEDULE_NAME"));

         for (String str : ServerUtil.MAIL_PARAMS) {
            mailConfig.put(str, mailProp.get(str));
         }

         mailConfig.put("IMG_ATTACHMENT", "true");
         String subject = (String)props.get("MAIL_SUBJECT");
         String mailText = (String)props.get("MAIL_CONTENT");
         String smsText = (String)props.get("SMS_CONTENT");
         String pushSubject = props.has("PUSH_SUBJECT") ? (String)props.get("PUSH_SUBJECT") : subject;
         String pushContent = props.has("PUSH_CONTENT") ? (String)props.get("PUSH_CONTENT") : mailText;
         JSONObject inputParams = (JSONObject)props.get("inputParams");
         String toAddress = "POLICY".equals((String)inputParams.get("NOTIFICATION_FILTER")) ? "policy" : "domains";
         int notifyVia = Integer.parseInt(props.get("NOTIFY_VIA").toString());
         ArrayList notifyModes = SoonToExpireHandler.getInstance().getselectedNotifyModes(notifyVia);
         Boolean dontInheritChildOus = false;
         if (toAddress.equals("policy")) {
            ArrayList policyIds = (ArrayList)props.getJSONArray("SCHEDULED_POLICY_IDS").toList();
            ArrayList<String> domainNames = new ArrayList<>();

            for (int i = 0; i < policyIds.size(); i++) {
               Long policyId = (Long)policyIds.get(i);
               dontInheritChildOus = "1".equals(MFAUtil.getRequiredPCValue(policyId, "DONT_INHERIT_OUS", "SSPPolicyGeneral"));
               if (PolicyHandler.isEnrollAllowed(policyId)) {
                  String domainName = AdvancedPolicyHandler.getRequiredPCValue(policyId, "DOMAIN_NAME", "PolicyConfiguration");
                  if (!StringUtil.isEmpty(domainName) && !domainNames.contains(domainName)) {
                     domainNames.add(domainName);
                     if (notifyModes.contains("MAIL") && !StringUtil.isEmpty(mail_server)) {
                        EnrollmentNotifyHandler.sendEnrollmentMailReq(
                           domainName, mailConfig, subject, mailText, toAddress, "", null, policyIds, true, dontInheritChildOus
                        );
                     }

                     if (notifyModes.contains("PushNotification")) {
                        EnrollmentNotifyHandler.sendEnrollmentPNReqPerDevice(
                           domainName, pushSubject, pushContent, toAddress, null, policyIds, 1, dontInheritChildOus, (String)props.get("SCHEDULE_NAME")
                        );
                     }

                     if (notifyModes.contains("SMS")) {
                        EnrollmentNotifyHandler.sendEnrollmentMobileReq(
                           domainName, smsText, toAddress, null, null, policyIds, true, dontInheritChildOus, (String)props.get("SCHEDULE_NAME")
                        );
                     }
                  }
               }
            }
         } else {
            JSONObject domains = (JSONObject)props.get("DOMAIN_VS_OUS");
            Iterator iterator = domains.keys();

            while (iterator.hasNext()) {
               String domainName = (String)iterator.next();
               boolean inheritChildOus = true;
               if (props.has("DOMAIN_VS_DONT_INHERIT_OUS")) {
                  inheritChildOus = !JSONUtil.hasObject((JSONArray)props.get("DOMAIN_VS_DONT_INHERIT_OUS"), domainName);
               }

               ArrayList ouList = (ArrayList)domains.get(domainName);
               if (notifyModes.contains("MAIL") && !mail_server.equals("")) {
                  EnrollmentNotifyHandler.sendEnrollmentMailReq(domainName, mailConfig, subject, mailText, toAddress, "", ouList, null, true, !inheritChildOus);
               }

               if (notifyModes.contains("PushNotification")) {
                  EnrollmentNotifyHandler.sendEnrollmentPNReqPerDevice(
                     domainName, pushSubject, pushContent, toAddress, ouList, null, 1, dontInheritChildOus, (String)props.get("SCHEDULE_NAME")
                  );
               }

               if (notifyModes.contains("SMS")) {
                  EnrollmentNotifyHandler.sendEnrollmentMobileReq(
                     domainName, smsText, toAddress, null, ouList, null, true, dontInheritChildOus, (String)props.get("SCHEDULE_NAME")
                  );
               }
            }
         }

         logger.log(Level.INFO, "Scheduling the Enrollment Notification Ending............");
      } catch (Exception var24) {
         logger.log(Level.SEVERE, "EnrollmentNotification exception............", (Throwable)var24);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "EnrollmentNotification";
   }
}
