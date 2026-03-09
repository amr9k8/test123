package com.manageengine.ads.fw.db.backup;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class AutoBackupAction extends DispatchAction {
   public ActionForward unspecified(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      AutoBackupAPI servletAPI = AutoBackupAPI.getInstance();
      return actionmapping.findForward(servletAPI.unspecified(request, response));
   }

   @Deprecated
   public ActionForward getBackupSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      AutoBackupAPI servletAPI = AutoBackupAPI.getInstance();
      return actionmapping.findForward(servletAPI.getBackupSettings(request, response));
   }

   public ActionForward getBackupDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      AutoBackupAPI servletAPI = AutoBackupAPI.getInstance();
      return mapping.findForward(servletAPI.getBackupDetails(request, response));
   }

   public ActionForward getBackupHistory(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      AutoBackupAPI servletAPI = AutoBackupAPI.getInstance();
      return mapping.findForward(servletAPI.getBackupHistory(request, response));
   }

   public ActionForward saveSchedulerSettings(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      AutoBackupAPI servletAPI = AutoBackupAPI.getInstance();
      return mapping.findForward(servletAPI.saveSchedulerSettings(request, response));
   }

   public ActionForward saveBackupScheduler(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      AutoBackupAPI servletAPI = AutoBackupAPI.getInstance();
      return mapping.findForward(servletAPI.saveBackupScheduler(request, response));
   }

   public ActionForward backupNow(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      AutoBackupAPI servletAPI = AutoBackupAPI.getInstance();
      return mapping.findForward(servletAPI.backupNow(request, response));
   }

   public ActionForward doBackup(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      AutoBackupAPI servletAPI = AutoBackupAPI.getInstance();
      return mapping.findForward(servletAPI.doBackup(request, response));
   }

   public static void doBackup() {
      AutoBackupHandler.doBackup(new JSONObject());
   }
}
