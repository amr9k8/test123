package com.manageengine.ads.fw.sms;

import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class SMSAction extends DispatchAction {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public ActionForward getSMSSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SMSAPI servletAPI = SMSAPI.getInstance();
      return actionmapping.findForward(servletAPI.getSMSSettings(request, response));
   }

   public ActionForward setSMSSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SMSAPI servletAPI = SMSAPI.getInstance();
      return actionmapping.findForward(servletAPI.setSMSSettings(request, response));
   }

   public ActionForward sendTestSMS(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SMSAPI servletAPI = SMSAPI.getInstance();
      return actionmapping.findForward(servletAPI.sendTestSMS(request, response));
   }

   public static String sendTestSMS(String mobileNos, String msg, JSONObject smsSettings) {
      return SMSHandler.sendTestSMS(mobileNos, msg, smsSettings);
   }
}
