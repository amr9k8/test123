package com.manageengine.ads.fw.util.status;

import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class StatusMessageAction extends DispatchAction {
   protected static Logger logger = Logger.getLogger("ADSLogger");

   public ActionForward updateStatus(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      try {
         Long messageId = Long.valueOf(request.getParameter("MESSAGEID"));
         Boolean isForceClose = Boolean.valueOf(request.getParameter("ISFORCECLOSE"));
         StatusMessageHandler.hideStatusMessage(messageId, isForceClose);
      } catch (Exception var7) {
         logger.log(Level.WARNING, "Problem getting updateStatus from StatusMessageAction.updateStatus");
      }

      return mapping.findForward(null);
   }

   public ActionForward showAjaxStatus(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject statusMessage = new JSONObject();
         String message = request.getParameter("MESSAGE");
         String reqParam = request.getParameter("PARAMNAME");

         try {
            JSONObject msgDetails = StatusMessageHandler.getDataSource(reqParam);
            if (msgDetails != null) {
               msgDetails.put("MESSAGE", message);
               String elementId = msgDetails.optString("ELEMENT_ID", null);
               statusMessage.put(elementId, msgDetails);
            }

            request.setAttribute("RESPONSE", statusMessage);
         } catch (Exception var10) {
            var10.printStackTrace();
         }
      } catch (Exception var11) {
         logger.log(Level.WARNING, "Problem in StatusMessageAction.showAjaxStatus");
      }

      return mapping.findForward("result");
   }

   public ActionForward loadStatusMessage(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      return mapping.findForward("loadStatusMessage");
   }
}
