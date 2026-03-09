package com.manageengine.ads.fw.onpremise.delegation.table;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.adsync.ADSyncHandler;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDBDataAdapter;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.constants.SearchType;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ADUserSelectionTableModel extends ClientTableDBModel {
   private static Logger logger = Logger.getLogger(ADUserSelectionTableModel.class.getName());
   private String domainName;

   @Override
   public void execute(ClientRequestHandler requestHandler, JSONObject requestJSON, ResponseBuilder responseBuilder) throws IOException, BaseStatusCode {
      try {
         if (!TechnicianUtil.isAdmin(requestHandler.getUserID())) {
            responseBuilder.reset();
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
            return;
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception occured in ADSUserSelectionTableModel table request", (Throwable)var5);
      }

      super.execute(requestHandler, requestJSON, responseBuilder);
   }

   @Override
   public SelectQuery getDefaultSelectQuery() {
      return new SelectQueryImpl(Table.getTable("ADSADUserGeneralDetails"));
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      this.domainName = tableRequestHandler.getString("DOMAIN_NAME");
      Criteria criteria = new Criteria(Column.getColumn("ADSADUserGeneralDetails", "DOMAIN_ID"), ADSDomainHandler.getDomainId(this.domainName), 0);
      criteria = criteria.or(new Criteria(Column.getColumn("ADSADUserGeneralDetails", "DOMAIN_NAME"), this.domainName, 0));
      return criteria.and(new Criteria(Column.getColumn("ADSADUserGeneralDetails", "IS_DELETED"), 0, 0));
   }

   @Override
   protected SortColumn getDefaultSortColumn(ClientRequestHandler elarequestHandler, ClientTableDBRequestHandler requestHandler) throws BaseStatusCode {
      return new SortColumn(Column.getColumn("ADSADUserGeneralDetails", "SAM_ACCOUNT_NAME"), true);
   }

   @Override
   protected void addSearchCriteria(
      ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler, ClientTableDBDataAdapter tableDataAdapter, SearchType searchType
   ) throws IllegalAccessError, JSONException {
      String searchValue = tableRequestHandler.getSQLSearchActionValue();
      Criteria criteria = DBUtil.orCriteria(
         new Criteria(Column.getColumn("ADSADUserGeneralDetails", "DISPLAY_NAME"), searchValue, 12, false),
         DBUtil.andCriteria(
            new Criteria(Column.getColumn("ADSADUserGeneralDetails", "SAM_ACCOUNT_NAME"), searchValue, 12, false),
            new Criteria(Column.getColumn("ADSADUserGeneralDetails", "DISPLAY_NAME"), null, 0, false)
         )
      );
      tableDataAdapter.addCriteria(criteria);
   }

   @Override
   public void finalizeSelectQuery(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) {
      try {
         if (tableRequestHandler.getOptBoolean("IS_REFRESH")
            || !tableRequestHandler.getOptBoolean("IS_SEARCH_REQUEST") && tableDataAdapter.getTotalCount() == 0L) {
            String domainName = tableRequestHandler.getString("DOMAIN_NAME");
            Properties domainProperties = ADSDomainHandler.getDomainCredentialValues(domainName);
            Properties domainDetails = new ADSDomainHandler().getDetails(domainName);
            domainDetails.putAll(domainProperties);
            domainDetails.put("DOMAIN_ID", domainDetails.get("DOMAIN_ID").toString());
            ADSyncHandler.synchronizeData(domainDetails, new String[]{"user_report"}, false, true, false, null, 0, null);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception occured while fetching users from AD", (Throwable)var8);
      }
   }

   @Override
   public JSONArray customizeSearchResults(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, JSONArray resultJsonArray) throws BaseStatusCode {
      try {
         HashMap<String, Integer> userMap = new HashMap<>();
         int position = 0;
         String[] userNames = new String[resultJsonArray.length()];

         for (int i = 0; i < resultJsonArray.length(); i++) {
            JSONObject jsonObject = resultJsonArray.getJSONObject(i);
            String userName = (String)jsonObject.get("ADSADUserGeneralDetails_SAM_ACCOUNT_NAME");
            if (!jsonObject.has("ADSADUserGeneralDetails_DISPLAY_NAME") || jsonObject.getString("ADSADUserGeneralDetails_DISPLAY_NAME").equals("")) {
               jsonObject.put("ADSADUserGeneralDetails_DISPLAY_NAME", userName);
            }

            userNames[position++] = userName;
            userMap.put(userName.toLowerCase(), i);
         }

         Criteria userCriteria = new Criteria(Column.getColumn("AaaLogin", "NAME"), userNames, 8);
         userCriteria = DBUtil.andCriteria(userCriteria, new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), this.domainName, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("AaaLogin", userCriteria);
         Iterator iterator = dataObject.getRows("AaaLogin");

         while (iterator.hasNext()) {
            String userName = (String)((Row)iterator.next()).get("NAME");
            resultJsonArray.getJSONObject(userMap.get(userName.toLowerCase())).put("isCheckedDisabled", true);
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Execption occured in processing ad user table respone", (Throwable)var11);
      }

      return resultJsonArray;
   }
}
