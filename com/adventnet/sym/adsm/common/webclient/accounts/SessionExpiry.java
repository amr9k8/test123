package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class SessionExpiry extends DispatchAction {
   public ActionForward sessionInvalidate(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      try {
         String isGina = request.getParameter("isGina");
         request.setAttribute("isGina", isGina);
         HttpSession session = request.getSession();
         String requestId = (String)session.getAttribute("REQUEST_ID");
         session.invalidate();
         if (requestId != null) {
            MobileOneAuthHandler.deleteRequest(requestId);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return mapping.findForward("sessionExpiry");
   }
}
