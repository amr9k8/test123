package com.manageengine.ads.fw.servlet;

import com.manageengine.ads.fw.authentication.ADSProductAuthenticator;
import com.manageengine.ads.fw.integration.GetProductVersionAPI;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class GetProductVersion extends HttpServlet {
   private static Logger out = Logger.getLogger("ADSLogger");

   public void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      new JSONObject();

      try {
         String userName = request.getParameter("USERNAME");
         String password = request.getParameter("PASSWORD");

         try {
            isUserAuthenticated(request);
            GetProductVersionAPI.getInstance().getProductVersion(request, response);
         } catch (Exception var8) {
            if (userName != null && password != null) {
               JSONObject error = new JSONObject(var8.getMessage());
               CommonUtil.setResponseJSON(response, error);
            } else {
               String errorCode = new JSONObject(var8.getMessage()).optString("ERROR_CODE", null);
               CommonUtil.setResponseText(response, errorCode);
            }
         }
      } catch (Exception var9) {
         out.log(Level.INFO, " ", (Throwable)var9);
      }
   }

   private static void isUserAuthenticated(HttpServletRequest request) throws Exception {
      String userName = request.getParameter("USERNAME");
      String clientHost = request.getRemoteAddr();
      if (userName != null && !userName.equalsIgnoreCase("")) {
         String password = request.getParameter("PASSWORD");
         String domainName = CommonUtil.getApplicationDomainName();
         if (request.getParameter("isProductUser") != null && !Boolean.parseBoolean(request.getParameter("isProductUser"))) {
            domainName = request.getParameter("domainName");
         }

         String authenticatorClass = CommonUtil.getProductParamValue("PRODUCT_AUTHENTICATION_CLASS");
         ADSProductAuthenticator authenticator = authenticatorClass == null
            ? new ADSProductAuthenticator()
            : (ADSProductAuthenticator)Class.forName(authenticatorClass).newInstance();
         if (!authenticator.isSuperAdmin(userName, password, domainName, false)) {
            throw new Exception(ADSErrorHandler.getErrorObject("00004000").toString());
         }
      } else if (!CommonUtil.isSameHost(clientHost) || ProxyUtil.isForwardedRequest(request)) {
         throw new Exception(ADSErrorHandler.getErrorObject("00007").toString());
      }
   }
}
