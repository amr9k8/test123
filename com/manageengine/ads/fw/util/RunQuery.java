package com.manageengine.ads.fw.util;

import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class RunQuery extends DispatchAction {
   private static String mTCall = "mTCall";
   private static Logger logger = Logger.getLogger("ADSLogger");

   public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         if (request.getParameterMap().containsKey(mTCall)) {
            String methodName = request.getParameter(mTCall);
            this.dispatchMethod(mapping, form, request, response, methodName);
         } else {
            String methodName = "unspecified";
            this.dispatchMethod(mapping, form, request, response, methodName);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "error " + var6);
      }

      return mapping.findForward("page");
   }

   public ActionForward unspecified(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      RunQueryAPI servletAPI = RunQueryAPI.getInstance();
      return mapping.findForward(servletAPI.unspecified(request, response));
   }

   public ActionForward executeRunQuery(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      RunQueryAPI servletAPI = RunQueryAPI.getInstance();
      return mapping.findForward(servletAPI.executeRunQuery(request, response));
   }

   public ActionForward getMachineDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      RunQueryAPI servletAPI = RunQueryAPI.getInstance();
      return mapping.findForward(servletAPI.getMachineDetails(request, response));
   }

   public ActionForward createHeapDump(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      RunQueryAPI servletAPI = RunQueryAPI.getInstance();
      return mapping.findForward(servletAPI.createHeapDump(request, response));
   }

   public ActionForward createThreadDump(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      RunQueryAPI servletAPI = RunQueryAPI.getInstance();
      return mapping.findForward(servletAPI.createThreadDump(request, response));
   }

   public ActionForward getLog(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      RunQueryAPI servletAPI = RunQueryAPI.getInstance();
      return mapping.findForward(servletAPI.getLog(request, response));
   }

   public ActionForward getRunQueryStatus(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      RunQueryAPI servletAPI = RunQueryAPI.getInstance();
      return mapping.findForward(servletAPI.getRunQueryStatus(request, response));
   }
}
