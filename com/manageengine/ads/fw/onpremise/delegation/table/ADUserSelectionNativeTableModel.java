package com.manageengine.ads.fw.onpremise.delegation.table;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.model.ClientTableModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.transformer.CommonConfigTransformer;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.LDAPUtil;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ADUserSelectionNativeTableModel extends ClientTableModel {
   private static Logger logger = Logger.getLogger(ADUserSelectionNativeTableModel.class.getName());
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
         logger.log(Level.INFO, "Exception occurred in ADSUserSelectionTableModel table request", (Throwable)var5);
      }

      super.execute(requestHandler, requestJSON, responseBuilder);
   }

   @Override
   public BaseClientTableRequestHandler loadRequestHandler(JSONObject requestJSON, Locale locale) throws BaseStatusCode {
      return new BaseClientTableRequestHandler(requestJSON, locale);
   }

   @Override
   public JSONArray loadResult(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) throws BaseStatusCode, JSONException {
      JSONArray resultJsonArray = new JSONArray();

      try {
         HashMap<String, String> userADMap = new HashMap<>();
         HttpSession session = requestHandler.getRequest().getSession();
         if (session.getAttribute("USER_SELECTION_AD_MAP") != null) {
            userADMap = (HashMap<String, String>)session.getAttribute("USER_SELECTION_AD_MAP");
         }

         boolean isAutoCompleteSearchRequest = tableRequestHandler.getOptBoolean("IS_AUTOCOMPLETE");
         if (isAutoCompleteSearchRequest) {
            return resultJsonArray;
         }

         int searchLimit = tableRequestHandler.getInt("LIMIT");
         if (searchLimit > 100) {
            logger.log(Level.INFO, "AD user search limit exceeds");
            return resultJsonArray;
         }

         String domainId = tableRequestHandler.getString("DOMAIN_ID");
         int startFrom = tableRequestHandler.getInt("STARTFROM");
         boolean isRefresh = tableRequestHandler.getOptBoolean("IS_REFRESH");
         boolean isSearchRequest = tableRequestHandler.getOptBoolean("IS_SEARCH_REQUEST");
         String searchValue = null;
         if (isSearchRequest) {
            searchValue = tableRequestHandler.getString("SEARCH_VALUE");
         }

         boolean isBackwardNavigation = false;
         String sortAttribute = "sAMAccountName";
         String previousFirstName = null;
         String searchString = "(&(objectClass=user)(!(objectClass=computer))(!(sAMAccountType=805306370))(!(sAMAccountName=krbtgt))";
         if (userADMap.containsKey("DOMAIN_ID") && domainId.equals(userADMap.get("DOMAIN_ID"))) {
            int previousSearchLimit = Integer.parseInt(userADMap.get("LIMIT"));
            String previousSearchValue = userADMap.containsKey("SEARCH_VALUE") ? userADMap.get("SEARCH_VALUE") : "";
            if (startFrom != 1 && searchLimit == previousSearchLimit && !isRefresh && (!isSearchRequest || searchValue.equals(previousSearchValue))) {
               previousFirstName = userADMap.get("FIRST_AD_USER_NAME");
               String previousLastName = userADMap.get("LAST_AD_USER_NAME");
               int previousStartFrom = Integer.parseInt(userADMap.get("STARTFROM"));
               if (startFrom < previousStartFrom) {
                  isBackwardNavigation = true;
                  if (isSearchRequest) {
                     searchString = searchString
                        + "(sAMAccountName<="
                        + LDAPUtil.ldapEscape(previousFirstName)
                        + ")(|(sAMAccountName=*"
                        + LDAPUtil.ldapEscape(searchValue)
                        + "*)(name=*"
                        + LDAPUtil.ldapEscape(searchValue)
                        + "*))";
                  } else {
                     searchString = searchString + "(sAMAccountName<=" + LDAPUtil.ldapEscape(previousFirstName) + ")";
                  }
               } else if (isSearchRequest) {
                  searchString = searchString
                     + "(sAMAccountName>="
                     + LDAPUtil.ldapEscape(previousLastName)
                     + ")(|(sAMAccountName=*"
                     + LDAPUtil.ldapEscape(searchValue)
                     + "*)(name=*"
                     + LDAPUtil.ldapEscape(searchValue)
                     + "*))";
               } else {
                  searchString = searchString + "(sAMAccountName>=" + LDAPUtil.ldapEscape(previousLastName) + ")";
               }

               searchLimit++;
            } else {
               userADMap.clear();
               session.removeAttribute("USER_SELECTION_AD_MAP");
            }
         } else {
            userADMap.clear();
            session.removeAttribute("USER_SELECTION_AD_MAP");
         }

         if (!userADMap.containsKey("DOMAIN_ID") && isSearchRequest) {
            searchString = searchString + "(|(sAMAccountName=*" + LDAPUtil.ldapEscape(searchValue) + "*)(name=*" + LDAPUtil.ldapEscape(searchValue) + "*))";
         }

         searchString = searchString + ")";
         this.domainName = tableRequestHandler.getString("DOMAIN_NAME");
         Properties domainProperties = ADSDomainHandler.getDomainCredentialValues(this.domainName);
         Properties domainDetails = new ADSDomainHandler().getDetails(this.domainName);
         domainDetails.putAll(domainProperties);
         ArrayList attributeList = new ArrayList();
         attributeList.add("objectGUID");
         attributeList.add("sAMAccountName");
         attributeList.add("distinguishedName");
         attributeList.add("name");
         int totalCount;
         if (userADMap.containsKey("DOMAIN_ID")) {
            totalCount = Integer.parseInt(userADMap.get("TOTAL_COUNT"));
         } else {
            totalCount = ADSNativeHandler.getObjectCount(domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), this.domainName, searchString);
         }

         if (totalCount == -1 || totalCount == 0) {
            session.removeAttribute("USER_SELECTION_AD_MAP");
            if (totalCount == 0) {
               JSONObject responseStatus = new JSONObject();
               responseStatus.put("STATUS", "ads.common.text.no_result_found");
               responseBuilder.setStatus(responseStatus);
            } else {
               logger.log(Level.INFO, "Domain not operational");
            }

            responseBuilder.setTotalCount(0L);
            return resultJsonArray;
         }

         responseBuilder.setTotalCount((long)totalCount);
         ArrayList userList = ADSNativeHandler.getSortedObjectsWithOutListener(
            domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, searchString, sortAttribute, isBackwardNavigation, searchLimit
         );
         if (userADMap.containsKey("DOMAIN_ID")) {
            userList.remove(0);
            if (isBackwardNavigation) {
               Collections.reverse(userList);
            }
         }

         userADMap.clear();
         userADMap.put("DOMAIN_ID", domainId);
         userADMap.put("STARTFROM", tableRequestHandler.getString("STARTFROM"));
         userADMap.put("LIMIT", tableRequestHandler.getString("LIMIT"));
         userADMap.put("TOTAL_COUNT", Integer.toString(totalCount));
         if (isSearchRequest) {
            userADMap.put("SEARCH_VALUE", searchValue);
         }

         if (userList != null && userList.size() > 0) {
            CommonConfigTransformer transformer = new CommonConfigTransformer();

            for (int i = 0; i < userList.size(); i++) {
               Properties userDetails = (Properties)userList.get(i);
               JSONObject userDetailsJson = new JSONObject();
               if (i == 0) {
                  userADMap.put("FIRST_AD_USER_NAME", (String)((ArrayList)userDetails.get("sAMAccountName")).get(0));
               } else if (i == userList.size() - 1) {
                  userADMap.put("LAST_AD_USER_NAME", (String)((ArrayList)userDetails.get("sAMAccountName")).get(0));
               }

               try {
                  userDetailsJson.put("ADSADUserGeneralDetails_UNIQUE_ID", ((ArrayList)userDetails.get("objectGUID")).get(0));
                  userDetailsJson.put("ADSADUserGeneralDetails_DISPLAY_NAME", ((ArrayList)userDetails.get("name")).get(0));
                  String distinguishedName = transformer.getNameFromDN(
                     ((ArrayList)userDetails.get("distinguishedName")).get(0), new HashMap<>(), new HashMap<>()
                  );
                  userDetailsJson.put("ADSADUserGeneralDetails_DISTINGUISHED_NAME", distinguishedName);
                  userDetailsJson.put("ADSADUserGeneralDetails_SAM_ACCOUNT_NAME", ((ArrayList)userDetails.get("sAMAccountName")).get(0));
               } catch (Exception var29) {
                  logger.log(Level.SEVERE, "Exception in ADUserSelectionNativeTableModel - loadResult iterate : " + var29);
               }

               resultJsonArray.put(userDetailsJson);
            }
         }

         session.setAttribute("USER_SELECTION_AD_MAP", userADMap);
      } catch (Exception var30) {
         logger.log(Level.SEVERE, "Exception in ADUserSelectionNativeTableModel - loadResult: " + var30);
      }

      return resultJsonArray;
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

         Criteria userCriteria = new Criteria(Column.getColumn("AaaLogin", "NAME"), userNames, 8, false);
         userCriteria = DBUtil.andCriteria(userCriteria, new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), this.domainName, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("AaaLogin", userCriteria);
         Iterator iterator = dataObject.getRows("AaaLogin");

         while (iterator.hasNext()) {
            String userName = (String)((Row)iterator.next()).get("NAME");
            resultJsonArray.getJSONObject(userMap.get(userName.toLowerCase())).put("isCheckedDisabled", true);
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception occurred in processing ad user table response", (Throwable)var11);
      }

      return resultJsonArray;
   }
}
