package com.adventnet.sym.adsm.common.webclient.api.reports;

import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class DirectReport extends DispatchAction {
   Logger out = Logger.getLogger("ADSLogger");

   public ActionForward unspecified(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      try {
         this.out.log(Level.INFO, "Redirect API is called");
         String redirectURL = request.getParameter("redirectURL");
         if (!redirectURL.startsWith("Report.do")) {
            this.out.log(Level.INFO, "Request not processed due to url restriction. URL : " + redirectURL);
            response.getWriter().write("DIRECT ACCESS DENIED");
            return null;
         }

         this.out.log(Level.INFO, "Redirecting the request to URL : " + redirectURL);
         request.setAttribute("REDIRECT_URL", redirectURL);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return mapping.findForward("success");
   }
}
