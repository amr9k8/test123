package com.manageengine.idmf.fw.authentication;

import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.net.URL;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class LoginValidationServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(LoginValidationServlet.class.getName());
   private static final String LOGIN_NAME = "LOGIN_NAME";
   private static final String LOGIN_COOKIE_NAME = "_idm_loginname";

   protected void doPost(HttpServletRequest req, HttpServletResponse resp) {
      JSONObject requestJSON = IDMCommonUtil.convertRequestToJSON(req);
      String loginName = requestJSON.getString("LOGIN_NAME");
      Cookie cookie = new Cookie("_idm_loginname", loginName);
      cookie.setPath("/");
      cookie.setSecure(true);
      cookie.setHttpOnly(true);
      cookie.setMaxAge(120);

      try {
         URL url = new URL(IDMAuthenticationUtil.getServiceUrl());
         cookie.setDomain(url.getHost());
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting service URL :: " + var8.getMessage(), (Throwable)var8);
      }

      String loginRedirectUrl = IDMAuthenticationUtil.getBaseLoginRedirectUrl(loginName, true);
      resp.addCookie(cookie);
      JSONObject response = new JSONObject().put("REDIRECT_URL", loginRedirectUrl);
      JSONAPIUtil.setResponseJSON(resp, response);
   }
}
