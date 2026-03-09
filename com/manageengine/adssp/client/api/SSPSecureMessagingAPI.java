package com.manageengine.adssp.client.api;

import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.security.SecurityHandler;
import java.io.PrintWriter;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class SSPSecureMessagingAPI extends DispatchAction {
   private static Logger logger = Logger.getLogger(SSPSecureMessagingAPI.class.getName());

   public static ActionForward getEncryptionKey(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (LogonAgentUtils.isDeprecatedAPIsRestricted()) {
         response.sendError(403);
         return mapping.findForward(null);
      } else {
         PrintWriter out = response.getWriter();
         JSONObject encrypDetails = SecurityHandler.generateServerRSAKey();
         String encryptedAgentUID = request.getParameter("encryptedUID");
         String agentPublicKey = request.getParameter("APUB");
         String encryptedUIDHash = SecurityHandler.getEncryptedRSAText(encryptedAgentUID, encrypDetails.optString("PRIVATE_KEY"), 1);
         String encryptedServerPublicKey = SecurityHandler.getEncryptedRSAText(encrypDetails.optString("PUBLIC_KEY"), agentPublicKey, 0);
         out.println(
            "UNIQUE_ID="
               + encrypDetails.optString("UNIQUE_ID")
               + "||encryptedUIDHash="
               + encryptedUIDHash
               + "||encryptedServerPublicKey="
               + encryptedServerPublicKey
               + "||"
         );
         return mapping.findForward(null);
      }
   }
}
