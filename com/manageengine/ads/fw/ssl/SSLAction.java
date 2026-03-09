package com.manageengine.ads.fw.ssl;

import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.util.FileActionHandler;
import java.io.IOException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class SSLAction extends DispatchAction {
   public ActionForward generateCSR(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SSLAPI servletAPI = SSLAPI.getInstance();
      return actionmapping.findForward(servletAPI.generateCSR(request, response));
   }

   public ActionForward applySelfSignedCertificate(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SSLAPI servletAPI = SSLAPI.getInstance();
      return actionmapping.findForward(servletAPI.applySelfSignedCertificate(request, response));
   }

   public ActionForward downloadCSR(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SSLAPI servletAPI = SSLAPI.getInstance();
      return actionmapping.findForward(servletAPI.downloadCSR(request, response));
   }

   public ActionForward addNewCertificate(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      return actionmapping.findForward(addNewCertificate(request, response, actionform, false));
   }

   public static String addNewCertificate(HttpServletRequest request, HttpServletResponse response, ActionForm actionform, boolean isServletRequest) throws IOException, JSONException {
      String type = request.getParameter("UPLOAD_TYPE");
      JSONObject uploadedFiles = new JSONObject();
      JSONObject requestParams = ServletRequestHandler.getRequestParameters(request);
      switch (type) {
         case "ZIP":
            JSONObject uploadedFile = FileActionHandler.getFileFromRequest(request, actionform, "ZIP");
            uploadedFiles.put("ZIP", uploadedFile);
            break;
         case "CERT_FILE":
            JSONArray ca = FileActionHandler.getFilesFromRequest(request, "CA_FILES");
            JSONObject certFile = FileActionHandler.getFileFromRequest(request, actionform, "CERT_FILE");
            uploadedFiles.put("CA_FILES", ca);
            uploadedFiles.put("CERT_FILE", certFile);
      }

      SSLAPI servletAPI = SSLAPI.getInstance();
      return servletAPI.addNewCertificate(request, response, requestParams, uploadedFiles);
   }

   public ActionForward applyCertificate(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SSLAPI servletAPI = SSLAPI.getInstance();
      return actionmapping.findForward(servletAPI.applyCertificate(request, response));
   }

   public ActionForward getSSLToolSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SSLAPI servletAPI = SSLAPI.getInstance();
      return actionmapping.findForward(servletAPI.getSSLToolSettings(request, response));
   }

   public ActionForward restartProduct(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SSLAPI servletAPI = SSLAPI.getInstance();
      return actionmapping.findForward(servletAPI.restartProduct(request, response));
   }
}
