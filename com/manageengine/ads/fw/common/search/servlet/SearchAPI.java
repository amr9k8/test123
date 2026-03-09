package com.manageengine.ads.fw.common.search.servlet;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.search.SearchHandler;
import com.manageengine.ads.fw.common.search.SearchRequest;
import com.manageengine.ads.fw.common.search.handlers.FieldSelectionHandler;
import com.manageengine.ads.fw.common.search.handlers.SaveSearchHandler;
import com.manageengine.ads.fw.common.search.util.SavedSearchUtil;
import com.manageengine.ads.fw.common.search.util.SearchUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class SearchAPI {
   private static final Logger LOGGER = Logger.getLogger(SearchAPI.class.getName());
   private static volatile SearchAPI instance = null;

   private SearchAPI() {
   }

   public static SearchAPI getInstance() {
      if (instance == null) {
         synchronized (SearchAPI.class) {
            if (instance == null) {
               instance = new SearchAPI();
            }
         }
      }

      return instance;
   }

   public String getTableData(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new SearchAPI.SearchRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            SearchRequest searchRequest = new SearchRequest(this.reqJSONObject, this.httpServletRequest, 1);
            JSONObject response = new SearchHandler().handle(searchRequest);
            this.responseBuilder.setResponse(response);
         }
      }).getResult();
   }

   public String getGraphData(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new SearchAPI.SearchRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            SearchRequest searchRequest = new SearchRequest(this.reqJSONObject, this.httpServletRequest, 2);
            JSONObject response = new SearchHandler().handle(searchRequest);
            this.responseBuilder.setResponse(response);
         }
      }).getResult();
   }

   public String getTopLeast(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new SearchAPI.SearchRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            SearchRequest searchRequest = new SearchRequest(this.reqJSONObject, this.httpServletRequest, 3);
            JSONObject response = new SearchHandler().handle(searchRequest);
            this.responseBuilder.setResponse(response);
         }
      }).getResult();
   }

   public String getInitialData(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new SearchAPI.SearchRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            JSONObject response = SearchUtil.getInitialData();
            this.responseBuilder.setResponse(response);
         }
      }).getResult();
   }

   public String saveSearch(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new SearchAPI.SearchRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            SearchUtil.restrictGuest();
            JSONObject inputs = this.reqJSONObject.getJSONObject("INPUTS");
            SaveSearchHandler saveSearchHandler = new SaveSearchHandler();
            saveSearchHandler.saveSearch(inputs);
            this.responseBuilder.addKeyPair("SAVED_SEARCHES", saveSearchHandler.getAllSavedSearch());
         }
      }).getResult();
   }

   public String deleteSearch(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new SearchAPI.SearchRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            SearchUtil.restrictGuest();
            SaveSearchHandler saveSearchHandler = new SaveSearchHandler();
            saveSearchHandler.deleteSavedSearch(this.reqJSONObject.getLong("SID"), this.reqJSONObject.getString("TYPE"));
            this.responseBuilder.addKeyPair("SAVED_SEARCHES", saveSearchHandler.getAllSavedSearch());
            if (this.reqJSONObject.getString("TYPE").equals("SavedSearch")) {
               this.responseBuilder.setCustomStatusMsg("ads_search_ss_save_successmsg_deleted_successfully");
            } else {
               this.responseBuilder.setCustomStatusMsg("ads_search_ss_share_successmsg_deleted_successfully");
            }
         }
      }).getResult();
   }

   public String saveFieldSelectionDetails(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new SearchAPI.SearchRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            JSONObject response = new JSONObject();
            FieldSelectionHandler fieldSelectionHandler = new FieldSelectionHandler();
            if (this.reqJSONObject.has("SELECTED_FIELDS")) {
               fieldSelectionHandler.updateSelColumns(new JSONObject(this.reqJSONObject.optString("SELECTED_FIELDS", new JSONObject().toString())));
               response.put("SELECTED_FIELDS", fieldSelectionHandler.getFormattedSelectedLogTypeVsFields());
            }

            this.responseBuilder.setResponse(response);
         }
      }).getResult();
   }

   public String applySavedSearch(HttpServletRequest req, HttpServletResponse resp) throws IOException {
      return (new SearchAPI.SearchRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            FieldSelectionHandler fieldSelectionHandler = new FieldSelectionHandler();
            if (this.reqJSONObject.has("SID")) {
               Long savedSearchId = this.reqJSONObject.getLong("SID");
               if (SavedSearchUtil.validateSSId(savedSearchId)) {
                  fieldSelectionHandler.updateSelColumns(savedSearchId);
                  JSONObject response = fieldSelectionHandler.getFormattedFieldDetails();
                  JSONObject adsSavedSearchPreferences = SearchUtil.updateADSSearchPreferences(savedSearchId.toString());
                  response.put("SAVED_SEARCH_PREFERENCES", adsSavedSearchPreferences);
                  this.responseBuilder.setResponse(response);
               } else {
                  this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
                  this.responseBuilder.setCustomStatusMsg("ads_search_ss_errormsg_cannot_be_shown");
               }
            }
         }
      }).getResult();
   }

   public String getFSLogTypesAndFields(HttpServletRequest req, HttpServletResponse resp) throws IOException {
      return (new SearchAPI.SearchRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            FieldSelectionHandler fieldSelectionHandler = new FieldSelectionHandler();
            JSONObject response = fieldSelectionHandler.getFormattedFieldDetails();
            this.responseBuilder.setResponse(response);
         }
      }).getResult();
   }

   public String getSearchDetails(HttpServletRequest req, HttpServletResponse resp) throws IOException {
      return (new SearchAPI.SearchRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            SaveSearchHandler saveSearchHandler = new SaveSearchHandler();
            this.responseBuilder.setResponse(saveSearchHandler.getSavedSearchDetails(this.reqJSONObject.getLong("SID")));
         }
      }).getResult();
   }

   public String shareSearch(HttpServletRequest req, HttpServletResponse resp) throws IOException {
      return (new SearchAPI.SearchRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            if (UserHandler.isAdmin()) {
               SaveSearchHandler saveSearchHandler = new SaveSearchHandler();
               this.responseBuilder.setResponse(saveSearchHandler.shareSearch(this.reqJSONObject));
            } else {
               this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
            }
         }
      }).getResult();
   }

   public String revokeShareSearch(HttpServletRequest req, HttpServletResponse resp) throws IOException {
      return (new SearchAPI.SearchRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            if (UserHandler.isAdmin()) {
               SaveSearchHandler saveSearchHandler = new SaveSearchHandler();
               this.responseBuilder.setResponse(saveSearchHandler.revokeShareSearch(this.reqJSONObject));
            } else {
               this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
            }
         }
      }).getResult();
   }

   public String saveSearchPreferences(HttpServletRequest req, HttpServletResponse resp) throws IOException {
      return (new SearchAPI.SearchRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            SearchUtil.saveSearchPreferences(this.reqJSONObject);
         }
      }).getResult();
   }

   abstract class SearchRequestHandler {
      HttpServletRequest httpServletRequest;
      ClientRequestHandler requestHandler;
      ResponseBuilder responseBuilder;
      JSONObject reqJSONObject;

      SearchRequestHandler(HttpServletRequest req, HttpServletResponse res) {
         this.requestHandler = new ClientRequestHandler(req, res);
         this.requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         this.responseBuilder = new ResponseBuilder();
         this.httpServletRequest = req;
         String request = this.requestHandler.getRequestParameter("request");
         if (request != null) {
            this.reqJSONObject = new JSONObject(request);
         }
      }

      abstract void execute() throws Exception;

      public String getResult() throws IOException {
         try {
            this.execute();
         } catch (BaseStatusCode var2) {
            this.responseBuilder.setStatus(var2);
         } catch (JSONException var3) {
            SearchAPI.LOGGER.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
            this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         } catch (Exception var4) {
            SearchAPI.LOGGER.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
            this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         }

         this.requestHandler.writeResponse(this.responseBuilder.resolveStatusMsg(this.requestHandler.getLocale()).getResponse());
         return null;
      }
   }
}
