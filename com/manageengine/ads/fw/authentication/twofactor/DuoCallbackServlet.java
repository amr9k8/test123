package com.manageengine.ads.fw.authentication.twofactor;

import com.manageengine.ads.fw.util.CommonUtil;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class DuoCallbackServlet extends HttpServlet {
   private static Logger logger = Logger.getLogger("ADSLogger");

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         String loginName = null;
         String domainName = null;
         HttpSession session = request.getSession();
         JSONObject duoProps = (JSONObject)session.getAttribute("TFA_DUO_AUTHENTICATOR");
         if (session.getAttribute("ADS_SESSION_LOGIN_ID") != null) {
            Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            loginName = prop.getProperty("NAME");
            domainName = prop.getProperty("DOMAINNAME");
         } else {
            loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
            domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
         }

         if (loginName == null || domainName == null) {
            throw new Exception("ads.restapi.error.tech_mgmt.user_not_authorized");
         }

         if (duoProps != null) {
            duoProps.put("IS_DUO_CALLBACK_RECEIVED", true);
            duoProps.put("DUO_SESSION_STATE_RECEIVED", request.getParameter("state"));
            duoProps.put("DUO_CODE", request.getParameter("duo_code"));
         } else {
            logger.log(Level.SEVERE, "Exception in DuoCallback : DuoProps is null");
         }

         response.setContentType("text/html");
         String html = "<script>";
         html = html + "if(window.opener!=null)";
         html = html + "window.close();";
         html = html + "</script>";
         PrintWriter PW = null;
         PW = response.getWriter();
         PW.write(html);
         PW.close();
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in DuoCallback : ", (Throwable)var9);
      }
   }
}
