package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.sym.adsm.common.server.admin.SearchProfileHandler;
import java.util.Hashtable;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class UnAuthUtilAction extends DispatchAction {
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
            Hashtable props = SearchProfileHandler.getInstance().getSearchProfileDetails(1L);
            isSPEnOnLogonPage = new Long((String)props.get("SHOW_ON_LOGIN_PAGE"));
            if ((!"AnonymousAccess".equalsIgnoreCase(criteria) || !isSPEnOnLogonPage.equals(1L)) && !"AuthenticatedAccess".equalsIgnoreCase(criteria)) {
               if ("EmbedSearch".equalsIgnoreCase(criteria)) {
                  forward = "SearchField";
                  request.setAttribute("ES_TABS", tabs);
                  request.setAttribute("ES_TABTEXT", tabText);
                  request.setAttribute("ES_PROPS", props);
                  request.setAttribute("prop", request.getParameter("prop"));
               }
            } else {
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
