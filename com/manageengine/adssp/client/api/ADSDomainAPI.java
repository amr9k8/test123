package com.manageengine.adssp.client.api;

import com.adventnet.sym.adsm.common.webclient.api.ADSDomainImpl;
import com.manageengine.adssp.server.domain.DomainHandler;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSDomainAPI extends DispatchAction {
   private static Logger logger = Logger.getLogger(ADSDomainAPI.class.getName());
   private static volatile ADSDomainAPI instance = null;

   public static ADSDomainAPI getInstance() {
      if (instance == null) {
         synchronized (ADSDomainAPI.class) {
            if (instance == null) {
               instance = new ADSDomainAPI();
            }
         }
      }

      return instance;
   }

   public static ActionForward getDomains(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseJSONObject = new JSONObject();

      try {
         JSONArray allDomainDetails = new ADSDomainImpl().getAllDomainDetails(null, false);
         responseJSONObject.put("DOMAINS", allDomainDetails);
         responseJSONObject.put("STATUS", "SUCCESS");
      } catch (Exception var6) {
         responseJSONObject.put("STATUS", "FAILURE");
         responseJSONObject.put("ERROR_MSG", "FAILURE_IN_SERVER");
      }

      request.setAttribute("RESPONSE", responseJSONObject.toString());
      return mapping.findForward("success");
   }

   public static ActionForward updateDomainCredential(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONArray domainList = new JSONArray(request.getParameter("DOMAINS"));
      JSONObject domainUpdateStatus = DomainHandler.updateDomainCredential(domainList);
      request.setAttribute("RESPONSE", domainUpdateStatus.toString());
      return mapping.findForward("success");
   }
}
