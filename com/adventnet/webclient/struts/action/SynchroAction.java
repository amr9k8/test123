package com.adventnet.webclient.struts.action;

import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionErrors;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

public abstract class SynchroAction extends Action {
   private static final String PACKAGE = "com.adventnet.webclient.struts.action";
   protected static final String COMPLETE_KEY = "com.adventnet.webclient.struts.action.SynchroAction.COMPLETE";
   protected static final String FORM_KEY = "com.adventnet.webclient.struts.action.SynchroAction.FORM";
   protected static final String EXCEPTION_KEY = "com.adventnet.webclient.struts.action.SynchroAction.EXCEPTION";
   protected static final String FORWARD_KEY = "com.adventnet.webclient.struts.action.SynchroAction.FORWARD";
   private static final String ERRORS_KEY = "com.adventnet.webclient.struts.action.SynchroAction.ERRORS";
   private static final String MAPPING_KEY = "com.adventnet.webclient.struts.action.SynchroAction.MAPPING";

   public final ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
      HttpSession session = request.getSession();
      ActionForward forward = null;
      if (this.isTokenValid(request)) {
         this.resetToken(request);
         session.removeAttribute("com.adventnet.webclient.struts.action.SynchroAction.COMPLETE");
         session.removeAttribute("com.adventnet.webclient.struts.action.SynchroAction.FORM");
         session.removeAttribute("com.adventnet.webclient.struts.action.SynchroAction.EXCEPTION");
         session.removeAttribute("com.adventnet.webclient.struts.action.SynchroAction.FORWARD");
         session.removeAttribute("com.adventnet.webclient.struts.action.SynchroAction.ERRORS");
         session.setAttribute("com.adventnet.webclient.struts.action.SynchroAction.MAPPING", mapping.getPath());

         try {
            forward = this.performSynchro(mapping, form, request, response);
            session.setAttribute("com.adventnet.webclient.struts.action.SynchroAction.FORM", form);
            session.setAttribute("com.adventnet.webclient.struts.action.SynchroAction.FORWARD", forward);
            ActionErrors errors = (ActionErrors)request.getAttribute("org.apache.struts.action.ERROR");
            if (errors != null && !errors.isEmpty()) {
               this.saveToken(request);
            }

            session.setAttribute("com.adventnet.webclient.struts.action.SynchroAction.ERRORS", errors);
         } catch (IOException var14) {
            session.setAttribute("com.adventnet.webclient.struts.action.SynchroAction.EXCEPTION", var14);
            throw var14;
         } catch (ServletException var15) {
            session.setAttribute("com.adventnet.webclient.struts.action.SynchroAction.EXCEPTION", var15);
            throw var15;
         } finally {
            session.setAttribute("com.adventnet.webclient.struts.action.SynchroAction.COMPLETE", "true");
         }
      } else {
         boolean isComplete = "true".equals(session.getAttribute("com.adventnet.webclient.struts.action.SynchroAction.COMPLETE"));
         String m = (String)session.getAttribute("com.adventnet.webclient.struts.action.SynchroAction.MAPPING");
         if (isComplete && mapping.getPath().equals(m)) {
            Exception e = (Exception)session.getAttribute("com.adventnet.webclient.struts.action.SynchroAction.EXCEPTION");
            if (e != null) {
               if (e instanceof IOException) {
                  throw (IOException)e;
               }

               if (e instanceof ServletException) {
                  throw (ServletException)e;
               }
            }

            ActionForm f = (ActionForm)session.getAttribute("com.adventnet.webclient.struts.action.SynchroAction.FORM");
            if ("request".equals(mapping.getScope())) {
               request.setAttribute(mapping.getAttribute(), f);
            } else {
               session.setAttribute(mapping.getAttribute(), f);
            }

            this.saveErrors(request, (ActionErrors)session.getAttribute("com.adventnet.webclient.struts.action.SynchroAction.ERRORS"));
            forward = (ActionForward)session.getAttribute("com.adventnet.webclient.struts.action.SynchroAction.FORWARD");
         } else {
            forward = this.performInvalidToken(mapping, form, request, response);
         }
      }

      return forward;
   }

   protected abstract ActionForward performSynchro(ActionMapping var1, ActionForm var2, HttpServletRequest var3, HttpServletResponse var4) throws IOException, ServletException;

   protected ActionForward performInvalidToken(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
      return mapping.findForward("synchroError");
   }
}
