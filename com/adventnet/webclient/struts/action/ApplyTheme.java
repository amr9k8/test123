package com.adventnet.webclient.struts.action;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

public class ApplyTheme extends Action {
   public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      String theme = request.getParameter("theme");
      request.getSession().setAttribute("currentTheme", theme);
      String referer = request.getHeader("referer");
      return referer != null ? new ActionForward(referer, true) : null;
   }
}
