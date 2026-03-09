package com.manageengine.ads.fw.common.reports.servlet;

import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.reports.handler.FavReportsHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class FavReportsServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(FavReportsServlet.class.getName());

   protected void doPost(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(req, res);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      int status = 65535;
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      String request = requestHandler.getRequestParameter("request");
      if (request != null) {
         try {
            JSONObject reqJSONObject = new JSONObject(request);
            String operation = reqJSONObject.optString("OPERATION", null);
            switch (operation) {
               case "GET_FAV_DEF_STATUS":
                  status = FavReportsHandler.getFavDefStatus(requestHandler.getUserID(), reqJSONObject, responseBuilder);
                  break;
               case "GET_FAVORITES":
                  status = FavReportsHandler.getFavorites(requestHandler.getUserID(), responseBuilder);
                  break;
               case "ADD_FAVORITE":
                  status = FavReportsHandler.addFavorite(requestHandler.getUserID(), reqJSONObject);
                  break;
               case "REMOVE_FAVORITE":
                  status = FavReportsHandler.removeFavorite(requestHandler.getUserID(), reqJSONObject);
                  break;
               case "SET_DEFAULT":
                  status = FavReportsHandler.setDefault(requestHandler.getUserID(), reqJSONObject);
                  break;
               case "REMOVE_DEFAULT":
                  status = FavReportsHandler.removeDefault(requestHandler.getUserID(), reqJSONObject);
            }

            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(status));
         } catch (JSONException var11) {
            LOGGER.log(Level.SEVERE, "Exception occurred at FavReportsServlet", (Throwable)var11);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         } catch (DataAccessException var12) {
            LOGGER.log(Level.SEVERE, "Exception occurred at FavReportsServlet", (Throwable)var12);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
         } catch (BaseStatusCode var13) {
            LOGGER.log(Level.SEVERE, "Exception occurred at FavReportsServlet", (Throwable)var13);
            responseBuilder.setStatus(var13);
         } catch (Exception var14) {
            LOGGER.log(Level.SEVERE, "Exception occurred at FavReportsServlet", (Throwable)var14);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         }
      } else {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }
}
