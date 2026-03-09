package com.manageengine.ads.fw.authorization.authtoken;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSAuthTokenHandler {
   private static JSONObject configParams;
   public static final String NEVER_EXPIRES = "-1";
   public static final String NEVER_ACCESSED = "-";
   private static ADSAuthTokenInterface adsAuthTokenInterface;
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static ADSAuthTokenInterface getADSAuthTokenInterface() {
      return adsAuthTokenInterface;
   }

   public static void setADSAuthTokenInterface(ADSAuthTokenInterface adsAuthTokenInterface) {
      ADSAuthTokenHandler.adsAuthTokenInterface = adsAuthTokenInterface;
   }

   public static ADSAuthToken getInstance(Long authtokenId) {
      ADSAuthToken authtoken = new ADSAuthToken();
      authtoken.setId(authtokenId);
      return read(authtoken, true);
   }

   public static ADSAuthToken getInstance(String authtoken) {
      ADSAuthToken authtokenObj = new ADSAuthToken();
      if (authtoken.contains("*")) {
         authtokenObj.setScrambledToken(authtoken);
      } else {
         authtokenObj.setToken(authtoken);
      }

      return read(authtokenObj, true);
   }

   public static ADSAuthToken getRefreshTokenInstance(String token) {
      ADSAuthToken authToken = new ADSAuthToken();
      authToken.setTokenType(ADSAuthToken.TokenType.REFRESH_TOKEN);
      authToken.setToken(token);
      return getInstance(authToken);
   }

   public static ADSAuthToken getAccessTokenInstance(String token) {
      ADSAuthToken authToken = new ADSAuthToken();
      authToken.setTokenType(ADSAuthToken.TokenType.ACCESS_TOKEN);
      authToken.setToken(token);
      return getInstance(authToken);
   }

   public static ADSAuthToken getInstance(ADSAuthToken authToken) {
      return read(authToken, false);
   }

   private static ADSAuthToken read(ADSAuthToken adsAuthToken, boolean isApiExposed) {
      String tableName = "ADSAuthTokens";
      List<String> tableList = new ArrayList<>();
      tableList.add(tableName);
      tableList.add("ADSAuthTokenVsScope");
      Criteria criteria;
      if (adsAuthToken.getId() != null) {
         criteria = new Criteria(Column.getColumn(tableName, "AUTH_TOKEN_ID"), adsAuthToken.getId(), 0);
      } else {
         criteria = new Criteria(Column.getColumn(tableName, "AUTH_TOKEN"), adsAuthToken.getToken(), 0);
      }

      try {
         DataObject table = CommonUtil.getPersistence().get(tableList, criteria);
         if (table.isEmpty() && !adsAuthToken.getTokenType().equals(ADSAuthToken.TokenType.AUTH_TOKEN)) {
            table = CommonUtil.getPersistence().get("ADSAuthTokens", criteria);
         }

         if (!table.isEmpty()) {
            Row row = table.getFirstRow(tableName);
            adsAuthToken.setId((Long)row.get("AUTH_TOKEN_ID"));
            String authtoken = (String)row.get("AUTH_TOKEN");
            adsAuthToken.setToken(authtoken);
            String scrambledToken = authtoken.substring(0, 4) + StringUtils.repeat("*", 16) + authtoken.substring(authtoken.length() - 4);
            adsAuthToken.setScrambledToken(scrambledToken);
            adsAuthToken.setCreationTime(new Timestamp((Long)row.get("CREATION_TIME")));
            Timestamp expirationTime = row.get("EXPIRATION_TIME") != null ? new Timestamp((Long)row.get("EXPIRATION_TIME")) : null;
            adsAuthToken.setExpirationTime(expirationTime);
            int authtokenState = (Integer)row.get("AUTH_TOKEN_STATE");
            ADSAuthToken.TokenState tokenState = ADSAuthToken.TokenState.getInstance(authtokenState);
            boolean isRevoked = tokenState.isRevoked();
            boolean isExpired = tokenState.isExpired();
            if (!isExpired && expirationTime != null) {
               Timestamp now = new Timestamp(System.currentTimeMillis());
               if (expirationTime.before(now)) {
                  tokenState = isRevoked ? ADSAuthToken.TokenState.REVOKED_AND_EXPIRED : ADSAuthToken.TokenState.EXPIRED;
                  row.set("AUTH_TOKEN_STATE", tokenState.getValue());
                  table.updateRow(row);
                  table = CommonUtil.getPersistence().update(table);
               }
            }

            adsAuthToken.setTokenState(tokenState);
            adsAuthToken.setAccountId((Long)row.get("ACCOUNT_ID"));
            adsAuthToken.setTokenType(ADSAuthToken.TokenType.getInstance((Integer)row.get("TOKEN_TYPE")));
            adsAuthToken.setProductId((Long)row.get("PRODUCT_ID"));
            Set<ADSAuthScope> scopes = new HashSet<>();
            Iterator itr = table.getRows("ADSAuthTokenVsScope", row);

            while (itr.hasNext()) {
               Row scopeRow = (Row)itr.next();
               ADSAuthScope scope = ADSAuthScopeHandler.getInstance((Long)scopeRow.get("SCOPE_ID"), isApiExposed);
               scopes.add(scope);
            }

            adsAuthToken.setScopes(scopes);
         }

         if (isApiExposed) {
            tableList = new ArrayList<>();
            tableList.add(tableName);
            tableList.add("ADSAuthTokenAudit");
            table = CommonUtil.getPersistence().get(tableList, criteria);
            if (!table.isEmpty()) {
               table.sortRows("ADSAuthTokenAudit", new SortColumn[]{new SortColumn(Column.getColumn("ADSAuthTokenAudit", "ACCESSED_TIME"), false)});
               adsAuthToken.setLastAccessedTime(new Timestamp((Long)table.getFirstRow("ADSAuthTokenAudit").get("ACCESSED_TIME")));
            }
         }
      } catch (Exception var18) {
         logger.log(Level.INFO, "Unable to read authtoken details from database. ", (Throwable)var18);
         adsAuthToken.setId(null);
      }

      return adsAuthToken;
   }

   public static void setInstance(ADSAuthToken authtoken) {
      write(authtoken);
   }

   private static void write(ADSAuthToken authtoken) {
      try {
         String tableName = "ADSAuthTokens";
         DataObject table = null;
         Row row = null;
         if (authtoken.getId() == null) {
            table = CommonUtil.getPersistence().get(tableName, (Criteria)null);
            row = new Row(tableName);
            row.set("AUTH_TOKEN", authtoken.getToken());
            row.set("CREATION_TIME", authtoken.getCreationTime().getTime());
            Long expirationTime = authtoken.getExpirationTime() != null ? authtoken.getExpirationTime().getTime() : null;
            row.set("EXPIRATION_TIME", expirationTime);
            row.set("AUTH_TOKEN_STATE", authtoken.getTokenState().getValue());
            row.set("ACCOUNT_ID", authtoken.getAccountId());
            row.set("TOKEN_TYPE", authtoken.getTokenType().getValue());
            row.set("PRODUCT_ID", authtoken.getProductId());
            row.set("IS_FETCHED", authtoken.isFetched());
            table.addRow(row);
            table = CommonUtil.getPersistence().update(table);
            authtoken.setId((Long)table.getRow(tableName, row).get("AUTH_TOKEN_ID"));
            if (authtoken.getScopes() != null) {
               String scopeTableName = "ADSAuthTokenVsScope";
               DataObject scopeTable = CommonUtil.getPersistence().get(scopeTableName, (Criteria)null);

               for (ADSAuthScope scope : authtoken.getScopes()) {
                  Row scopeRow = new Row(scopeTableName);
                  scopeRow.set("AUTH_TOKEN_ID", authtoken.getId());
                  scopeRow.set("SCOPE_ID", scope.getId());
                  scopeTable.addRow(scopeRow);
               }

               CommonUtil.getPersistence().update(scopeTable);
            }
         } else {
            Criteria criteria = new Criteria(Column.getColumn(tableName, "AUTH_TOKEN_ID"), authtoken.getId(), 0);
            table = CommonUtil.getPersistence().get(tableName, criteria);
            row = table.getFirstRow(tableName);
            row.set("AUTH_TOKEN_STATE", authtoken.getTokenState().getValue());
            row.set("ACCOUNT_ID", authtoken.getAccountId());
            table.updateRow(row);
            table = CommonUtil.getPersistence().update(table);
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "Unable to write authtoken details to database. ", (Throwable)var10);
      }
   }

   public static List<ADSAuthToken> getAuthTokens(JSONObject tokenParams) {
      return getAuthTokens(tokenParams, null);
   }

   public static List<ADSAuthToken> getAuthTokens(JSONObject tokenParams, Long accountId) {
      List<ADSAuthToken> tokens = new ArrayList<>();

      try {
         ADSAuthToken.TokenState tokenState = null;
         if (tokenParams.has("tokenState")) {
            tokenState = ADSAuthToken.TokenState.getInstance(tokenParams.getInt("tokenState"));
         }

         String tableName = "ADSAuthTokens";
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(tableName));
         selectQuery.addSelectColumn(Column.getColumn(tableName, "*"));
         Criteria criteria = getCriteria(tokenState);
         ADSAuthTokenInterface adsAuthTokenInterface = getADSAuthTokenInterface();
         if (accountId != null || adsAuthTokenInterface != null && !adsAuthTokenInterface.canShowAllToken()) {
            Criteria tokenBehaviorCriteria = new Criteria(
               Column.getColumn(tableName, "ACCOUNT_ID"), accountId != null ? accountId : adsAuthTokenInterface.getAccountID(), 0
            );
            criteria = criteria != null ? criteria.and(tokenBehaviorCriteria) : tokenBehaviorCriteria;
         }

         selectQuery.setCriteria(criteria);
         DataObject table = CommonUtil.getPersistence().get(selectQuery);
         if (!table.isEmpty()) {
            Iterator itr = table.getRows(tableName);

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               tokens.add(getInstance((String)row.get("AUTH_TOKEN")));
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, " ", (Throwable)var11);
      }

      return tokens;
   }

   public static Criteria getCriteria(ADSAuthToken.TokenState tokenState) {
      String tableName = "ADSAuthTokens";
      Criteria criteria = new Criteria(Column.getColumn(tableName, "TOKEN_TYPE"), ADSAuthToken.TokenType.AUTH_TOKEN.getValue(), 0);
      if (tokenState == null) {
         return criteria;
      } else {
         if (tokenState.equals(ADSAuthToken.TokenState.ACTIVE)) {
            criteria = criteria.and(new Criteria(Column.getColumn(tableName, "AUTH_TOKEN_STATE"), ADSAuthToken.TokenState.ACTIVE.getValue(), 0));
         } else if (tokenState.equals(ADSAuthToken.TokenState.EXPIRED)) {
            criteria = criteria.and(
               new Criteria(Column.getColumn(tableName, "AUTH_TOKEN_STATE"), ADSAuthToken.TokenState.EXPIRED.getValue(), 0)
                  .or(new Criteria(Column.getColumn(tableName, "AUTH_TOKEN_STATE"), ADSAuthToken.TokenState.REVOKED_AND_EXPIRED.getValue(), 0))
            );
         } else if (tokenState.equals(ADSAuthToken.TokenState.REVOKED)) {
            criteria = criteria.and(
               new Criteria(Column.getColumn(tableName, "AUTH_TOKEN_STATE"), ADSAuthToken.TokenState.REVOKED.getValue(), 0)
                  .or(new Criteria(Column.getColumn(tableName, "AUTH_TOKEN_STATE"), ADSAuthToken.TokenState.REVOKED_AND_EXPIRED.getValue(), 0))
            );
         }

         return criteria;
      }
   }

   public static JSONArray getAudits(JSONObject auditParams, Long authtokenId) {
      JSONArray auditDetails = new JSONArray();

      try {
         String tableName = "ADSAuthTokenAudit";
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSAuthTokenAudit");
         tableList.add("ADSProductAPIs");
         Criteria criteria = new Criteria(Column.getColumn("ADSAuthTokenAudit", "AUTH_TOKEN_ID"), authtokenId, 0);
         if (auditParams.has("filter")) {
            Long fromDate = convertToDefaultTimeZone(auditParams.optString("TIME_ZONE", null), auditParams.getJSONObject("filter").optString("fromDate", null))
               .getTime();
            Long toDate = convertToDefaultTimeZone(auditParams.optString("TIME_ZONE", null), auditParams.getJSONObject("filter").optString("toDate", null))
               .getTime();
            criteria = criteria.and(new Criteria(Column.getColumn("ADSAuthTokenAudit", "ACCESSED_TIME"), fromDate, 4));
            criteria = criteria.and(new Criteria(Column.getColumn("ADSAuthTokenAudit", "ACCESSED_TIME"), toDate, 6));
         }

         DataObject table = CommonUtil.getPersistence().get(tableList, criteria);
         if (!table.isEmpty()) {
            Iterator itr = table.getRows("ADSAuthTokenAudit");

            while (itr.hasNext()) {
               JSONObject auditDetail = new JSONObject();
               Row row = (Row)itr.next();
               auditDetail.put("ACCESSED_TIME", row.get("ACCESSED_TIME"));
               auditDetail.put("ipAddress", row.get("IP_ADDRESS"));
               auditDetail.put("userAgent", row.get("USER_AGENT"));
               Row apiRow = table.getRow("ADSProductAPIs", row);
               auditDetail.put("apiUrl", apiRow.get("API_URL"));
               auditDetails.put(auditDetail);
            }
         }

         JSONUtil.sortJSONArray(auditDetails, "ACCESSED_TIME");

         for (int i = 0; i < auditDetails.length(); i++) {
            JSONObject auditDetail = auditDetails.getJSONObject(i);
            Date accessedDateTime = new Date(auditDetail.getLong("ACCESSED_TIME"));
            String dateTimeFormat = auditParams.optString("DATE_TIME_FORMAT", null);
            int pos = dateTimeFormat.contains(" hh") ? dateTimeFormat.indexOf(" hh") : dateTimeFormat.indexOf(" HH");
            String dateOnly = dateTimeFormat.substring(0, pos);
            String timeOnly = dateTimeFormat.substring(pos + 1);
            Calendar cal = Calendar.getInstance();
            cal.setTime(accessedDateTime);
            SimpleDateFormat dateFormatter = new SimpleDateFormat(dateOnly, I18NUtil.getDefaultLocale());
            SimpleDateFormat timeFormatter = new SimpleDateFormat(timeOnly.replace("z", ""), I18NUtil.getDefaultLocale());
            auditDetail.put("accessedDate", dateFormatter.format(cal.getTime()));
            auditDetail.put("accessedTime", timeFormatter.format(cal.getTime()));
            auditDetails.put(i, auditDetail);
         }
      } catch (Exception var17) {
         logger.log(Level.INFO, " ", (Throwable)var17);
      }

      return auditDetails;
   }

   private static Date convertToDefaultTimeZone(String fromTimeZone, String dateString) {
      try {
         SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy hh:mm a");
         sdf.setTimeZone(TimeZone.getTimeZone(fromTimeZone));
         return sdf.parse(dateString);
      } catch (Exception var3) {
         logger.log(Level.INFO, "Unable to convert to default timezone. ", (Throwable)var3);
         return null;
      }
   }

   public static void updateAudits(HttpServletRequest request, Long authtokenId) {
      long accessedTime = System.currentTimeMillis();
      String ipAddress = request.getRemoteAddr();
      String userAgent = request.getHeader("User-Agent");
      userAgent = userAgent.substring(0, Math.min(userAgent.length(), 256));
      String tableName = "ADSAuthTokenAudit";

      try {
         long apiId = (Long)request.getAttribute("API_ID");
         DataObject table = CommonUtil.getPersistence().get(tableName, (Criteria)null);
         Row row = new Row(tableName);
         row.set("ACCESSED_TIME", accessedTime);
         row.set("IP_ADDRESS", ipAddress);
         row.set("USER_AGENT", userAgent);
         row.set("API_ID", apiId);
         row.set("AUTH_TOKEN_ID", authtokenId);
         table.addRow(row);
         CommonUtil.getPersistence().update(table);
      } catch (Exception var11) {
         logger.log(Level.INFO, "Unable to update authtoken audit details in database. ", (Throwable)var11);
      }
   }

   public static void deleteOldAuditsDetails(long retentionDays) {
      long todayMaxTimeMillis = TimeUtil.atEndOfDay(new Date()).getTime();
      long retentionDaysInMillis = todayMaxTimeMillis - TimeUnit.DAYS.toMillis(retentionDays);
      String tableName = "ADSAuthTokenAudit";

      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "ACCESSED_TIME"), retentionDaysInMillis, 7);
         CommonUtil.getPersistence().delete(criteria);
         logger.log(Level.INFO, "Removed audits older than " + retentionDays + " days");
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Failed to remove audits older than " + retentionDays + " days", (Throwable)var8);
      }
   }

   public static JSONObject getAllTokens(JSONObject tokenParams) {
      JSONObject tokenWithPagination = new JSONObject();
      List<Long> productIDs = new ArrayList<>();
      JSONObject featureDetails = FeatureUtil.getFeatures("API_EXPOSE");
      Iterator iterator = featureDetails.keys();

      while (iterator.hasNext()) {
         productIDs.add(Long.valueOf((String)iterator.next()));
      }

      try {
         long totalRecords = 0L;
         JSONArray tokens = new JSONArray();
         Iterator<Long> itr = productIDs.iterator();

         while (itr.hasNext()) {
            Long productID = itr.next();
            String tagName = CommonUtil.getProductTagName(productID);
            if (tokenParams.has("filter")) {
               tagName = tokenParams.getJSONObject("filter").optString("tagName", null);
               productID = CommonUtil.getProductIdByTagName(tagName);
            }

            if (!tagName.equals(CommonUtil.getProductTagName())) {
               try {
                  Properties params = new Properties();
                  params.put("tokenDetails", tokenParams);
                  RestAPI api = new RestAPI();
                  api.execute(productID, "GET_API_AUTH_TOKEN", params);
                  JSONObject token = api.getResponseJSON();
                  JSONObject paginationDetails = token.getJSONObject("paginationDetails");
                  totalRecords += paginationDetails.getLong("totalRecords");
               } catch (Exception var15) {
                  logger.log(Level.INFO, "Unable to make connection to integrated product. ");
                  itr.remove();
               }
            } else {
               JSONObject token = getTokens(tokenParams);
               if (token.has("tokenDetails")) {
                  JSONArray tokenDetails = token.getJSONArray("tokenDetails");

                  for (int i = 0; i < tokenDetails.length(); i++) {
                     tokens.put(tokenDetails.getJSONObject(i));
                  }
               }

               JSONObject paginationDetails = token.getJSONObject("paginationDetails");
               totalRecords += paginationDetails.getLong("totalRecords");
            }

            updateMETrack(productID, tokens);
            if (tokenParams.has("filter")) {
               break;
            }
         }

         JSONObject pagination = new JSONObject();
         CommonUtil.getPaginationDetails(totalRecords, tokenParams.getInt("currentPage"), tokenParams.getInt("pageLimit"), pagination);
         tokenWithPagination.put("paginationDetails", pagination);
         if (pagination.getInt("startIndex") > 0) {
            tokens = JSONUtil.sortJSONArray(
               tokens, tokenParams.getJSONObject("sortBy").optString("columnName", null), tokenParams.getJSONObject("sortBy").getBoolean("isAscending")
            );
            JSONArray paginatedTokens = new JSONArray();

            for (int i = pagination.getInt("startIndex") - 1; i < tokens.length() && i < pagination.getInt("endIndex"); i++) {
               paginatedTokens.put(tokens.getJSONObject(i));
            }

            tokens = paginatedTokens;
         }

         tokenWithPagination.put("tokens", tokens);
         JSONArray integratedProducts = new JSONArray();

         for (Long id : productIDs) {
            JSONObject productDetail = new JSONObject();
            productDetail.put("displayName", CommonUtil.getProductDisplayName(id));
            productDetail.put("tagName", CommonUtil.getProductTagName(id));
            integratedProducts.put(productDetail);
         }

         tokenWithPagination.put("productDetails", integratedProducts);
      } catch (Exception var16) {
         logger.log(Level.INFO, " ", (Throwable)var16);
      }

      return tokenWithPagination;
   }

   public static JSONObject getTokens(JSONObject tokenParams) {
      JSONObject tokenWithPagination = new JSONObject();
      JSONArray tokenDetails = new JSONArray();
      List<ADSAuthToken> authtokens = getAuthTokens(tokenParams);
      String locStr = tokenParams.optString("LOCALE", null);
      Locale locale = new Locale(locStr);

      for (ADSAuthToken authtoken : authtokens) {
         try {
            JSONObject tokenDetail = new JSONObject();
            tokenDetail.put("authtokenId", authtoken.getId());
            tokenDetail.put("scrambledToken", authtoken.getScrambledToken());
            tokenDetail.put("scopes", ADSAuthScopeHandler.getSortedAuthScopes(authtoken.getScopes()));
            tokenDetail.put("tagName", CommonUtil.getProductTagName());
            tokenDetail.put("componentName", CommonUtil.getProductDisplayName());
            tokenDetail = JSONUtil.appendJSON(tokenDetail, TimeUtil.getConfiguredSettings());
            String createdOn = TimeUtil.convertToTimeZone(new Date(authtoken.getCreationTime().getTime()), locale);
            tokenDetail.put("createdOn", createdOn);
            String expiresOn = authtoken.getExpirationTime() != null ? TimeUtil.convertToTimeZone(new Date(authtoken.getExpirationTime().getTime())) : "-1";
            tokenDetail.put("expiresOn", expiresOn);
            boolean hasAudit = authtoken.getLastAccessedTime() != null;
            tokenDetail.put("hasAudit", hasAudit);
            String lastAccessedTime = hasAudit ? TimeUtil.convertToTimeZone(new Date(authtoken.getLastAccessedTime().getTime())) : "-";
            tokenDetail.put("lastAccessedTime", lastAccessedTime);
            if (hasAudit) {
               SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.ENGLISH);
               Date configuredDateTime = new Date(authtoken.getLastAccessedTime().getTime());
               tokenDetail.put("auditFromDate", sdf.format(TimeUtil.atStartOfDay(configuredDateTime)));
               tokenDetail.put("auditToDate", sdf.format(TimeUtil.atEndOfDay(configuredDateTime)));
               tokenDetail.put("auditMinDate", sdf.format(new Date(authtoken.getCreationTime().getTime())));
            }

            tokenDetail.put("isRevoked", authtoken.getTokenState().isRevoked());
            tokenDetail.put("isExpired", authtoken.getTokenState().isExpired());
            tokenDetail.put("CREATION_TIME", authtoken.getCreationTime().getTime());
            tokenDetail.put("EXPIRATION_TIME", authtoken.getExpirationTime() != null ? authtoken.getExpirationTime().getTime() : Long.MAX_VALUE);
            tokenDetail.put("LAST_ACCESSED_TIME", authtoken.getLastAccessedTime() != null ? authtoken.getLastAccessedTime().getTime() : Long.MIN_VALUE);
            tokenDetails.put(tokenDetail);
            tokenWithPagination.put("tokenDetails", tokenDetails);
         } catch (Exception var16) {
            logger.log(Level.INFO, " ", (Throwable)var16);
         }
      }

      try {
         ADSAuthToken.TokenState tokenState = null;
         if (tokenParams.has("tokenState")) {
            tokenState = ADSAuthToken.TokenState.getInstance(tokenParams.getInt("tokenState"));
         }

         JSONObject pagination = new JSONObject();
         long totalRecords = adsAuthTokenInterface.canShowAllToken() ? DBUtil.getCount("ADSAuthTokens", getCriteria(tokenState)) : authtokens.size();
         CommonUtil.getPaginationDetails(totalRecords, tokenParams.getInt("currentPage"), tokenParams.getInt("pageLimit"), pagination);
         tokenWithPagination.put("paginationDetails", pagination);
      } catch (Exception var15) {
         logger.log(Level.INFO, " ", (Throwable)var15);
      }

      return tokenWithPagination;
   }

   public static String generateToken(JSONObject tokenDetails) throws Exception {
      JSONArray scopeList = tokenDetails.getJSONArray("scopes");
      Set<ADSAuthScope> scopes = ADSAuthScopeHandler.getScopes(scopeList);
      Timestamp expirationTime = null;
      if (!tokenDetails.optString("expires").equals("-1")) {
         SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
         Calendar calendar = Calendar.getInstance();
         calendar.setTime(sdf.parse(tokenDetails.optString("expires", null)));
         expirationTime = new Timestamp(calendar.getTimeInMillis());
         if (calendar.getTimeInMillis() < System.currentTimeMillis()) {
            throw new Exception("ads.admin.apisettings.invalid_token");
         }
      }

      Long accountId = adsAuthTokenInterface.getAccountID();
      ADSAuthToken authtoken = new ADSAuthToken(scopes, expirationTime, accountId);
      String tagName = tokenDetails.optString("tagName", null);
      Long productID = CommonUtil.getProductIdByTagName(tagName);
      authtoken.setProductId(productID);
      setInstance(authtoken);
      return authtoken.getToken();
   }

   public static boolean removeAllTokens(Long productId, Long accountId) {
      return removeAllTokens(true, productId, accountId);
   }

   public static boolean removeAllTokens(boolean skipAuthTokenRemoval, Long productId, Long... accountId) {
      if (productId == null) {
         return false;
      } else {
         try {
            Criteria criteria = new Criteria(Column.getColumn("ADSAuthTokens", "PRODUCT_ID"), productId, 0);
            if (skipAuthTokenRemoval) {
               criteria = criteria.and(new Criteria(Column.getColumn("ADSAuthTokens", "TOKEN_TYPE"), ADSAuthToken.TokenType.AUTH_TOKEN.getValue(), 1));
            }

            if (accountId != null) {
               criteria = criteria.and(new Criteria(Column.getColumn("ADSAuthTokens", "ACCOUNT_ID"), accountId, 8));
            }

            CommonUtil.getPersistence().delete(criteria);
            return true;
         } catch (Exception var4) {
            logger.log(Level.INFO, "Unable to remove token. ", (Throwable)var4);
            return false;
         }
      }
   }

   public static boolean removeToken(ADSAuthToken authToken) {
      if (authToken.getProductId() == null) {
         return false;
      } else {
         try {
            Criteria criteria = new Criteria(Column.getColumn("ADSAuthTokens", "PRODUCT_ID"), authToken.getProductId(), 0);
            criteria = criteria.and(new Criteria(Column.getColumn("ADSAuthTokens", "IS_FETCHED"), authToken.isFetched(), 0));
            criteria = criteria.and(new Criteria(Column.getColumn("ADSAuthTokens", "ACCOUNT_ID"), authToken.getAccountId(), 0));
            criteria = criteria.and(new Criteria(Column.getColumn("ADSAuthTokens", "TOKEN_TYPE"), authToken.getTokenType().getValue(), 0));
            CommonUtil.getPersistence().delete(criteria);
            return true;
         } catch (Exception var2) {
            logger.log(Level.INFO, "Unable to remove token. ", (Throwable)var2);
            return false;
         }
      }
   }

   public static void updateMETrack(long productId, JSONArray tokens) {
      try {
         String tagName = CommonUtil.getProductTagName(productId);
         int expiredTokens = 0;
         int revokedTokens = 0;
         int totalTokens = 0;

         for (int i = 0; i < tokens.length(); i++) {
            JSONObject eachToken = tokens.getJSONObject(i);
            if (eachToken.optString("tagName").equalsIgnoreCase(tagName)) {
               totalTokens++;
               if (eachToken.getBoolean("isExpired") && !eachToken.getBoolean("isRevoked")) {
                  expiredTokens++;
               } else if (!eachToken.getBoolean("isExpired") && eachToken.getBoolean("isRevoked")) {
                  revokedTokens++;
               }
            }
         }

         if (totalTokens <= 0) {
            return;
         }

         if (!FeatureUtil.getProductFeatureStatus(productId, "API_EXPOSE")) {
            FeatureUtil.setProductFeatureStatus("API_EXPOSE", true, null, productId);
         }

         JSONObject meTrackDetails = FeatureUtil.getFeatureAudit(productId, "API_EXPOSE");
         int activeTokens = totalTokens - expiredTokens - revokedTokens;
         if (meTrackDetails.has("active") && meTrackDetails.getInt("active") < activeTokens
            || meTrackDetails.has("expired") && meTrackDetails.getInt("expired") < expiredTokens
            || meTrackDetails.has("revoked") && meTrackDetails.getInt("revoked") < revokedTokens
            || meTrackDetails.isNull("active")) {
            meTrackDetails.put("active", activeTokens);
            meTrackDetails.put("expired", expiredTokens);
            meTrackDetails.put("revoked", revokedTokens);
            meTrackDetails.put("total", totalTokens);
            FeatureUtil.addFeatureAudit(productId, "API_EXPOSE", meTrackDetails);
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Unable to update API Settings METrack details. ", (Throwable)var9);
      }
   }

   public static ADSAuthToken fetchAccessToken(Long productId) throws Exception {
      Long accountId = AuthUtil.getUserCredential() != null ? AuthUtil.getUserCredential().getAccountId() : null;
      ADSAuthToken accessToken = getToken(productId, accountId, ADSAuthToken.TokenType.ACCESS_TOKEN);
      if (accessToken.isValid()) {
         return accessToken;
      } else {
         removeToken(accessToken);
         ADSAuthToken refreshToken = getToken(productId, accountId, ADSAuthToken.TokenType.REFRESH_TOKEN);
         if (refreshToken.isValid()) {
            logger.info("Going to fetch the access token using the refresh token...");
            RestAPI restAPI = new RestAPI();
            Properties headers = new Properties();
            headers.setProperty("Authorization", "FwToken " + refreshToken.getToken());
            restAPI.setRequestHeaders(headers);
            restAPI.execute(productId, "GET_ACCESS_TOKEN", new Properties());
            if (restAPI.isCommunicationFailed()) {
               throw new Exception(restAPI.getResponseText());
            }

            JSONObject result = restAPI.getResponseJSON();
            if (result.has("ACCESS_TOKEN")) {
               logger.info("Successfully fetched the access token.");
               return saveAccessToken(productId, accountId, result);
            }
         }

         removeToken(refreshToken);
         logger.info("Going to fetch both the refresh and access token using HS_KEY...");
         RestAPI restAPIx = new RestAPI();
         restAPIx.execute(productId, "GET_REFRESH_TOKEN");
         JSONObject result = restAPIx.getResponseJSON();
         if (!restAPIx.isCommunicationFailed() && result.has("REFRESH_TOKEN") && result.has("ACCESS_TOKEN")) {
            logger.info("Fetched both the refresh and access token.");
            saveRefreshToken(productId, accountId, result);
            return saveAccessToken(productId, accountId, result);
         } else {
            throw new Exception(restAPIx.getResponseText());
         }
      }
   }

   public static ADSAuthToken getToken(Long productId, Long accountId, ADSAuthToken.TokenType tokenType) {
      ADSAuthToken token = new ADSAuthToken();
      token.setFetched(true);

      try {
         String tableName = "ADSAuthTokens";
         Criteria criteria = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), productId, 0)
            .and(new Criteria(Column.getColumn(tableName, "IS_FETCHED"), true, 0))
            .and(new Criteria(Column.getColumn(tableName, "ACCOUNT_ID"), accountId, 0))
            .and(new Criteria(Column.getColumn(tableName, "TOKEN_TYPE"), tokenType.getValue(), 0));
         DataObject authTokenDO = CommonUtil.getPersistence().get(tableName, criteria);
         if (!authTokenDO.isEmpty()) {
            token = getTokenDataFromDB(authTokenDO, token);
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Unable to get token from db. ", (Throwable)var7);
      }

      return token;
   }

   public static synchronized ADSAuthToken generateRefreshToken(Long productId, Long accountId) {
      long expirationTime = getExpirationTime(ADSAuthToken.TokenType.REFRESH_TOKEN);
      return generateToken(productId, accountId, ADSAuthToken.TokenType.REFRESH_TOKEN, expirationTime);
   }

   public static synchronized ADSAuthToken generateAccessToken(Long productId, Long accountId) {
      long expirationTime = getExpirationTime(ADSAuthToken.TokenType.ACCESS_TOKEN);
      return generateToken(productId, accountId, ADSAuthToken.TokenType.ACCESS_TOKEN, expirationTime);
   }

   public static ADSAuthToken generateToken(Long productId, Long accountId, ADSAuthToken.TokenType tokenType, long expirationTime) {
      ADSAuthToken token = new ADSAuthToken();
      token.setTokenType(tokenType);
      token.setProductId(productId);
      token.setAccountId(accountId);
      token.setExpirationTime(new Timestamp(expirationTime));
      token.setFetched(false);
      removeToken(token);
      setInstance(token);
      return token;
   }

   public static long getExpirationTime(ADSAuthToken.TokenType tokenType) {
      int seconds = getExpiryDuration(tokenType);
      Calendar calendar = Calendar.getInstance();
      calendar.add(13, seconds);
      return calendar.getTimeInMillis();
   }

   public static int getExpiryDuration(ADSAuthToken.TokenType tokenType) {
      if (tokenType.equals(ADSAuthToken.TokenType.REFRESH_TOKEN)) {
         return Integer.parseInt(getConfigParam(CommonUtil.getProductId(), "REFRESH_TOKEN_EXPIRY_DURATION", "864000"));
      } else {
         return tokenType.equals(ADSAuthToken.TokenType.ACCESS_TOKEN)
            ? Integer.parseInt(getConfigParam(CommonUtil.getProductId(), "ACCESS_TOKEN_EXPIRY_DURATION", "28800"))
            : -1;
      }
   }

   public static ADSAuthToken saveRefreshToken(Long productId, Long accountId, JSONObject result) {
      try {
         String token = result.getJSONObject("REFRESH_TOKEN").optString("token", null);
         int expiryDuration = result.getJSONObject("REFRESH_TOKEN").getInt("expiryDuration");
         return saveToken(ADSAuthToken.TokenType.REFRESH_TOKEN, token, productId, accountId, expiryDuration);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Unable to copy refresh token.", (Throwable)var5);
         return null;
      }
   }

   public static ADSAuthToken saveAccessToken(Long productId, Long accountId, JSONObject result) {
      try {
         String token = result.getJSONObject("ACCESS_TOKEN").optString("token", null);
         int expiryDuration = result.getJSONObject("ACCESS_TOKEN").getInt("expiryDuration");
         return saveToken(ADSAuthToken.TokenType.ACCESS_TOKEN, token, productId, accountId, expiryDuration);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Unable to copy access token.", (Throwable)var5);
         return null;
      }
   }

   public static ADSAuthToken saveToken(ADSAuthToken.TokenType tokenType, String token, Long productId, Long accountId, int expiryDuration) {
      ADSAuthToken authToken = new ADSAuthToken();
      authToken.setTokenType(tokenType);
      authToken.setToken(token);
      authToken.setProductId(productId);
      authToken.setAccountId(accountId);
      Calendar calendar = Calendar.getInstance();
      calendar.add(13, expiryDuration);
      authToken.setExpirationTime(new Timestamp(calendar.getTimeInMillis()));
      authToken.setFetched(true);
      setInstance(authToken);
      return authToken;
   }

   public static String getFwToken(HttpServletRequest request) {
      String authzType = "FwToken ";
      String authz = request.getHeader("Authorization");
      return authz != null && authz.startsWith("FwToken ") ? authz.substring("FwToken ".length()) : null;
   }

   public static String getConfigParam(long productId, String paramName, String defaultValue) {
      try {
         JSONObject configParams = getConfigParams();
         if (!configParams.has(String.valueOf(productId))) {
            return defaultValue;
         } else {
            JSONObject productConfigParam = configParams.getJSONObject(String.valueOf(productId));
            return productConfigParam.optString(paramName, defaultValue);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Unable to get authtoken configuration params.", (Throwable)var6);
         return defaultValue;
      }
   }

   public static JSONObject getConfigParams() {
      if (configParams != null) {
         return configParams;
      } else {
         configParams = new JSONObject();
         String tableName = "ADSAuthTokenParams";

         try {
            DataObject table = CommonUtil.getPersistence().get("ADSAuthTokenParams", (Criteria)null);
            if (!table.isEmpty()) {
               Iterator itr = table.getRows("ADSAuthTokenParams");

               while (itr.hasNext()) {
                  Row row = (Row)itr.next();
                  String productId = String.valueOf(row.get("PRODUCT_ID"));
                  JSONObject productConfigParams = configParams.has(productId) ? configParams.getJSONObject(productId) : new JSONObject();
                  productConfigParams.put("MIN_THRESHOLD_DURATION", row.get("MIN_THRESHOLD_DURATION"));
                  productConfigParams.put("REFRESH_TOKEN_EXPIRY_DURATION", row.get("REFRESH_TOKEN_EXPIRY_DURATION"));
                  productConfigParams.put("ACCESS_TOKEN_EXPIRY_DURATION", row.get("ACCESS_TOKEN_EXPIRY_DURATION"));
                  configParams.put(productId, productConfigParams);
               }
            }
         } catch (Exception var6) {
            logger.log(Level.INFO, "Unable to get authtoken configuration params.", (Throwable)var6);
         }

         return configParams;
      }
   }

   public static void revokeAccountTokens(Long[] userIds) {
      Criteria aaaLoginCriteria = new Criteria(Column.getColumn("AaaLogin", "USER_ID"), userIds, 8);
      Iterator iterator = DBUtil.getRows("AaaLogin", aaaLoginCriteria);

      while (iterator.hasNext()) {
         Row aaaLoginRow = (Row)iterator.next();
         Long loginId = (Long)aaaLoginRow.get("LOGIN_ID");
         Criteria aaaAccountCriteria = new Criteria(Column.getColumn("AaaAccount", "LOGIN_ID"), loginId, 0);
         Long accountId = (Long)DBUtil.getColumnValue("AaaAccount", "ACCOUNT_ID", aaaAccountCriteria);
         revokeAccountTokens(accountId);
      }
   }

   public static void revokeAccountTokens(Long accountId) {
      try {
         JSONObject tokenParams = new JSONObject();
         tokenParams.put("tokenState", ADSAuthToken.TokenState.ACTIVE.getValue());

         for (ADSAuthToken authToken : getAuthTokens(tokenParams, accountId)) {
            authToken.setTokenState(ADSAuthToken.TokenState.REVOKED);
            setInstance(authToken);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Unable to revoke authtoken", (Throwable)var5);
      }
   }

   public static boolean isActiveAuthTokenAvailable(Long accountId) {
      JSONObject tokenParams = new JSONObject();
      tokenParams.put("tokenState", ADSAuthToken.TokenState.ACTIVE.getValue());
      List<ADSAuthToken> authTokens = getAuthTokens(tokenParams, accountId);
      return !authTokens.isEmpty();
   }

   public static ADSAuthToken getExternalApiAuthToken(Long productId, String scope) {
      ADSAuthToken token = new ADSAuthToken();

      try {
         DataObject authTokenDO = getExposedAPiTokenDO(productId, scope);
         if (!authTokenDO.isEmpty()) {
            token = getTokenDataFromDB(authTokenDO, token);
            ADSAuthScope authScope = new ADSAuthScope();
            authScope.setName(scope);
            Set<ADSAuthScope> scopes = new HashSet<>();
            scopes.add(authScope);
            token.setScopes(scopes);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception while fetching exposed api auth type: ", (Throwable)var6);
      }

      return token;
   }

   private static ADSAuthToken getTokenDataFromDB(DataObject table, ADSAuthToken token) throws Exception {
      String tableName = "ADSAuthTokens";
      Row row = table.getFirstRow(tableName);
      token.setId((Long)row.get("AUTH_TOKEN_ID"));
      String authtoken = (String)row.get("AUTH_TOKEN");
      token.setToken(authtoken);
      token.setCreationTime(new Timestamp((Long)row.get("CREATION_TIME")));
      Timestamp expirationTime = row.get("EXPIRATION_TIME") != null ? new Timestamp((Long)row.get("EXPIRATION_TIME")) : null;
      token.setExpirationTime(expirationTime);
      int authtokenState = (Integer)row.get("AUTH_TOKEN_STATE");
      ADSAuthToken.TokenState tokenState = ADSAuthToken.TokenState.getInstance(authtokenState);
      boolean isRevoked = tokenState.isRevoked();
      boolean isExpired = tokenState.isExpired();
      if (!isExpired && expirationTime != null) {
         int THRESHOLD_TIME = Integer.parseInt(getConfigParam(CommonUtil.getProductId(), "MIN_THRESHOLD_DURATION", "30")) * 1000;
         Timestamp now = new Timestamp(System.currentTimeMillis() - THRESHOLD_TIME);
         if (expirationTime.before(now)) {
            tokenState = isRevoked ? ADSAuthToken.TokenState.REVOKED_AND_EXPIRED : ADSAuthToken.TokenState.EXPIRED;
            row.set("AUTH_TOKEN_STATE", tokenState.getValue());
            table.updateRow(row);
            table = CommonUtil.getPersistence().update(table);
         }
      }

      token.setTokenState(tokenState);
      token.setAccountId((Long)row.get("ACCOUNT_ID"));
      token.setAccountId(row.get("ACCOUNT_ID") != null ? (Long)row.get("ACCOUNT_ID") : null);
      token.setTokenType(ADSAuthToken.TokenType.getInstance((Integer)row.get("TOKEN_TYPE")));
      token.setProductId((Long)row.get("PRODUCT_ID"));
      token.setFetched((Boolean)row.get("IS_FETCHED"));
      return token;
   }

   public static void saveExternalAPIToken(String token, Long productId, String scope) {
      try {
         DataObject dataObject = getExposedAPiTokenDO(productId, scope);
         if (dataObject.containsTable("ADSAuthTokens")) {
            Row row = dataObject.getFirstRow("ADSAuthTokens");
            row.set("AUTH_TOKEN", token);
            dataObject.updateRow(row);
         } else {
            Row tokenRow = new Row("ADSAuthTokens");
            Row scopeRow = new Row("ADSAuthScopes");
            Row tokenVsScope = new Row("ADSAuthTokenVsScope");
            tokenRow.set("AUTH_TOKEN", token);
            tokenRow.set("AUTH_TOKEN_STATE", ADSAuthToken.TokenState.ACTIVE.getValue());
            tokenRow.set("PRODUCT_ID", productId);
            tokenRow.set("TOKEN_TYPE", ADSAuthToken.TokenType.AUTH_TOKEN.getValue());
            tokenRow.set("IS_EXTERNAL", true);
            tokenRow.set("CREATION_TIME", new Timestamp(System.currentTimeMillis()).getTime());
            scopeRow.set("SCOPE_NAME", scope);
            scopeRow.set("DESCRIPTION", "");
            tokenVsScope.set("AUTH_TOKEN_ID", tokenRow.get("AUTH_TOKEN_ID"));
            tokenVsScope.set("SCOPE_ID", scopeRow.get("SCOPE_ID"));
            dataObject.addRow(tokenRow);
            dataObject.addRow(scopeRow);
            dataObject.addRow(tokenVsScope);
         }

         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception while saving exposed api token: ", (Throwable)var7);
      }
   }

   private static DataObject getExposedAPiTokenDO(Long productId, String scope) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSAuthTokens"));
      selectQuery.addJoin(new Join("ADSAuthTokens", "ADSAuthTokenVsScope", new String[]{"AUTH_TOKEN_ID"}, new String[]{"AUTH_TOKEN_ID"}, 2));
      selectQuery.addJoin(new Join("ADSAuthTokenVsScope", "ADSAuthScopes", new String[]{"SCOPE_ID"}, new String[]{"SCOPE_ID"}, 2));
      Criteria criteria = new Criteria(Column.getColumn("ADSAuthScopes", "SCOPE_NAME"), scope, 0)
         .and(Column.getColumn("ADSAuthTokens", "PRODUCT_ID"), productId, 0);
      selectQuery.setCriteria(criteria);
      selectQuery.addSelectColumn(Column.getColumn("ADSAuthTokens", "*"));
      return CommonUtil.getPersistence().get(selectQuery);
   }

   static {
      try {
         setADSAuthTokenInterface(ADSObjectBuilder.getInstance().getADSAuthTokenInterfaceImpl());
      } catch (Exception var1) {
         logger.log(Level.INFO, "Unable to get ADSAuthTokenInterfaceImpl class. ", (Throwable)var1);
      }
   }
}
