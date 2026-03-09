package com.manageengine.ads.fw.common.search.servlet;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.search.handlers.TagHandler;
import com.manageengine.ads.fw.common.search.util.SearchUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class TagAPI {
   private static final Logger LOGGER = Logger.getLogger(TagAPI.class.getName());
   private static volatile TagAPI instance = null;

   private TagAPI() {
   }

   public static TagAPI getInstance() {
      if (instance == null) {
         synchronized (TagAPI.class) {
            if (instance == null) {
               instance = new TagAPI();
            }
         }
      }

      return instance;
   }

   public String add(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new TagAPI.TagRequestHandler(req, resp) {
            @Override
            void execute() throws Exception {
               SearchUtil.restrictGuest();
               this.tagHandler
                  .addTag(this.reqJSONObject.optString("NAME", null), this.reqJSONObject.optString("NOTE"), this.reqJSONObject.optString("CRITERIA", null));
            }
         })
         .getResult();
   }

   public String show(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new TagAPI.TagRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            SearchUtil.restrictGuest();
            this.responseBuilder.addKeyPair("TAG", this.tagHandler.getTag(this.reqJSONObject.getLong("TAG_ID")));
         }
      }).getResult();
   }

   public String getCriteria(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new TagAPI.TagRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            SearchUtil.restrictGuest();
            this.responseBuilder.addKeyPair("CRITERIA", this.tagHandler.getCriteria(this.reqJSONObject.getLong("TAG_ID")));
         }
      }).getResult();
   }

   public String getNotes(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new TagAPI.TagRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            SearchUtil.restrictGuest();
            this.responseBuilder.addKeyPair("NOTE_DETAILS", this.tagHandler.getNoteDetails(this.reqJSONObject.getLong("TAG_ID")));
         }
      }).getResult();
   }

   public String update(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new TagAPI.TagRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            SearchUtil.restrictGuest();
            this.tagHandler.update(this.reqJSONObject.getLong("ID"), this.reqJSONObject.optString("CRITERIA", null));
         }
      }).getResult();
   }

   public String edit(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new TagAPI.TagRequestHandler(req, resp) {
            @Override
            void execute() throws Exception {
               SearchUtil.restrictGuest();
               this.tagHandler
                  .editTag(
                     this.reqJSONObject.getLong("TAG_ID"),
                     this.reqJSONObject.optString("NOTE"),
                     this.reqJSONObject.optString("CRITERIA", null),
                     this.reqJSONObject.optBoolean("IS_EDITABLE")
                  );
            }
         })
         .getResult();
   }

   public String delete(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      return (new TagAPI.TagRequestHandler(req, resp) {
         @Override
         void execute() throws Exception {
            SearchUtil.restrictGuest();
            this.tagHandler.delete(this.reqJSONObject.getLong("ID"), "ADSTagNote");
         }
      }).getResult();
   }

   abstract class TagRequestHandler {
      HttpServletRequest httpServletRequest;
      ClientRequestHandler requestHandler;
      ResponseBuilder responseBuilder;
      int status = 0;
      JSONObject reqJSONObject;
      TagHandler tagHandler = new TagHandler();

      TagRequestHandler(HttpServletRequest req, HttpServletResponse res) {
         this.requestHandler = new ClientRequestHandler(req, res);
         this.requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         this.responseBuilder = new ResponseBuilder();
         this.httpServletRequest = req;
         String request = this.requestHandler.getRequestParameter("REQUEST");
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
            TagAPI.LOGGER.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
            this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         } catch (Exception var4) {
            TagAPI.LOGGER.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
            this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         }

         this.requestHandler.writeResponse(this.responseBuilder.resolveStatusMsg(this.requestHandler.getLocale()).getResponse());
         return null;
      }
   }
}
