package com.manageengine.ads.fw.common.delegation.role;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.product.ProductAdapter;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDBDataAdapter;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.user.RoleAdapter;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class UserRolesTableModel extends ClientTableDBModel {
   private static final Logger LOGGER = Logger.getLogger(UserRolesTableModel.class.getName());

   @Override
   public void selectColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSRoles"));
      ((ClientTableDBDataAdapter)tableDataAdapter).setSelectQuery(selectQuery);
      super.selectColumnsForTable(requestHandler, tableRequestHandler, tableDataAdapter);
   }

   @Override
   protected SortColumn getDefaultSortColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return new SortColumn("ADSRoles", "ROLE_ID", true);
   }

   @Override
   protected Column getDefaultSearchColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return Column.getColumn("ADSRoles", "ROLE_NAME");
   }

   @Override
   public JSONArray customizeSearchResults(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, JSONArray resultJsonArray) throws BaseStatusCode {
      if (resultJsonArray != null) {
         JSONArray result = new JSONArray();

         try {
            RoleAdapter adapter = ObjectFactory.getInstance().getRoleAdapter();
            ProductAdapter productAdapter = ObjectFactory.getInstance().getProductAdapter();
            ClientTableDBRequestHandler reqHandler = (ClientTableDBRequestHandler)tableRequestHandler;
            boolean isSearchReq = reqHandler.isSearchRequest();
            boolean isAutoComplete = isSearchReq && reqHandler.isAutoComplete();
            String searchValue = reqHandler.getSQLSearchActionValue();
            if (isAutoComplete) {
               for (int i = 0; i < resultJsonArray.length(); i++) {
                  JSONObject roleObj = resultJsonArray.getJSONObject(i);
                  String roleName = productAdapter.getTranslatedText("DELEGATION", roleObj.getString("ADSRoles_ROLE_NAME"), requestHandler.getLocale());
                  if (roleName.toLowerCase().contains(searchValue.toLowerCase())) {
                     roleObj.put("ADSRoles_ROLE_NAME", roleName);
                     result.put(roleObj);
                  }
               }
            } else {
               SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSTechnicianDelegatedRoles"));
               selectQuery.addSelectColumn(Column.getColumn(null, "*"));
               DataObject dataObject = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get(selectQuery);

               for (int ix = 0; ix < resultJsonArray.length(); ix++) {
                  JSONObject role = resultJsonArray.getJSONObject(ix);
                  String roleName = productAdapter.getTranslatedText("DELEGATION", role.getString("ADSRoles_ROLE_NAME"), requestHandler.getLocale());
                  if (!isSearchReq || roleName.toLowerCase().contains(searchValue.toLowerCase())) {
                     int count = 0;
                     Long roleId = role.getLong("ADSRoles_ROLE_ID");
                     role.put("COPY_ENABLED", adapter.canCopyThisRole(roleId));
                     role.put("EDIT_ENABLED", adapter.canEditThisRole(roleId));
                     role.put("DELETE_ENABLED", adapter.canDeleteThisRole(roleId));
                     Iterator<?> associatedTechs = dataObject.getRows(
                        "ADSTechnicianDelegatedRoles", new Criteria(Column.getColumn("ADSTechnicianDelegatedRoles", "ROLE_ID"), roleId, 0)
                     );
                     if (associatedTechs.hasNext()) {
                        while (associatedTechs.hasNext()) {
                           count++;
                           associatedTechs.next();
                        }

                        role.put("ADSRoles_ASSOCIATED_TECHNICIANS", count);
                     }

                     role.put("ADSRoles_ROLE_NAME", roleName);
                     String desc = role.optString("ADSRoles_ROLE_DESCRIPTION");
                     if (desc.isEmpty()) {
                        role.remove("ADSRoles_ROLE_DESCRIPTION");
                     } else {
                        role.put("ADSRoles_ROLE_DESCRIPTION", productAdapter.getTranslatedText("DELEGATION", desc, requestHandler.getLocale()));
                     }

                     result.put(role);
                  }
               }
            }

            return result.length() > 0 ? result : null;
         } catch (Exception var20) {
            LOGGER.log(Level.WARNING, "Exception in UserRolesTableModel.customizeSearchResults", (Throwable)var20);
         }
      }

      return resultJsonArray;
   }
}
