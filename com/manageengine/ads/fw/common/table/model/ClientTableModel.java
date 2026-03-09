package com.manageengine.ads.fw.common.table.model;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.delegation.role.RoleHandler;
import com.manageengine.ads.fw.common.delegation.role.UserDelegationObject;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.util.UITableUtil;
import java.io.IOException;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public abstract class ClientTableModel implements ADSUITableModel {
   private static final Logger LOGGER = Logger.getLogger(ClientTableModel.class.getName());

   @Override
   public void execute(ClientRequestHandler requestHandler, JSONObject requestJSON, ResponseBuilder responseBuilder) throws IOException, BaseStatusCode {
      try {
         BaseClientTableRequestHandler tableRequestHandler = this.loadRequestHandler(requestJSON, requestHandler.getLocale());
         this.preAction(requestHandler, tableRequestHandler, responseBuilder);
         if (!this.checkISAllowedAccess(requestHandler, tableRequestHandler)) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         } else {
            ClientTableDataAdapter tableDataAdapter = this.loadAdapter(requestHandler, tableRequestHandler);
            this.initializeDataAdapters(requestHandler, tableRequestHandler, tableDataAdapter, responseBuilder);
            this.selectColumnsForTable(requestHandler, tableRequestHandler, tableDataAdapter);
            this.addSortColumnsForTable(requestHandler, tableRequestHandler, tableDataAdapter);
            this.updateAdapterSettings(requestHandler, tableRequestHandler, tableDataAdapter);
            this.addCriteriaForTable(requestHandler, tableRequestHandler, tableDataAdapter, responseBuilder);
            this.finalizeSelectQuery(requestHandler, tableRequestHandler, tableDataAdapter, responseBuilder);
            JSONArray resultJsonArray = this.loadResult(requestHandler, tableRequestHandler, tableDataAdapter, responseBuilder);
            resultJsonArray = this.postProcessResult(requestHandler, tableRequestHandler, tableDataAdapter, responseBuilder, resultJsonArray);
            if (resultJsonArray != null && resultJsonArray.length() > 0) {
               resultJsonArray = this.customizeSearchResults(requestHandler, tableRequestHandler, resultJsonArray);
               responseBuilder.setResponse(resultJsonArray);
            }
         }

         this.postAction(requestHandler, tableRequestHandler, responseBuilder);
      } catch (BaseStatusCode var7) {
         responseBuilder.setStatus(var7);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in ClientTableModel.execute():: {0}", new Object[]{var8});
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }
   }

   @Override
   public BaseClientTableRequestHandler loadRequestHandler(JSONObject requestJSON, Locale locale) throws BaseStatusCode {
      return null;
   }

   @Override
   public void preAction(ClientRequestHandler equestHandler, BaseClientTableRequestHandler tableRequestHandler, ResponseBuilder responseBuilder) throws BaseStatusCode {
   }

   @Override
   public ClientTableDataAdapter loadAdapter(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler) throws BaseStatusCode {
      return null;
   }

   @Override
   public void initializeDataAdapters(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) {
   }

   @Override
   public void selectColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
   }

   @Override
   public void addSortColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
   }

   @Override
   public void updateAdapterSettings(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) {
   }

   @Override
   public void addCriteriaForTable(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) throws JSONException, BaseStatusCode {
   }

   @Override
   public void finalizeSelectQuery(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) {
   }

   @Override
   public JSONArray loadResult(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) throws BaseStatusCode, JSONException {
      return null;
   }

   @Override
   public JSONArray postProcessResult(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder,
      JSONArray resultJSONArray
   ) throws BaseStatusCode, JSONException {
      return resultJSONArray;
   }

   @Override
   public JSONArray customizeSearchResults(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, JSONArray resultJsonArray) throws BaseStatusCode {
      return resultJsonArray;
   }

   @Override
   public void postAction(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ResponseBuilder responseBuilder) throws BaseStatusCode {
   }

   protected boolean checkISAllowedAccess(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler) throws BaseStatusCode {
      if (!RoleHandler.isRoleBasedAuthorizationEnabled()) {
         return true;
      } else {
         Long tableId = UITableUtil.getUITableID(tableRequestHandler.getTableIdentifier().getTableName());
         UserDelegationObject delegationObject = UserDelegationObject.getUserDelegationObject(requestHandler.getUserID());
         return delegationObject != null && delegationObject.isUITableAccessible(tableId);
      }
   }
}
