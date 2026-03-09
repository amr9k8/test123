package com.manageengine.ads.fw.onpremise.passwordpolicy;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.onpremise.audit.AuditInterface;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import java.io.IOException;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class PasswordPolicyAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static PasswordPolicyAPI instance = null;

   private PasswordPolicyAPI() {
   }

   public static PasswordPolicyAPI getInstance() {
      if (instance == null) {
         synchronized (PasswordPolicyAPI.class) {
            instance = new PasswordPolicyAPI();
         }
      }

      return instance;
   }

   public void setPasswordPolicy(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler clientRequestHandler = new ClientRequestHandler(request, response);
      clientRequestHandler.setContentType(ResponseType.APPLICATIONJSON);
      String requestParameter = clientRequestHandler.getRequestParameter("request");
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         if (requestParameter == null) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         } else {
            JSONObject policy = new JSONObject(requestParameter);
            PasswordPolicyHandler.setPasswordPolicy(policy, responseBuilder);
            JSONObject auditData = new JSONObject();
            auditData.put("MODULE_NAME", "PASSWORD_POLICY");
            auditData.put("ACTION_TYPE", "UPDATED");
            ResourceBundle rb = I18N.getInstance().getBundle();
            auditData.put("MESSAGE", rb.getString("ads.logon.password_policy.updated"));
            AuditInterface auditClass = ADSObjectBuilder.getInstance().getAuditImpl();
            auditClass.updateAuditDetails("PASSWORD_POLICY", request, auditData);
         }
      } catch (BaseStatusCode var10) {
         logger.log(Level.SEVERE, " ", (Throwable)var10);
         responseBuilder.setStatus(var10);
      } catch (JSONException var11) {
         logger.log(Level.SEVERE, " ", (Throwable)var11);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      } catch (Exception var12) {
         logger.log(Level.SEVERE, " ", (Throwable)var12);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7432));
      }

      clientRequestHandler.writeResponse(responseBuilder.resolveStatusMsg(clientRequestHandler.getLocale()).getResponse());
   }

   public void getPasswordPolicy(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler clientRequestHandler = new ClientRequestHandler(request, response);
      clientRequestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      logger.log(Level.FINEST, "Fetching password policy");

      try {
         PasswordPolicyHandler.getPasswordPolicy(responseBuilder);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, " ", (Throwable)var6);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7432));
      }

      clientRequestHandler.writeResponse(responseBuilder.resolveStatusMsg(clientRequestHandler.getLocale()).getResponse());
   }
}
