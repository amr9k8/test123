package com.adventnet.sym.adsm.common.webclient;

import com.adventnet.sym.adsm.common.server.admin.SearchProfileHandler;
import com.adventnet.sym.adsm.common.webclient.util.ClientUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import java.util.Hashtable;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class UnAuthUtilAction extends DispatchAction {
   public ActionForward saveApplicationVariables(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      try {
         String variableName = request.getParameter("variableName");
         String variableValue = request.getParameter("variableValue");
         if (variableValue != null) {
            ADSMPersUtil.updateSyMParameter(variableName, variableValue);
            ClientUtil.setStatusXMLElement(response, "Success", "DB Values updated.");
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return null;
   }

   public ActionForward populateEmpSearch(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      String forward = null;

      try {
         String criteria = request.getParameter("criteria");
         Long spId = 1L;
         Long isSPEnOnLogonPage = 0L;
         Boolean isSPEnabled = SearchProfileHandler.getInstance().isSearchProfileEnabled(spId);
         if (isSPEnabled) {
            String[] tabs = SearchProfileHandler.supportedObjClass;
            String[] tabText = SearchProfileHandler.supportedObjTxt;
            Hashtable props = SearchProfileHandler.getInstance().getSearchProfileDetails(spId);
            isSPEnOnLogonPage = new Long((String)props.get("SHOW_ON_LOGIN_PAGE"));
            if ("AnonymousAccess".equalsIgnoreCase(criteria) && isSPEnOnLogonPage.equals(1L) || "AuthenticatedAccess".equalsIgnoreCase(criteria)) {
               forward = "SearchField";
               request.setAttribute("ES_TABS", tabs);
               request.setAttribute("ES_TABTEXT", tabText);
               request.setAttribute("ES_PROPS", props);
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return mapping.findForward(forward);
   }
}
