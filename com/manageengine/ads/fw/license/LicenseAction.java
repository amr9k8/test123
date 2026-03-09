package com.manageengine.ads.fw.license;

import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.util.FileActionHandler;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class LicenseAction extends DispatchAction {
   public ActionForward loadLicenseStatus(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      LicenseAPI servletAPI = LicenseAPI.getInstance();
      return mapping.findForward(servletAPI.loadLicenseStatus(request, response));
   }

   public ActionForward getLicenseDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      LicenseAPI servletAPI = LicenseAPI.getInstance();
      return mapping.findForward(servletAPI.getLicenseDetails(request, response));
   }

   public ActionForward upgradeLicense(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      return mapping.findForward(this.upgradeLicense(request, response, form));
   }

   private String upgradeLicense(HttpServletRequest request, HttpServletResponse response, ActionForm form) throws Exception {
      JSONObject requestparams = ServletRequestHandler.getRequestParameters(request);
      JSONObject fileJson = FileActionHandler.getFileFromRequest(request, form, "LICENSE_FILE");
      LicenseAPI servletAPI = LicenseAPI.getInstance();
      return servletAPI.upgradeLicense(request, response, requestparams, fileJson);
   }

   public ActionForward applyComponentLicense(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      LicenseAPI servletAPI = LicenseAPI.getInstance();
      return mapping.findForward(servletAPI.applyComponentLicense(request, response));
   }
}
