package com.adventnet.sym.adsm.common.webclient.mobile.mapp.passwordselfservice;

import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class SessionExpiry extends DispatchAction {
   public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      return this.sessionInvalidate(mapping, form, request, response);
   }

   public ActionForward sessionInvalidate(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      try {
         HttpSession session = request.getSession();
         if (!MFAUtil.hasOWATFASession(session)) {
            session.invalidate();
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return mapping.findForward("sessionExpiry");
   }
}
