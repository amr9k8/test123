package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.adventnet.sym.adsm.common.webclient.api.selfservice.changepassword.ChangePasswordConstants;
import com.adventnet.sym.adsm.common.webclient.selfservice.implementation.UserMustChangePwdImpl;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class UserMustChangePwd extends DispatchAction implements ChangePasswordConstants {
   public ActionForward view(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      String oldPassword = request.getParameter("oldPassword");
      UserMustChangePwdImpl umcpImpl = new UserMustChangePwdImpl();
      umcpImpl.fillRequest(request, responseObj);
      request.setAttribute("RESPONSE", responseObj);
      request.setAttribute("OLD_PWD", oldPassword);
      return mapping.findForward("page");
   }

   public ActionForward changePassword(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      UserMustChangePwdImpl umcpImpl = new UserMustChangePwdImpl();
      JSONObject responseObj = umcpImpl.changePassword(request, response);
      request.setAttribute("RESPONSE", responseObj);
      return mapping.findForward("authroization");
   }
}
