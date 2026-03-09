package com.manageengine.ads.fw.onpremise.delegation.table;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenHandler;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDBDataAdapter;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.text.MessageFormat;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ManageTechnicianTableModel extends ClientTableDBModel {
   private static Logger logger = Logger.getLogger(ManageTechnicianTableModel.class.getName());

   @Override
   public SelectQuery getDefaultSelectQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaUser"));
      selectQuery.addJoin(new Join("AaaUser", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
      selectQuery.addJoin(new Join("AaaUser", "AaaUserStatus", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
      selectQuery.addJoin(new Join("AaaLogin", "AaaAccount", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1));
      selectQuery.addJoin(new Join("AaaAccount", "AaaAuthorizedRole", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1));
      selectQuery.addJoin(new Join("AaaAuthorizedRole", "AaaRole", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 1));
      selectQuery.addJoin(new Join("AaaUser", "ADSTechnicianVsProducts", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
      selectQuery.addJoin(new Join("ADSTechnicianVsProducts", "ADSProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
      selectQuery.addJoin(new Join("ADSTechnicianVsProducts", "ADSTechnicianVsComponentRoles", new String[]{"TECHNICIAN_ID"}, new String[]{"TECHNICIAN_ID"}, 1));
      selectQuery.addJoin(
         new Join("ADSTechnicianVsComponentRoles", "ADSComponentRoles", new String[]{"COMPONENT_ROLE_ID"}, new String[]{"COMPONENT_ROLE_ID"}, 1)
      );
      selectQuery.addJoin(new Join("ADSTechnicianVsProducts", "ADSTechnicianVsDelegations", new String[]{"TECHNICIAN_ID"}, new String[]{"TECHNICIAN_ID"}, 1));
      selectQuery.addJoin(new Join("ADSTechnicianVsDelegations", "ADSTechnicianDelegations", new String[]{"DELEGATION_ID"}, new String[]{"DELEGATION_ID"}, 1));
      selectQuery.addJoin(
         new Join(
            "ADSTechnicianVsDelegations",
            "ADSTechnicianDelegationsVsComponentRoles",
            new String[]{"TECHNICIAN_VS_DELEGATION_ID"},
            new String[]{"TECHNICIAN_VS_DELEGATION_ID"},
            1
         )
      );
      selectQuery.addJoin(new Join("ADSProducts", "ADSProductDelegationDetails", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      return selectQuery;
   }

   @Override
   public void finalizeSelectQuery(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) {
      try {
         ClientTableDBDataAdapter tableAdapter = (ClientTableDBDataAdapter)tableDataAdapter;
         if (((ClientTableDBRequestHandler)tableRequestHandler).isAutoComplete()) {
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
            selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
            selectQuery.setCriteria(((ClientTableDBRequestHandler)tableRequestHandler).getSQLSearchCriteria());
            selectQuery.addSortColumn(this.getDefaultSortColumn(requestHandler, (ClientTableDBRequestHandler)tableRequestHandler));
            ((ClientTableDBDataAdapter)tableDataAdapter).setSelectQuery(selectQuery);
         } else if (!((ClientTableDBRequestHandler)tableRequestHandler).isSearchRequest()) {
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
            long totalCount = DBUtil.getQueryResultCount(selectQuery, "AaaLogin", "USER_ID", true);
            selectQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
            selectQuery.addSortColumn(this.getDefaultSortColumn(requestHandler, (ClientTableDBRequestHandler)tableRequestHandler));
            selectQuery.setRange(new Range(tableRequestHandler.getOffset(), tableRequestHandler.getLimit()));
            selectQuery.addSelectColumn(new Column(null, "*"));
            DataObject userDataObject = CommonUtil.getPersistence().get(selectQuery);
            Iterator iterator = userDataObject.getRows("AaaLogin");
            Object[] userIdList = new Object[userDataObject.size("AaaLogin")];
            int position = 0;

            while (iterator.hasNext()) {
               userIdList[position++] = ((Row)iterator.next()).get("USER_ID");
            }

            Criteria userIdCriteria = new Criteria(Column.getColumn("AaaLogin", "USER_ID"), userIdList, 8);
            selectQuery = tableAdapter.getSelectQuery();
            selectQuery.setCriteria(userIdCriteria);
            responseBuilder.setTotalCount(totalCount);
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception occured in Manage Technician Table model finalizeSelectQuery", (Throwable)var14);
      }
   }

   @Override
   protected SortColumn getDefaultSortColumn(ClientRequestHandler elarequestHandler, ClientTableDBRequestHandler requestHandler) throws BaseStatusCode {
      return new SortColumn(Column.getColumn("AaaLogin", "NAME"), true);
   }

   @Override
   public JSONArray loadResult(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) throws BaseStatusCode, JSONException {
      JSONArray result = new JSONArray();

      try {
         if (!TechnicianUtil.isAdmin(requestHandler.getUserID())) {
            responseBuilder.reset();
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         } else {
            ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(requestHandler.getLocale());
            ClientTableDBDataAdapter tableAdapter = (ClientTableDBDataAdapter)tableDataAdapter;
            if (((ClientTableDBRequestHandler)tableRequestHandler).isAutoComplete()) {
               return super.loadResult(requestHandler, tableRequestHandler, tableDataAdapter, responseBuilder);
            }

            String tableNamePrefix = "ADSTechnician_";
            SelectQuery selectQuery = tableAdapter.getSelectQuery();
            DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
            Iterator iterator = dataObject.getRows("AaaLogin");

            while (iterator.hasNext()) {
               JSONObject userObject = new JSONObject();
               Row row = (Row)iterator.next();
               Long userId = (Long)row.get("USER_ID");
               Long loginId = (Long)row.get("LOGIN_ID");
               String userName = (String)row.get("NAME");
               String domainName = (String)row.get("DOMAINNAME");
               JSONObject technicianName = new JSONObject();
               Criteria userCriteria = new Criteria(Column.getColumn("AaaUserStatus", "USER_ID"), userId, 0);
               technicianName.put("TECHNICIAN_NAME", userName);
               Row aaaUserStatusRow = dataObject.getRow("AaaUserStatus", userCriteria);
               boolean isModifyAllowed = true;
               if ((!userName.equals(TechnicianUtil.getAdminUserName()) || !domainName.equals(CommonUtil.getApplicationDomainName()))
                  && !userId.equals(UserHandler.getUserId())) {
                  technicianName.put("EDIT_ALLOWED", Boolean.TRUE);
               } else {
                  isModifyAllowed = Boolean.FALSE;
                  technicianName.put("EDIT_ALLOWED", Boolean.FALSE);
                  userObject.put("isDisabled", Boolean.TRUE);
                  String disabledTooltipText = resourceBundle.getString(
                     userName.equals(TechnicianUtil.getAdminUserName())
                        ? "ads.centralised_technician.cannot_modify_admin"
                        : "ads.centralised_technician.cannot_modify_current_user"
                  );
                  userObject.put("DISABLED_TOOLTIP_TEXT", disabledTooltipText);
                  technicianName.put("EDIT_DISABLED_TOOLTIP", disabledTooltipText);
               }

               userObject.put(tableNamePrefix + "TECHNICIAN_ID", userId.toString());
               userObject.put(tableNamePrefix + "TECHNICIAN_NAME", technicianName);
               userObject.put(
                  tableNamePrefix + "AUTHENTICATION_TYPE", domainName.equals(CommonUtil.getApplicationDomainName()) ? "Product Authentication" : domainName
               );
               userObject.put(tableNamePrefix + "ROLES_COMPONENT_NAME", "View Details");
               Row aaaUserRow = dataObject.getRow("AaaUser", row);
               userObject.put(
                  tableNamePrefix + "DESCRIPTION",
                  aaaUserRow.get("DESCRIPTION").toString().equals("ads.centralized_technician.user.no_description")
                     ? resourceBundle.getString("ads.centralized_technician.user.no_description")
                     : aaaUserRow.get("DESCRIPTION")
               );
               Criteria accountcriteria = new Criteria(Column.getColumn("AaaAccount", "LOGIN_ID"), loginId, 0);
               Row aaaUserRoleRow = dataObject.getRow("AaaRole", dataObject.getRow("AaaAuthorizedRole", accountcriteria));
               JSONArray rows = new JSONArray();
               JSONArray cells = new JSONArray();
               rows.put(new JSONObject().put("CELLS", cells));
               JSONObject params = new JSONObject();
               params.put("TECHNICIAN_ID", userId);
               params.put("ENABLER_ACTION_ALLOWED", isModifyAllowed);
               params.put("ENABLED", aaaUserStatusRow.get("STATUS").toString().equalsIgnoreCase("ACTIVE"));
               if (!isModifyAllowed) {
                  params.put(
                     "DISABLED_ENABLER_TOOLTIP",
                     resourceBundle.getString(
                        userName.equals(TechnicianUtil.getAdminUserName())
                           ? "ads.centralised_technician.cannot_modify_admin"
                           : "ads.centralised_technician.cannot_modify_current_user"
                     )
                  );
               }

               params.put("PRODUCT_ID", CommonUtil.getProductId());
               params.put("PRODUCT_NAME", CommonUtil.getProductDisplayName());
               if (FeatureUtil.isFeatureEnabled("API_EXPOSE")) {
                  Criteria aaaAccountCriteria = new Criteria(Column.getColumn("AaaAccount", "LOGIN_ID"), loginId, 0);
                  Long accountId = (Long)dataObject.getRow("AaaAccount", aaaAccountCriteria).get("ACCOUNT_ID");
                  if (ADSAuthTokenHandler.isActiveAuthTokenAvailable(accountId)) {
                     params.put("IS_AUTH_TOKEN_ENABLED", true);
                  }
               }

               cells.put(new JSONObject().put("COMPONENT", "fw-technician-management/table-action").put("PARAMS", params));
               cells.put(
                  new JSONObject()
                     .put(
                        "NAME",
                        userName.equals(TechnicianUtil.getAdminUserName()) && domainName.equals(CommonUtil.getApplicationDomainName())
                           ? resourceBundle.getString("ads.centralised_technician.all_components")
                           : CommonUtil.getProductDisplayName()
                     )
               );
               String parentRoleName = (String)aaaUserRoleRow.get("NAME");
               String parentRoleClientValue = resourceBundle.getString("ads.delegation.parent." + parentRoleName);
               cells.put(new JSONObject().put("NAME", parentRoleClientValue.contains("ads.delegation.") ? parentRoleName : parentRoleClientValue));
               cells.put(new JSONObject().put("NAME", resourceBundle.getString("ads.delegation.all_delegations")));
               int technicianVsProductCount = 0;
               Iterator productIterator = dataObject.getRows("ADSProducts");

               while (productIterator.hasNext()) {
                  String roles = null;
                  String delegations = null;
                  Row productrow = (Row)productIterator.next();
                  Long productId = (Long)productrow.get("PRODUCT_ID");
                  String productName = (String)productrow.get("DISPLAY_NAME");
                  Criteria criteria = new Criteria(Column.getColumn("ADSTechnicianVsProducts", "USER_ID"), userId, 0);
                  criteria = DBUtil.andCriteria(criteria, new Criteria(Column.getColumn("ADSTechnicianVsProducts", "PRODUCT_ID"), productId, 0));
                  Row technicianVsProductRow = dataObject.getRow("ADSTechnicianVsProducts", criteria);
                  if (technicianVsProductRow != null) {
                     Criteria delegationDetailsCriteria = new Criteria(Column.getColumn("ADSProductDelegationDetails", "PRODUCT_ID"), productId, 0);
                     Row delegationDetailsRow = dataObject.getRow("ADSProductDelegationDetails", delegationDetailsCriteria);
                     String delegationType = (String)delegationDetailsRow.get("DELEGATION_TYPE");
                     boolean isRoleToDeleg = "ROLE_TO_DELEGATION".equals(delegationType) || "ROLE_TO_MULTI_TYPE_DELEGATION".equals(delegationType);
                     cells = new JSONArray();
                     JSONObject productDetails = new JSONObject();
                     JSONObject roleDetails = new JSONObject();
                     JSONObject delegationDetails = new JSONObject();
                     rows.put(new JSONObject().put("CELLS", cells));
                     JSONObject paramsA = new JSONObject();
                     paramsA.put("TECHNICIAN_ID", userId);
                     paramsA.put("ENABLER_ACTION_ALLOWED", isModifyAllowed);
                     paramsA.put("DELETE_ACTION_ALLOWED", isModifyAllowed);
                     paramsA.put("ENABLED", technicianVsProductRow.get("TECHNICIAN_STATUS").equals("ACTIVE"));
                     if (!isModifyAllowed) {
                        paramsA.put(
                           "DISABLED_ENABLER_TOOLTIP",
                           resourceBundle.getString(
                              userName.equals(TechnicianUtil.getAdminUserName())
                                 ? "ads.centralised_technician.cannot_modify_admin"
                                 : "ads.centralised_technician.cannot_modify_current_user"
                           )
                        );
                        paramsA.put(
                           "DISABLED_DELETE_TOOLTIP",
                           resourceBundle.getString(
                              userName.equals(TechnicianUtil.getAdminUserName())
                                 ? "ads.centralised_technician.cannot_modify_admin"
                                 : "ads.centralised_technician.cannot_modify_current_user"
                           )
                        );
                     }

                     paramsA.put("PRODUCT_ID", productId);
                     paramsA.put("PRODUCT_NAME", productName);
                     Long productTechnicianId = (Long)technicianVsProductRow.get("TECHNICIAN_ID");
                     int roleToDelegCount = 0;
                     if (isRoleToDeleg) {
                        Criteria roleToDelegCriteria = new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "TECHNICIAN_ID"), productTechnicianId, 0);

                        for (Iterator techVsDelegIterator = dataObject.getRows("ADSTechnicianVsDelegations", roleToDelegCriteria);
                           techVsDelegIterator.hasNext();
                           roleToDelegCount++
                        ) {
                           techVsDelegIterator.next();
                        }
                     }

                     if (isRoleToDeleg) {
                        criteria = new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "TECHNICIAN_ID"), productTechnicianId, 0);
                        Iterator techVsDelegIterator = dataObject.getRows("ADSTechnicianVsDelegations", criteria);

                        for (int delegIndex = 0; techVsDelegIterator.hasNext(); delegIndex++) {
                           Row techVsDelegRow = (Row)techVsDelegIterator.next();
                           Long delegationId = (Long)techVsDelegRow.get("DELEGATION_ID");
                           Long techVsDelegationId = (Long)techVsDelegRow.get("TECHNICIAN_VS_DELEGATION_ID");
                           Criteria delegationCriteria = new Criteria(Column.getColumn("ADSTechnicianDelegations", "DELEGATION_ID"), delegationId, 0);
                           Row delegationRow = dataObject.getRow("ADSTechnicianDelegations", delegationCriteria);
                           String delegationName = ((String)delegationRow.get("DELEGATION_ENTRY")).replaceAll(" ", "&nbsp;").replaceAll("-", "&#8209;");
                           String delegationRoles = null;
                           Criteria delegVsRolesCriteria = new Criteria(
                              Column.getColumn("ADSTechnicianDelegationsVsComponentRoles", "TECHNICIAN_VS_DELEGATION_ID"), techVsDelegationId, 0
                           );
                           Iterator delegVsRolesIterator = dataObject.getRows("ADSTechnicianDelegationsVsComponentRoles", delegVsRolesCriteria);

                           while (delegVsRolesIterator.hasNext()) {
                              Row delegVsRolesRow = (Row)delegVsRolesIterator.next();
                              Long compRoleId = (Long)delegVsRolesRow.get("COMPONENT_ROLE_ID");
                              Criteria roleCriteria = new Criteria(Column.getColumn("ADSComponentRoles", "COMPONENT_ROLE_ID"), compRoleId, 0);
                              Row roleRow = dataObject.getRow("ADSComponentRoles", roleCriteria);
                              String roleName = (String)roleRow.get("COMPONENT_ROLE_NAME");
                              String clientValue = resourceBundle.getString("ads.delegation." + roleName);
                              delegationRoles = (delegationRoles == null ? "" : delegationRoles + ", ")
                                 + (clientValue.contains("ads.delegation.") ? roleName : clientValue);
                           }

                           if (delegIndex == 0) {
                              cells.put(
                                 new JSONObject().put("COMPONENT", "fw-technician-management/table-action").put("PARAMS", paramsA).put("ROW", roleToDelegCount)
                              );
                              cells.put(productDetails);
                              cells.put(roleDetails);
                              cells.put(delegationDetails);
                              productDetails.put("NAME", productName);
                              productDetails.put("ROW", roleToDelegCount);
                              roleDetails.put("NAME", delegationRoles);
                              roleDetails.put("HTML_SAFE", true);
                              delegationDetails.put("NAME", delegationName);
                              delegationDetails.put("HTML_SAFE", true);
                           } else {
                              JSONArray subCells = new JSONArray();
                              JSONObject subRoleDetails = new JSONObject();
                              JSONObject subDelegationDetails = new JSONObject();
                              subRoleDetails.put("NAME", delegationRoles);
                              subRoleDetails.put("HTML_SAFE", true);
                              subDelegationDetails.put("NAME", delegationName);
                              subDelegationDetails.put("HTML_SAFE", true);
                              subCells.put(subRoleDetails);
                              subCells.put(subDelegationDetails);
                              rows.put(new JSONObject().put("CELLS", subCells));
                           }
                        }
                     } else {
                        cells.put(new JSONObject().put("COMPONENT", "fw-technician-management/table-action").put("PARAMS", paramsA));
                        cells.put(productDetails);
                        cells.put(roleDetails);
                        cells.put(delegationDetails);
                        productDetails.put("NAME", productName);
                        criteria = new Criteria(Column.getColumn("ADSTechnicianVsComponentRoles", "TECHNICIAN_ID"), productTechnicianId, 0);
                        Iterator iterator1 = dataObject.getRows("ADSComponentRoles", criteria);

                        while (iterator1.hasNext()) {
                           Row rolesrow = (Row)iterator1.next();
                           String rolename = (String)rolesrow.get("COMPONENT_ROLE_NAME");
                           String clientValue = resourceBundle.getString("ads.delegation." + rolename);
                           roles = (roles == null ? "" : roles + ", ") + (clientValue.contains("ads.delegation.") ? rolename : clientValue);
                        }

                        criteria = new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "TECHNICIAN_ID"), productTechnicianId, 0);
                        iterator1 = dataObject.getRows("ADSTechnicianDelegations", criteria);

                        while (iterator1.hasNext()) {
                           Row rolesrow = (Row)iterator1.next();
                           delegations = (delegations == null ? "" : delegations + ", ")
                              + ((String)rolesrow.get("DELEGATION_ENTRY")).replaceAll(" ", "&nbsp;").replaceAll("-", "&#8209;");
                        }

                        if ("HIDDEN".equals(delegationType) && !domainName.equals(CommonUtil.getApplicationDomainName())) {
                           delegations = domainName;
                        }

                        roleDetails.put("NAME", roles);
                        roleDetails.put("HTML_SAFE", true);
                        delegationDetails.put(
                           "NAME", delegations != null && !delegations.equals("") ? delegations : resourceBundle.getString("ads.delegation.all_delegations")
                        );
                        delegationDetails.put("HTML_SAFE", true);
                     }

                     technicianVsProductCount++;
                  }
               }

               boolean isDeleteActionAllowed = isModifyAllowed && technicianVsProductCount == 0;
               params.put("DELETE_ACTION_ALLOWED", isDeleteActionAllowed);
               if (!isDeleteActionAllowed) {
                  if (!isModifyAllowed) {
                     params.put(
                        "DISABLED_DELETE_TOOLTIP",
                        resourceBundle.getString(
                           userName.equals(TechnicianUtil.getAdminUserName())
                              ? "ads.centralised_technician.cannot_modify_admin"
                              : "ads.centralised_technician.cannot_modify_current_user"
                        )
                     );
                  } else {
                     params.put(
                        "DISABLED_DELETE_TOOLTIP",
                        MessageFormat.format(
                           resourceBundle.getString("ads.centralised_technician.cannot_delete_parent_pdt"), CommonUtil.getProductDisplayName()
                        )
                     );
                  }
               }

               userObject.put(tableNamePrefix + "VIEW_DETAILS", new JSONObject().put("ROWS", rows));
               result.put(userObject);
            }

            if (((ClientTableDBRequestHandler)tableRequestHandler).isSearchRequest()) {
               responseBuilder.setTotalCount((long)result.length());
            }
         }
      } catch (Exception var66) {
         logger.log(Level.INFO, "Exception occured in Manage Technician table request", (Throwable)var66);
      }

      return result;
   }
}
