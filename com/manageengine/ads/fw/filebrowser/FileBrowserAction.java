package com.manageengine.ads.fw.filebrowser;

import java.io.PrintWriter;
import java.net.URLDecoder;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONArray;
import org.json.JSONObject;

public class FileBrowserAction extends DispatchAction {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public ActionForward getDirectoryFolders(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse resp) {
      try {
         JSONObject inputJSONObject = new JSONObject(URLDecoder.decode(request.getParameter("req"), "utf-8"));
         resp.setContentType("application/json;charset=utf-8");
         PrintWriter out = resp.getWriter();
         String adminUserName = URLDecoder.decode(inputJSONObject.get("adminUserName").toString(), "UTF-8");
         String adminPassword = URLDecoder.decode(inputJSONObject.get("adminPassword").toString(), "UTF-8");
         String deviceName = URLDecoder.decode(inputJSONObject.get("deviceName").toString(), "UTF-8");
         String urlToSearch = URLDecoder.decode(inputJSONObject.get("urlToSearch").toString(), "UTF-8");
         Boolean needFile = (Boolean)inputJSONObject.get("needFile");
         JSONObject status = null;
         if (adminUserName.isEmpty() && adminPassword.isEmpty()) {
            JSONArray drivesList = inputJSONObject.getJSONArray("drivesList");
            status = FileBrowserHandler.getLocalFolders(urlToSearch, needFile, drivesList);
         } else {
            status = FileBrowserHandler.getFolders(deviceName, urlToSearch, needFile, adminUserName, adminPassword);
         }

         out.println(status.toString());
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception in FileBrowserAction : getDirectoryFolders() : " + var14.getMessage());
      }

      return null;
   }
}
