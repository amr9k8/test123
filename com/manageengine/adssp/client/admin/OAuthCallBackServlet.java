package com.manageengine.adssp.client.admin;

import com.manageengine.ads.fw.util.CommonUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class OAuthCallBackServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(OAuthCallBackServlet.class.getName());

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
      Long productId = CommonUtil.getProductId("ManageEngine ServiceDesk Plus Cloud");
      String error = request.getParameter("error");
      if (CommonUtil.getProductParamValue(productId, "SDP_CLOUD_URL_STATE").equalsIgnoreCase(request.getParameter("state"))) {
         CommonUtil.removeProductParam(productId, "SDP_CLOUD_URL_STATE");
         if (error == null) {
            CommonUtil.setProductParamValue(productId.toString(), "AUTH_TOKEN", request.getParameter("code"));
            CommonUtil.setProductParamValue(productId.toString(), "AUTH_DC", request.getParameter("location").toUpperCase());
            LOGGER.log(Level.INFO, "IntegrationHandler :: sdpCloudCheckAuthStatus :: AUTHORIZATION_TOKEN received successfully");
         } else {
            LOGGER.log(Level.INFO, "IntegrationHandler :: sdpCloudCheckAuthStatus :: error occurred while authorization :: " + request.getParameter("error"));
            CommonUtil.setProductParamValue(productId.toString(), "SDP_CLOUD_ERROR", error.equals("access_denied") ? "adssp.common.error.access_denied" : error);
         }
      } else {
         LOGGER.log(Level.INFO, "IntegrationHandler :: sdpCloudCheckAuthStatus :: error occurred while authorization :: received mismatch state");
         CommonUtil.setProductParamValue(productId.toString(), "SDP_CLOUD_ERROR", "adssp.admin.integration.sdp_cloud.invalid_authorization_code_or_dc");
      }

      response.setContentType("text/html");
      response.getWriter().println("<script>window.close();</script>");
   }
}
