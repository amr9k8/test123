package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

public class ServiceUnAvailable extends Action {
   public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String forward = "userPage";

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Boolean isDUAsTech = ADMPUserHandler.isDomainUserTechnician(loginId);
         if (isDUAsTech) {
            forward = "adminPage";
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return mapping.findForward(forward);
   }
}
