package com.manageengine.ads.fw.common.delegation.role;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class RolesAPI {
   private static RolesAPI instance = null;

   public static synchronized RolesAPI getInstance() {
      if (instance == null) {
         instance = new RolesAPI();
      }

      return instance;
   }

   public void getUserRoleDetails(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(req, resp);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      String request = requestHandler.getRequestParameter("request");
      ResponseBuilder responseBuilder = new ResponseBuilder();
      if (request != null) {
         try {
            JSONObject reqJsonObject = new JSONObject(request);
            String info = reqJsonObject.getString("REQUESTED_INFO");
            switch (info) {
               case "GET_USER_ACTIONS":
                  responseBuilder.setResponse(RoleHandler.getAllActions());
                  long roleId = reqJsonObject.optLong("ROLE_ID", -1L);
                  if (roleId != -1L) {
                     responseBuilder.addKeyPair("ROLE_INFO", RoleHandler.getRole(roleId));
                  }
                  break;
               case "GET_ROLE_INFO":
                  responseBuilder.setResponse(RoleHandler.getRole(reqJsonObject.getLong("ROLE_ID")));
                  break;
               case "GET_ASSOCIATED_TECHS":
                  responseBuilder.setResponse(RoleHandler.getAssociatedTechs(reqJsonObject.getLong("ROLE_ID")));
                  break;
               case "GET_AVAILABLE_ROLES":
                  responseBuilder.setResponse(RoleHandler.getAllRoles());
                  break;
               default:
                  throw BaseStatusCode.getBaseStatusCode(7427);
            }
         } catch (BaseStatusCode var12) {
            responseBuilder.setStatus(var12);
         } catch (Exception var13) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         }
      } else {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }

   public void userRoleActions(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(req, resp);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      String request = requestHandler.getRequestParameter("request");
      ResponseBuilder responseBuilder = new ResponseBuilder();
      if (request != null) {
         try {
            boolean requestStatus = false;
            JSONObject reqJsonObject = new JSONObject(request);
            reqJsonObject.put("LOCALE", requestHandler.getLocale());
            String operation = reqJsonObject.getString("OPERATION");
            switch (operation) {
               case "CREATE_NEW_ROLE":
                  requestStatus = RoleHandler.createRole(reqJsonObject);
                  break;
               case "UPDATE_ROLE":
                  requestStatus = RoleHandler.modifyRole(reqJsonObject);
                  break;
               case "COPY_ROLE":
                  requestStatus = RoleHandler.copyRole(reqJsonObject);
                  break;
               case "DELETE_ROLE":
                  requestStatus = RoleHandler.deleteRole(reqJsonObject.getLong("ROLE_ID"));
            }

            if (requestStatus) {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            } else {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
               String statusMsg = reqJsonObject.optString("eSTATUS", null);
               if (statusMsg != null) {
                  responseBuilder.setCustomStatusMsg(statusMsg);
               }
            }
         } catch (Exception var11) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         }
      } else {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }
}
