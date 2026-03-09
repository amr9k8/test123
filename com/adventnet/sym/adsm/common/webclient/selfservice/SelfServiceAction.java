package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.adventnet.sym.adsm.common.server.util.UserUtil;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class SelfServiceAction extends DispatchAction {
   private static Logger logger = Logger.getLogger(SelfServiceAction.class.getName());

   public ActionForward view(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      return mapping.findForward("UserDisclaimer");
   }

   public ActionForward updateUserDislaimer(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      request.setAttribute("disclaimerStatus", "success");
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      UserUtil.updateUserDislaimerStatus(loginId, true);
      return mapping.findForward("UserDisclaimer");
   }

   public static enum RELATIONAL_OPERATORS {
      EQUALS,
      NOT_EQUALS,
      CONTAINS,
      NOT_CONTAINS,
      STARTS_WITH,
      ENDS_WITH;
   }
}
