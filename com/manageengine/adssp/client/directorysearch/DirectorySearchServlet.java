package com.manageengine.adssp.client.directorysearch;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.directorysearch.DirectorySearchConstants;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.directorysearch.DirectorySearchListener;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class DirectorySearchServlet implements DirectorySearchConstants {
   private static Logger logger = Logger.getLogger(DirectorySearchServlet.class.getName());
   private static volatile DirectorySearchServlet instance = null;

   private DirectorySearchServlet() {
   }

   public static DirectorySearchServlet getInstance() {
      if (instance == null) {
         synchronized (DirectorySearchServlet.class) {
            if (instance == null) {
               instance = new DirectorySearchServlet();
            }
         }
      }

      return instance;
   }

   public void showResult(HttpServletRequest request, HttpServletResponse response) {
      request.setAttribute("SEARCH_ACTION", "showResult");
      this.execute(request, response);
   }

   public void execute(HttpServletRequest request, HttpServletResponse response) {
      String forwardPage = "ResultUnAuth";
      Long spId = 1L;
      JSONObject responseObject = new JSONObject();

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         boolean isModLicensed = LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate");
         if (!isModLicensed) {
            responseObject.put("ERROR", "LICENSE_ISSUE");
            throw new Exception("LICENSE_ISSUE");
         }

         DirectorySearchHandler dirSearchInstance = DirectorySearchHandler.getInstance();
         if (loginId != null && (!dirSearchInstance.isDirSearchEnabled(request, loginId) || !LicenseUtil.isUserLicensedForSSPR(loginId))) {
            responseObject.put("ERROR", "INVALID_ACCESS");
            throw new Exception("INVALID_ACCESS");
         }

         String requestParams = request.getParameter("REQUEST_PARAMS");
         if (requestParams != null) {
            JSONObject requestParamJSON = new JSONObject(requestParams);
            JSONObject filterParams = requestParamJSON.optJSONObject("FILTER_PARAMS");
            CommonUtil.setSessionInfo(request, requestParamJSON);
            if (requestParamJSON.has("ADMP_SESSION_LOGIN_ID")) {
               ArrayList adsspRoles = TechnicianUtil.getRolesForId(loginId);
               forwardPage = adsspRoles.contains("SelfService Portal") ? "ResultDU" : "ResultAU";
            }

            if ("ResultUnAuth".equals(forwardPage)) {
               String isUnAuthDSEnabled = DirectorySearchHandler.getInstance().getReqValues("SHOW_ON_LOGIN_PAGE", spId);
               String isUnAuth = request.getParameter("IS_UNAUTH");
               if ("false".equals(isUnAuth)) {
                  String fwdToUrl = "0".equals(isUnAuthDSEnabled) ? "/showLogin.cc" : "/unAuth/EmployeeSearch";
                  responseObject.put("FORWARD_TO_URL", fwdToUrl);
                  responseObject.put("FILTER_PARAMS", filterParams);
                  responseObject.put("FORWARD_TO_UNAUTH", true);
                  com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
                  return;
               }
            }

            responseObject.put("FORWARD_TO_UNAUTH", false);
            String action = filterParams.optString("action", null);
            String searchAction = (String)request.getAttribute("SEARCH_ACTION");
            if (searchAction != null) {
               action = searchAction;
            }

            DirectorySearchListener listener = (DirectorySearchListener)session.getAttribute("DirectorySearchListener");
            if (listener == null && action.equalsIgnoreCase("showResult")) {
               String fwdToUrl = "/showLogin.cc";
               responseObject.put("FORWARD_TO_URL", fwdToUrl);
               responseObject.put("FORWARD_TO_UNAUTH", true);
               com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
               return;
            }

            if (listener == null || action.equalsIgnoreCase("search")) {
               if (listener != null) {
                  listener.shutDownQueue();
               }

               listener = new DirectorySearchListener();
               listener.init(request);
               session.setAttribute("DirectorySearchListener", listener);
               session.setAttribute("FILTER_PARAMS", filterParams);
            }

            if (action.equalsIgnoreCase("showResult")) {
               JSONObject filterParamsInSession = (JSONObject)session.getAttribute("FILTER_PARAMS");
               if (filterParamsInSession != null && filterParams.has("FILTERED_OBJECT")) {
                  filterParamsInSession.put("FILTERED_OBJECT", filterParams.optString("FILTERED_OBJECT", null));
               }

               if (listener.isDataFetched(requestParamJSON)) {
                  requestParamJSON.put("IS_COMPLETELY_FETCHED", listener.isDataCompletelyFetched());
                  listener.setReportRows(requestParamJSON);
                  requestParamJSON.put("IS_PHOTO_ENABLED", DirectorySearchHandler.getInstance().isPhotoEnabled(1L));
                  filterParams = filterParamsInSession != null ? filterParamsInSession : filterParams;
               }
            } else if (action.equalsIgnoreCase("search")) {
               listener.start(requestParamJSON);
            }

            requestParamJSON.put("FILTER_PARAMS", filterParams);
            String genId = String.valueOf(listener.getGenerationId());
            requestParamJSON.put("GENERATION_ID", genId);
            requestParamJSON.remove("ADMP_SESSION_LOGIN_ID");
            requestParamJSON.remove("SESSION");
            responseObject = new JSONObject(requestParamJSON.toString());
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void processUnAuth(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
      String requestURI = request.getRequestURI();
      if (request.getUserPrincipal() != null) {
         if (ADSSPRoleHandler.isTechnician(AuthUtil.getUserCredential().getLoginId())) {
            response.sendRedirect(request.getContextPath() + "/authorization.do");
         } else {
            String routeToBeTraversed = "organization-chart";
            if (requestURI.endsWith("/unAuth/EmployeeSearch")) {
               routeToBeTraversed = "";
            }

            String filterParams = "";
            if (request.getParameter("FILTER_PARAMS") != null) {
               filterParams = URLEncoder.encode(request.getParameter("FILTER_PARAMS"));
            }

            response.sendRedirect(request.getContextPath() + "/webclient/index.html#/" + routeToBeTraversed + filterParams);
         }
      } else {
         request.getRequestDispatcher("/selfservice/index.html").forward(request, response);
      }
   }

   public void stopDirSearch(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
      try {
         HttpSession session = request.getSession();
         DirectorySearchListener listener = (DirectorySearchListener)session.getAttribute("DirectorySearchListener");
         if (listener != null) {
            logger.log(Level.INFO, "Searching Directory is stopped for generation id  " + listener.getGenerationId());
            DirectorySearchHandler.deleteSearchResultAudit(listener.getGenerationId());
            listener.shutDownQueue();
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }
}
