package com.manageengine.ads.fw.sso;

import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.util.FileActionHandler;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class ADSSAMLAction extends DispatchAction {
   public ActionForward getSAMLSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSSAMLAPI servletAPI = ADSSAMLAPI.getInstance();
      return actionmapping.findForward(servletAPI.getSAMLSettings(request, response));
   }

   public ActionForward saveSAMLConfig(ActionMapping actionmapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      return actionmapping.findForward(this.saveSAMLConfig(request, response, form, false));
   }

   public String saveSAMLConfig(HttpServletRequest request, HttpServletResponse response, ActionForm form, boolean isServletRequest) throws Exception {
      try {
         JSONObject requestParams = ServletRequestHandler.getRequestParameters(request);
         JSONObject fileJson = FileActionHandler.getFileFromRequest(request, form, "logoimage");
         ADSSAMLAPI servletAPI = ADSSAMLAPI.getInstance();
         return servletAPI.saveSAMLConfig(request, response, requestParams, fileJson);
      } catch (Exception var8) {
         var8.printStackTrace();
         return null;
      }
   }

   public ActionForward updateSAMLSettings(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSSAMLAPI servletAPI = ADSSAMLAPI.getInstance();
      return mapping.findForward(servletAPI.updateSAMLSettings(request, response));
   }

   public ActionForward downloadSPMetadata(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ADSSAMLAPI servletAPI = ADSSAMLAPI.getInstance();
      return mapping.findForward(servletAPI.downloadSPMetadata(request, response));
   }

   public ActionForward downloadSPX509Cert(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSSAMLAPI servletAPI = ADSSAMLAPI.getInstance();
      return mapping.findForward(servletAPI.downloadSPX509Cert(request, response));
   }

   public ActionForward downloadEncSelfSignedCert(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSSAMLAPI servletAPI = ADSSAMLAPI.getInstance();
      return mapping.findForward(servletAPI.downloadEncSelfSignedCert(request, response));
   }

   public ActionForward regenerateSPX509Cert(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSSAMLAPI servletAPI = ADSSAMLAPI.getInstance();
      return mapping.findForward(servletAPI.regenerateSPX509Cert(request, response));
   }

   public ActionForward validateCACert(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestParams = ServletRequestHandler.getRequestParameters(request);
      JSONObject fileJson = FileActionHandler.getFileFromRequest(request, form, "uploadCASignedCert");
      ADSSAMLAPI servletAPI = ADSSAMLAPI.getInstance();
      return mapping.findForward(servletAPI.validateCACert(request, response, requestParams, fileJson));
   }
}
