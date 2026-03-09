package com.adventnet.sym.adsm.common.webclient.admin;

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
         session.invalidate();
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return mapping.findForward("sessionExpiry");
   }
}
