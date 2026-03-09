package com.manageengine.ads.fw.globalsearch;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

@Deprecated
public class GlobalSearchAction extends DispatchAction {
   public ActionForward updateFavourites(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      GlobalSearchAPI servletAPI = GlobalSearchAPI.getInstance();
      servletAPI.updateFavourites(request, response);
      return mapping.findForward(null);
   }

   public ActionForward getGlobalSearchData(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      GlobalSearchAPI servletAPI = GlobalSearchAPI.getInstance();
      servletAPI.getGlobalSearchData(request, response);
      return mapping.findForward(null);
   }
}
