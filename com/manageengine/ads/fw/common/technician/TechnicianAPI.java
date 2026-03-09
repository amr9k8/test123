package com.manageengine.ads.fw.common.technician;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.user.UserHandler;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class TechnicianAPI {
   private static final Logger LOGGER = Logger.getLogger(TechnicianAPI.class.getName());
   private static volatile TechnicianAPI instance = null;

   private TechnicianAPI() {
   }

   public static TechnicianAPI getInstance() {
      if (instance == null) {
         synchronized (TechnicianAPI.class) {
            if (instance == null) {
               instance = new TechnicianAPI();
            }
         }
      }

      return instance;
   }

   public String getTechnicians(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new TechnicianAPI.TechnicianRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            if (UserHandler.isAdmin()) {
               TechnicianHandler technicianSelectorHandler = new TechnicianHandler();
               boolean includeCurrentUser = true;
               if (this.reqJSONObject.has("includeCurrentUser")) {
                  includeCurrentUser = this.reqJSONObject.getBoolean("includeCurrentUser");
               }

               this.responseBuilder.setResponse(technicianSelectorHandler.getUsers(this.reqJSONObject.getLong("GROUP_ID"), includeCurrentUser));
               this.status = 0;
            } else {
               this.status = 7426;
            }
         }
      }).getResult();
   }

   public String getSuggestion(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new TechnicianAPI.TechnicianRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            if (UserHandler.isAdmin()) {
               TechnicianHandler technicianSelectorHandler = new TechnicianHandler();
               this.responseBuilder.setResponse(technicianSelectorHandler.getContactSuggestion(this.reqJSONObject.getString("SEARCH_VALUE")));
               this.status = 0;
            } else {
               this.status = 7426;
            }
         }
      }).getResult();
   }

   abstract class TechnicianRequestHandler {
      ClientRequestHandler requestHandler;
      ResponseBuilder responseBuilder;
      int status = 65535;
      JSONObject reqJSONObject;

      TechnicianRequestHandler(HttpServletRequest req, HttpServletResponse res) {
         this.requestHandler = new ClientRequestHandler(req, res);
         this.requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         this.responseBuilder = new ResponseBuilder();
         String request = this.requestHandler.getRequestParameter("request");
         if (request != null) {
            this.reqJSONObject = new JSONObject(request);
         }
      }

      abstract void execute() throws Exception;

      public String getResult() throws IOException {
         try {
            this.execute();
            this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(this.status));
         } catch (BaseStatusCode var2) {
            this.responseBuilder.setStatus(var2);
         } catch (JSONException var3) {
            TechnicianAPI.LOGGER.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
            this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         } catch (Exception var4) {
            TechnicianAPI.LOGGER.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
            this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
         }

         this.requestHandler.writeResponse(this.responseBuilder.resolveStatusMsg(this.requestHandler.getLocale()).getResponse());
         return null;
      }
   }
}
