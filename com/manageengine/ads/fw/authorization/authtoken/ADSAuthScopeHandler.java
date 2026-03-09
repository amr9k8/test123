package com.manageengine.ads.fw.authorization.authtoken;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.net.ConnectException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSAuthScopeHandler {
   private static ADSAuthTokenInterface adsAuthTokenInterface;
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static ADSAuthTokenInterface getADSAuthTokenInterface() {
      return adsAuthTokenInterface;
   }

   public static void setADSAuthTokenInterface(ADSAuthTokenInterface adsAuthTokenInterface) {
      ADSAuthScopeHandler.adsAuthTokenInterface = adsAuthTokenInterface;
   }

   public static ADSAuthScope getInstance(Long id) {
      return getInstance(id, true);
   }

   public static ADSAuthScope getInstance(Long id, boolean isAPIExposed) {
      ADSAuthScope scope = new ADSAuthScope();

      try {
         scope.setId(id);
         scope = read(scope, isAPIExposed);
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return scope;
   }

   public static ADSAuthScope getInstance(String name) {
      ADSAuthScope scope = new ADSAuthScope();

      try {
         scope.setName(name);
         scope = read(scope, true);
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return scope;
   }

   private static ADSAuthScope read(ADSAuthScope scope, boolean isApiExposed) throws DataAccessException {
      Criteria criteria = null;
      if (scope.getId() != null) {
         criteria = new Criteria(Column.getColumn("ADSAuthScopes", "SCOPE_ID"), scope.getId(), 0);
      } else if (scope.getName() != null) {
         criteria = new Criteria(Column.getColumn("ADSAuthScopes", "SCOPE_NAME"), scope.getName(), 0);
      }

      criteria = criteria.and(new Criteria(Column.getColumn("ADSProductAPIs", "IS_API_EXPOSED"), true, isApiExposed ? 0 : 1));
      List<String> tableList = new ArrayList<>();
      tableList.add("ADSAuthScopes");
      tableList.add("ADSAuthScopeVsAPI");
      DataObject table = CommonUtil.getPersistence().get(tableList, criteria);
      if (!table.isEmpty()) {
         Row row = table.getFirstRow("ADSAuthScopes");
         scope.setId((Long)row.get("SCOPE_ID"));
         scope.setName((String)row.get("SCOPE_NAME"));
         String description = (String)row.get("DESCRIPTION");

         try {
            ADSResourceBundle rb = I18N.getInstance().getBundle();
            description = rb.getString(description);
         } catch (Exception var13) {
            logger.log(Level.INFO, "Unable to get value for scope description ", (Throwable)var13);
         }

         scope.setDescription(description);
         Set<Long> apiList = new HashSet<>();
         Iterator itr = table.getRows("ADSAuthScopeVsAPI", row);

         while (itr.hasNext()) {
            Row apiRow = (Row)itr.next();
            apiList.add((Long)apiRow.get("API_ID"));
         }

         scope.setMappedAPIs(apiList);
         if (adsAuthTokenInterface.isScopesRestricted()) {
            Set<Long> roleList = new HashSet<>();
            DataObject roleTable = CommonUtil.getPersistence()
               .get("ADSAuthScopeVsRole", new Criteria(Column.getColumn("ADSAuthScopeVsRole", "SCOPE_ID"), String.valueOf(scope.getId()), 0));
            if (!roleTable.isEmpty()) {
               Iterator roleItr = roleTable.getRows("ADSAuthScopeVsRole");

               while (roleItr.hasNext()) {
                  Row apiRow = (Row)roleItr.next();
                  roleList.add((Long)apiRow.get("ROLE_ID"));
               }

               scope.setMappedRoles(roleList);
            }
         }
      }

      return scope;
   }

   public static Set<ADSAuthScope> getScopes(JSONArray scopeList) throws JSONException {
      Set<ADSAuthScope> list = new HashSet<>();

      for (int i = 0; i < scopeList.length(); i++) {
         list.add(getInstance(scopeList.optString(i, null)));
      }

      return list;
   }

   public static List<ADSAuthScope> getAllScopes(JSONObject searchQuery, JSONObject pagination) {
      return adsAuthTokenInterface.isScopesRestricted() ? getAllowedScopes(searchQuery, pagination) : getAllScopesFromDB(searchQuery, pagination);
   }

   private static List<ADSAuthScope> getAllowedScopes(JSONObject searchQuery, JSONObject pagination) {
      List<ADSAuthScope> scopes = new ArrayList<>();
      Set<Long> allowedScopeIDs = adsAuthTokenInterface.getScopeIDs();
      if (allowedScopeIDs.isEmpty()) {
         return getAllScopesFromDB(searchQuery, pagination);
      } else {
         for (Long id : allowedScopeIDs) {
            try {
               ADSAuthScope scope = getInstance(id);
               if (searchQuery != null) {
                  if (searchQuery.has("NAME") && searchQuery.has("DESCRIPTION")) {
                     if (StringUtils.containsIgnoreCase(scope.getName(), searchQuery.optString("NAME", null))
                        && StringUtils.containsIgnoreCase(scope.getDescription(), searchQuery.optString("DESCRIPTION", null))) {
                        scopes.add(scope);
                     }
                  } else if (searchQuery.has("NAME") && StringUtils.containsIgnoreCase(scope.getName(), searchQuery.optString("NAME", null))) {
                     scopes.add(scope);
                  } else if (searchQuery.has("DESCRIPTION")
                     && StringUtils.containsIgnoreCase(scope.getDescription(), searchQuery.optString("DESCRIPTION", null))) {
                     scopes.add(scope);
                  }
               } else {
                  scopes.add(scope);
               }
            } catch (Exception var8) {
               logger.log(Level.INFO, "Unable to find any scope for id : " + id, (Throwable)var8);
            }
         }

         try {
            if (pagination != null) {
               CommonUtil.getPaginationDetails(scopes.size(), pagination.getInt("currentPage"), pagination.getInt("pageLimit"), pagination);
               if (pagination.getInt("pageLimit") < scopes.size()) {
                  scopes = scopes.subList((int)pagination.getLong("startIndex") - 1, (int)pagination.getLong("endIndex"));
               }
            }
         } catch (Exception var7) {
            logger.log(Level.INFO, " ", (Throwable)var7);
         }

         return scopes;
      }
   }

   private static List<ADSAuthScope> getAllScopesFromDB(JSONObject searchQuery, JSONObject pagination) {
      List<ADSAuthScope> scopes = new ArrayList<>();

      try {
         String tableName = "ADSAuthScopes";
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(tableName));
         selectQuery.addSelectColumn(Column.getColumn(tableName, "*"));
         selectQuery.addSortColumn(new SortColumn(Column.getColumn(tableName, "SCOPE_NAME"), true));
         if (searchQuery != null) {
            Criteria criteria = null;
            if (searchQuery.has("NAME")) {
               String name = escapeSpecialChars(searchQuery.optString("NAME", null));
               criteria = new Criteria(Column.getColumn(tableName, "SCOPE_NAME"), name, 12, false);
            }

            selectQuery.setCriteria(criteria);
         }

         DataObject table = CommonUtil.getPersistence().get(selectQuery);
         if (!table.isEmpty()) {
            Iterator itr = table.getRows(tableName);
            String description = null;
            if (searchQuery != null && searchQuery.has("DESCRIPTION")) {
               description = searchQuery.optString("DESCRIPTION", null);
            }

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               ADSAuthScope scope = getInstance((Long)row.get("SCOPE_ID"));
               boolean hasDescription = description == null || StringUtils.containsIgnoreCase(scope.getDescription(), description);
               if (hasDescription && scope.getMappedAPIs() != null && !scope.getMappedAPIs().isEmpty()) {
                  scopes.add(scope);
               }
            }
         }

         if (pagination != null) {
            CommonUtil.getPaginationDetails(scopes.size(), pagination.getInt("currentPage"), pagination.getInt("pageLimit"), pagination);
            if (pagination.getInt("pageLimit") < scopes.size()) {
               scopes = scopes.subList((int)pagination.getLong("startIndex") - 1, (int)pagination.getLong("endIndex"));
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, " ", (Throwable)var11);
      }

      return scopes;
   }

   public static Set<Long> getScopes(List roles) {
      Set<Long> scopeIDs = new HashSet<>();

      try {
         if (!roles.isEmpty()) {
            List<Long> roleIds = new ArrayList<>();

            for (Object roleName : roles) {
               Long roleId = AuthUtil.getRoleId((String)roleName);
               roleIds.add(roleId);
            }

            List<String> tableList = Arrays.asList("ADSAuthScopes", "ADSAuthScopeVsRole", "ADSAuthScopeVsAPI", "ADSProductAPIs");
            Criteria criteria = new Criteria(Column.getColumn("ADSAuthScopeVsRole", "ROLE_ID"), roleIds.toArray(), 8)
               .and(new Criteria(Column.getColumn("ADSProductAPIs", "IS_API_EXPOSED"), true, 0));
            DataObject table = CommonUtil.getPersistence().get(tableList, criteria);
            if (!table.isEmpty()) {
               Iterator itr = table.getRows("ADSAuthScopeVsRole");

               while (itr.hasNext()) {
                  Row row = (Row)itr.next();
                  scopeIDs.add((Long)row.get("SCOPE_ID"));
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return scopeIDs;
   }

   public static JSONObject getAllScopes(JSONObject scopeDetails) {
      JSONObject scopes = new JSONObject();
      List<Long> productIDs = new ArrayList<>();
      JSONObject featureDetails = FeatureUtil.getFeatures("API_EXPOSE");
      Iterator itr = featureDetails.keys();

      while (itr.hasNext()) {
         productIDs.add(Long.valueOf((String)itr.next()));
      }

      try {
         for (Long productID : productIDs) {
            if (CommonUtil.getProductTagName(productID).equals(scopeDetails.optString("tagName", null))) {
               if (CommonUtil.getProductTagName().equals(scopeDetails.optString("tagName", null))) {
                  scopes = getScopes(scopeDetails);
               } else {
                  try {
                     Properties params = new Properties();
                     params.put("scopeDetails", scopeDetails);
                     RestAPI api = new RestAPI();
                     api.execute(productID, "GET_API_SCOPES", params);
                     scopes = api.getResponseJSON();
                  } catch (ConnectException var9) {
                     logger.log(Level.INFO, "Unable to make connection to integrated product. ");
                  } catch (Exception var10) {
                     logger.log(Level.INFO, " ", (Throwable)var10);
                  }
               }
               break;
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, " ", (Throwable)var11);
      }

      return scopes;
   }

   public static JSONObject getScopes(JSONObject query) {
      JSONObject scopeDetails = new JSONObject();

      try {
         JSONObject pagination = new JSONObject();
         CommonUtil.getPaginationDetails(DBUtil.getCount("ADSAuthScopes", null), query.getInt("currentPage"), query.getInt("pageLimit"), pagination);
         JSONObject searchQuery = null;
         if (query.has("filter")) {
            searchQuery = query.getJSONObject("filter");
         }

         List<ADSAuthScope> scopes = getAllScopes(searchQuery, pagination);
         JSONArray scopeArray = new JSONArray();

         for (ADSAuthScope scope : scopes) {
            scopeArray.put(new JSONObject(scope.toString()));
         }

         scopeDetails.put("scopes", scopeArray);
         scopeDetails.put("paginationDetails", pagination);
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return scopeDetails;
   }

   public static JSONArray getSortedAuthScopes(Set<ADSAuthScope> scopes) {
      ArrayList<String> scopeNames = new ArrayList<>();

      for (ADSAuthScope scope : scopes) {
         scopeNames.add(scope.getName());
      }

      Collections.sort(scopeNames);
      return new JSONArray(scopeNames);
   }

   public static String escapeSpecialChars(String query) {
      return query.replaceAll("\\*", "\\\\*").replaceAll("\\?", "\\\\?");
   }

   public static Set<Long> getMappedAPIs(Set<Long> roles) {
      List<String> tableList = new ArrayList<>();
      tableList.add("ADSAuthScopes");
      tableList.add("ADSAuthScopeVsRole");
      tableList.add("ADSAuthScopeVsAPI");
      tableList.add("ADSProductAPIs");
      Criteria criteria = new Criteria(Column.getColumn("ADSAuthScopeVsRole", "ROLE_ID"), roles.toArray(), 8)
         .and(new Criteria(Column.getColumn("ADSProductAPIs", "IS_API_EXPOSED"), false, 0));
      return getMappedAPIs(tableList, criteria);
   }

   public static Set<Long> getMappedAPIs(Long productId) {
      List<String> tableList = new ArrayList<>();
      tableList.add("ADSAuthScopes");
      tableList.add("ADSAuthScopeVsProduct");
      tableList.add("ADSAuthScopeVsAPI");
      tableList.add("ADSProductAPIs");
      Criteria criteria = new Criteria(Column.getColumn("ADSAuthScopeVsProduct", "PRODUCT_ID"), productId, 0)
         .and(new Criteria(Column.getColumn("ADSProductAPIs", "IS_API_EXPOSED"), false, 0));
      return getMappedAPIs(tableList, criteria);
   }

   private static Set<Long> getMappedAPIs(List<String> tableList, Criteria criteria) {
      Set<Long> apiIds = new HashSet<>();

      try {
         DataObject table = CommonUtil.getPersistence().get(tableList, criteria);
         if (!table.isEmpty()) {
            Iterator itr = table.getRows("ADSAuthScopeVsAPI");

            while (itr.hasNext()) {
               Long apiId = (Long)((Row)itr.next()).get("API_ID");
               apiIds.add(apiId);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Unable to get mapped APIs. ", (Throwable)var6);
      }

      return apiIds;
   }

   static {
      try {
         setADSAuthTokenInterface(ADSObjectBuilder.getInstance().getADSAuthTokenInterfaceImpl());
      } catch (Exception var1) {
         logger.log(Level.INFO, "Unable to get ADSAuthTokenInterfaceImpl class. ", (Throwable)var1);
      }
   }
}
