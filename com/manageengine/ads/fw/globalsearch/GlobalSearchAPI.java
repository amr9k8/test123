package com.manageengine.ads.fw.globalsearch;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.metrack.METrackerAdapter;
import com.manageengine.ads.fw.common.metrack.METrackerUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class GlobalSearchAPI {
   private static final Logger LOGGER = Logger.getLogger(GlobalSearchAPI.class.getName());
   private static volatile GlobalSearchAPI instance = null;

   public static GlobalSearchAPI getInstance() {
      if (instance == null) {
         synchronized (GlobalSearchAPI.class) {
            if (instance == null) {
               instance = new GlobalSearchAPI();
            }
         }
      }

      return instance;
   }

   public void getGlobalSearchData(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         ResourceBundle rb = I18N.getInstance().getBundle(request);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         JSONObject reqParams = new JSONObject(request.getParameter("params"));
         long productId = CommonUtil.getProductId();
         if (reqParams.optBoolean("isFreqSearch")) {
            Long userId = UserHandler.getUserId();
            GlobalSearchHandler gs = new GlobalSearchHandler();
            JSONObject favouriteList = gs.getFavoriteSearches(rb, userId, productId);
            responseBuilder.addKeyPair("favouriteList", favouriteList);
            requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
            return;
         }

         GlobalSearchHandler gs = new GlobalSearchHandler();
         JSONArray arr = gs.getGlobalSearchData(request);
         responseBuilder.addKeyPair("treeList", arr);
         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
         JSONObject details = new JSONObject(requestHandler.getRequestParameter("params"));
         this.trackGlobalSearchUsage(details);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in getting Global Search data", (Throwable)var12);
      }
   }

   public void updateFavourites(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         JSONObject reqParams = new JSONObject(request.getParameter("params"));
         Long userId = UserHandler.getUserId();
         GlobalSearchHandler globalSearchHandler = new GlobalSearchHandler();
         globalSearchHandler.updateFavoritesSearch(reqParams, userId);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
         JSONObject details = new JSONObject(requestHandler.getRequestParameter("params"));
         details.put("EVENT_TYPE", "ONCLICK_RESULT");
         this.trackGlobalSearchUsage(details);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in updating favourites data for Global Search", (Throwable)var9);
      }
   }

   public void trackGlobalSearchUsage(JSONObject details) {
      METrackerUtil.updateDetailsInMETracker(METrackerAdapter.Modules.GLOBAL_SEARCH, details);
   }
}
