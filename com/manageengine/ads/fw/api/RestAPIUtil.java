package com.manageengine.ads.fw.api;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.onpremise.mssp.util.OnPremMSSPUtil;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.net.ssl.SSLHandshakeException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.io.IOUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class RestAPIUtil extends com.manageengine.ads.fw.common.api.RestAPIUtil implements RestAPIConstants {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static boolean isParameterAuthorized(Long apiId, Properties params) throws Exception {
      Criteria c = new Criteria(Column.getColumn("ADSProductAPIParams", "API_ID"), apiId, 0);
      c = c.and(new Criteria(Column.getColumn("ADSProductAPIParams", "IS_MANDATORY"), true, 0));
      DataObject dO = CommonUtil.getPersistence().get("ADSProductAPIParams", c);
      if (!dO.isEmpty()) {
         Iterator<Row> it = dO.getRows("ADSProductAPIParams");

         while (it.hasNext()) {
            Row paramsRow = it.next();
            if (!params.containsKey((String)paramsRow.get("PARAM_NAME"))) {
               throw new Exception("00000007");
            }
         }
      }

      return true;
   }

   public static Long getAPIId(Long productId, String apiName) throws Exception {
      if (CommonUtil.isMSSP()) {
         productId = OnPremMSSPUtil.getProductId(productId);
      }

      Long apiId = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProductAPIs", "PRODUCT_ID"), productId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSProductAPIs", "API_NAME"), apiName, 0));
         DataObject dO = CommonUtil.getPersistence().get("ADSProductAPIs", c);
         Row apiRow = dO.getRow("ADSProductAPIs");
         return (Long)apiRow.get("API_ID");
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in getAPIId for PRODUCT_ID : " + productId + ", API_NAME : " + apiName + " message :" + var6.getMessage());
         throw new Exception("00000006");
      }
   }

   public static String getAPIURL(Long apiId) throws Exception {
      StringBuilder apiUrl = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProductAPIs", "API_ID"), apiId, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSProductDetails");
         tableList.add("ADSProductAPIs");
         DataObject dO = CommonUtil.getPersistence().get(tableList, c);
         apiUrl = getAPIURL(dO);
         Row apiRow = dO.getRow("ADSProductAPIs");
         apiUrl.append((String)apiRow.get("API_URL"));
         if (apiRow.get("MTCALL_NAME") != null) {
            apiUrl.append("?");
            apiUrl.append((String)apiRow.get("MTCALL_NAME"));
            apiUrl.append("=");
            apiUrl.append((String)apiRow.get("MTCALL_VALUE"));
         }
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
         throw new Exception("00000006");
      }

      return apiUrl.toString();
   }

   public static String getAPIURL(String productName, String apiName) throws Exception {
      Long productId = CommonUtil.getProductId(productName);
      return getAPIURL(getAPIId(productId, apiName), productId);
   }

   public static String getAPIURL(Long apiId, Long productId) throws Exception {
      StringBuilder apiUrl = null;

      try {
         if (productId == null) {
            return getAPIURL(apiId);
         }

         apiUrl = getAPIURL(DBUtil.getDataObject("ADSProductDetails", "PRODUCT_ID", productId, 0));
         DataObject dataObject = DBUtil.getDataObject("ADSProductAPIs", "API_ID", apiId, 0);
         Row apiRow = dataObject.getRow("ADSProductAPIs");
         apiUrl.append((String)apiRow.get("API_URL"));
         if (apiRow.get("MTCALL_NAME") != null) {
            apiUrl.append("?");
            apiUrl.append((String)apiRow.get("MTCALL_NAME"));
            apiUrl.append("=");
            apiUrl.append((String)apiRow.get("MTCALL_VALUE"));
         }
      } catch (Exception var5) {
         throw new Exception("00000006");
      }

      return apiUrl.toString();
   }

   private static StringBuilder getAPIURL(DataObject dO) {
      StringBuilder apiUrl = new StringBuilder();

      try {
         Row productRow = dO.getRow("ADSProductDetails");
         apiUrl.append((String)productRow.get("PROTOCOL"));
         apiUrl.append("://");
         apiUrl.append((String)productRow.get("HOST"));
         apiUrl.append(":");
         apiUrl.append((Integer)productRow.get("PORT"));
         if (productRow.get("CONTEXT") != null) {
            String context = (String)productRow.get("CONTEXT");
            if (!context.equals("")) {
               apiUrl.append("/");
               apiUrl.append(context);
            }
         }
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }

      return apiUrl;
   }

   public static String getConnectionResult(String url, String params) throws Exception {
      return getConnectionResult(url, params, null, com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.POST.toString());
   }

   public static String getConnectionResult(String url, String params, Properties headers, String requestMethod) throws Exception {
      HttpURLConnection connection = null;
      OutputStreamWriter oSW = null;
      boolean isGetRequest = requestMethod.equalsIgnoreCase(com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.GET.toString());
      out.log(Level.FINE, "Going to make {0} request for URL: {1}", new Object[]{requestMethod, url});

      try {
         if (isGetRequest) {
            url = url + (url.contains("?") ? "&" + params : "?" + params);
         }

         connection = ADSURLConnection.openADSURLConnection(url);
         connection.setRequestMethod(requestMethod.toUpperCase());
         if (headers != null) {
            Enumeration e = headers.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               connection.setRequestProperty(key, headers.getProperty(key));
            }
         }
      } catch (Exception var26) {
         throw new Exception("00000002");
      }

      String var9;
      try {
         if (!isGetRequest) {
            oSW = new OutputStreamWriter(connection.getOutputStream());
            oSW.write(params);
            oSW.flush();
         }

         return getString(connection.getInputStream());
      } catch (SSLHandshakeException var22) {
         out.log(Level.FINE, " ", (Throwable)var22);
         throw new Exception("00000012");
      } catch (IOException var23) {
         out.log(Level.SEVERE, "", (Throwable)var23);
         InputStream isr = connection.getErrorStream();
         if (isr == null) {
            throw var23;
         }

         var9 = getString(isr);
      } catch (Exception var24) {
         out.log(Level.FINE, " ", (Throwable)var24);
         throw new Exception("00000011");
      } finally {
         try {
            if (oSW != null) {
               oSW.close();
            }
         } catch (Exception var21) {
            out.log(Level.INFO, " ", (Throwable)var21);
         }
      }

      return var9;
   }

   public static String getConnectionResult(String urlForConn, Properties params) throws Exception {
      return getConnectionResult(urlForConn, params, false);
   }

   public static String getConnectionResult(String urlForConn, Properties params, Boolean isParamEncoded) throws Exception {
      return getConnectionResult(urlForConn, params, isParamEncoded, false);
   }

   public static String getString(InputStream is) throws Exception {
      BufferedReader br = null;
      StringBuilder response = new StringBuilder();

      try {
         br = new BufferedReader(new InputStreamReader(is));
         String str = null;

         while ((str = br.readLine()) != null) {
            response.append(str);
         }
      } catch (Exception var11) {
         throw new Exception(var11.getMessage());
      } finally {
         try {
            if (br != null) {
               br.close();
            }
         } catch (Exception var10) {
            out.log(Level.INFO, " ", (Throwable)var10);
         }
      }

      return response.toString();
   }

   public static JSONObject getAPIDetails(String requestURL, Properties params) throws Exception {
      JSONObject apiData = null;
      Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), CommonUtil.getProductName(), 0);
      c = c.and(Column.getColumn("ADSProductAPIs", "API_URL"), requestURL, 0);
      List<String> tableList = new ArrayList<>();
      tableList.add("ADSProducts");
      tableList.add("ADSProductAPIs");
      DataObject dO = CommonUtil.getCachedPersistence().get(tableList, c);
      if (dO.isEmpty()) {
         return null;
      } else {
         Iterator<Row> it = dO.getRows("ADSProductAPIs");

         while (it.hasNext()) {
            Row apiRow = it.next();
            String mtCallName = (String)apiRow.get("MTCALL_NAME");
            String mtCallValue = (String)apiRow.get("MTCALL_VALUE");
            if (mtCallName == null || mtCallValue.equals(params.getProperty(mtCallName))) {
               apiData = new JSONObject();

               for (String column : apiRow.getColumns()) {
                  apiData.put(column, apiRow.get(column));
               }
               break;
            }
         }

         return apiData;
      }
   }

   public static JSONObject getAPIDetails(Long productId, String apiName) {
      JSONObject result = null;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSProductAPIs", "PRODUCT_ID"), productId, 0);
         criteria = criteria.and(Column.getColumn("ADSProductAPIs", "API_NAME"), apiName, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSProductAPIs", criteria);
         if (!dataObject.isEmpty()) {
            result = new JSONObject();
            Row row = dataObject.getFirstRow("ADSProductAPIs");

            for (String column : row.getColumns()) {
               result.put(column, row.get(column));
            }

            result.put("API_PARAMS", getAPIParamDetails(result.getLong("API_ID")));
         }
      } catch (Exception var9) {
         out.log(Level.INFO, "", (Throwable)var9);
      }

      return result;
   }

   public static JSONObject getAPIDetails(Long apiId) {
      JSONObject result = null;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSProductAPIs", "API_ID"), apiId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSProductAPIs", criteria);
         if (!dataObject.isEmpty()) {
            result = new JSONObject();
            Row row = dataObject.getFirstRow("ADSProductAPIs");

            for (String column : row.getColumns()) {
               result.put(column, row.get(column));
            }

            result.put("API_PARAMS", getAPIParamDetails(result.getLong("API_ID")));
            result.put("HTTP_METHOD", new JSONArray(getHTTPMethods(apiId)));
         }
      } catch (Exception var8) {
         out.log(Level.INFO, "", (Throwable)var8);
      }

      return result;
   }

   public static JSONArray getAPIParamDetails(Long apiId) {
      JSONArray result = new JSONArray();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSProductAPIParams", "API_ID"), apiId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSProductAPIParams", criteria);
         if (!dataObject.isEmpty()) {
            Iterator rows = dataObject.getRows("ADSProductAPIParams");

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               JSONObject param = new JSONObject();
               param.put("PARAM_NAME", row.get("PARAM_NAME"));
               param.put("IS_MANDATORY", row.get("IS_MANDATORY"));
               result.put(param);
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "", (Throwable)var7);
      }

      return result;
   }

   public static DataObject getProductAPIsDO(Long productId, String apiName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSProductAPIs", "PRODUCT_ID"), productId, 0);
         criteria = criteria.and(Column.getColumn("ADSProductAPIs", "API_NAME"), apiName, 0);
         return CommonUtil.getPersistence().get("ADSProductAPIs", criteria);
      } catch (Exception var3) {
         out.log(Level.INFO, "", (Throwable)var3);
         return null;
      }
   }

   public static boolean checkApiExists(Long productId, String apiName) {
      DataObject dataObject = getProductAPIsDO(productId, apiName);
      return dataObject != null && !dataObject.isEmpty();
   }

   private static boolean saveApiParams(Long apiId, JSONArray params, boolean... flags) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSProductAPIParams", "API_ID"), apiId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSProductAPIParams", criteria);
         if (dO.isEmpty() && (params == null || params.length() == 0)) {
            return false;
         }

         if (!dO.isEmpty() && (params == null || params.length() == 0)) {
            dO.deleteRows("ADSProductAPIParams", criteria);
            CommonUtil.getPersistence(flags).update(dO);
            return true;
         }

         if (dO.isEmpty() && params != null && params.length() > 0) {
            for (int i = 0; i < params.length(); i++) {
               JSONObject apiParam = params.getJSONObject(i);
               Row row = new Row("ADSProductAPIParams");
               row.set("API_ID", apiId);
               row.set("PARAM_NAME", apiParam.optString("PARAM_NAME", null));
               row.set("IS_MANDATORY", apiParam.getBoolean("IS_MANDATORY"));
               dO.addRow(row);
            }

            CommonUtil.getPersistence(flags).update(dO);
            return true;
         }

         boolean isUpdated = false;
         if (!dO.isEmpty() && params != null && params.length() > 0) {
            Iterator itr = dO.getRows("ADSProductAPIParams");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String paramName = (String)row.get("PARAM_NAME");
               boolean found = false;

               for (int i = 0; i < params.length(); i++) {
                  JSONObject apiParam = params.getJSONObject(i);
                  if (paramName.equals(apiParam.optString("PARAM_NAME", null))) {
                     found = true;
                     break;
                  }
               }

               if (!found) {
                  dO.deleteRow(row);
                  isUpdated = true;
               }
            }

            for (int ix = 0; ix < params.length(); ix++) {
               JSONObject apiParam = params.getJSONObject(ix);
               String paramName = apiParam.optString("PARAM_NAME", null);
               boolean isMandatory = apiParam.getBoolean("IS_MANDATORY");
               Criteria rowCriteria = new Criteria(Column.getColumn("ADSProductAPIParams", "PARAM_NAME"), paramName, 0);
               Row row = dO.getRow("ADSProductAPIParams", rowCriteria);
               if (row != null) {
                  if ((Boolean)row.get("IS_MANDATORY") != isMandatory) {
                     row.set("IS_MANDATORY", isMandatory);
                     dO.updateRow(row);
                     isUpdated = true;
                  }
               } else {
                  row = new Row("ADSProductAPIParams");
                  row.set("API_ID", apiId);
                  row.set("PARAM_NAME", paramName);
                  row.set("IS_MANDATORY", isMandatory);
                  dO.addRow(row);
                  isUpdated = true;
               }
            }

            if (isUpdated) {
               CommonUtil.getPersistence(flags).update(dO);
            }

            return isUpdated;
         }
      } catch (Exception var12) {
         out.log(Level.INFO, "Unable to update API params.", (Throwable)var12);
      }

      return false;
   }

   public static boolean saveProductApis(JSONObject apiDetails, boolean... flags) {
      if (!apiDetails.has("PRODUCT_ID")) {
         return false;
      } else {
         String apiName;
         Long productId;
         try {
            apiName = apiDetails.optString("API_NAME", null);
            productId = apiDetails.getLong("PRODUCT_ID");
         } catch (Exception var5) {
            out.log(Level.INFO, "Unable to get API_NAME or PRODUCT_ID.", (Throwable)var5);
            return false;
         }

         DataObject apIsDO = getProductAPIsDO(productId, apiName);
         return apIsDO != null && !apIsDO.isEmpty() ? updateProductApis(apIsDO, apiDetails, flags) : addProductApis(apiDetails, flags);
      }
   }

   public static boolean addProductApis(JSONObject apiDetails, boolean... flags) {
      try {
         String apiName = apiDetails.optString("API_NAME", null);
         String apiURL = apiDetails.optString("API_URL", null);
         Long productId = apiDetails.getLong("PRODUCT_ID");
         String mtCallName = apiDetails.optString("MTCALL_NAME", null);
         String mtCallValue = apiDetails.optString("MTCALL_VALUE", null);
         boolean isHSRequired = apiDetails.getBoolean("IS_HS_REQUIRED");
         boolean tokenHandshake = apiDetails.has("TOKEN_HANDSHAKE") && apiDetails.getBoolean("TOKEN_HANDSHAKE");
         JSONArray apiParams = apiDetails.getJSONArray("API_PARAMS");
         DataObject dataObject = new WritableDataObject();
         Row row = new Row("ADSProductAPIs");
         row.set("PRODUCT_ID", productId);
         row.set("API_NAME", apiName);
         row.set("API_URL", apiURL);
         row.set("MTCALL_NAME", mtCallName);
         row.set("MTCALL_VALUE", mtCallValue);
         row.set("IS_HS_REQUIRED", isHSRequired);
         row.set("TOKEN_HANDSHAKE", tokenHandshake);
         dataObject.addRow(row);
         CommonUtil.getPersistence(flags).add(dataObject);
         saveApiParams((Long)row.get("API_ID"), apiParams, flags);
         if (apiDetails.has("HTTP_METHOD")) {
            saveHttpMethods((Long)row.get("API_ID"), apiDetails.getJSONArray("HTTP_METHOD"), flags);
         }

         return true;
      } catch (Exception var12) {
         out.log(Level.INFO, "Unable to add product APIs.", (Throwable)var12);
         return false;
      }
   }

   public static boolean updateProductApis(DataObject apIsDO, JSONObject apiDetails, boolean... flags) {
      try {
         String apiURL = apiDetails.optString("API_URL", null);
         String mtCallName = apiDetails.optString("MTCALL_NAME", null);
         String mtCallValue = apiDetails.optString("MTCALL_VALUE", null);
         boolean isHSRequired = apiDetails.getBoolean("IS_HS_REQUIRED");
         boolean tokenHandshake = apiDetails.has("TOKEN_HANDSHAKE") && apiDetails.getBoolean("TOKEN_HANDSHAKE");
         JSONArray apiParams = apiDetails.getJSONArray("API_PARAMS");
         boolean isUpdated = false;
         Row row = apIsDO.getFirstRow("ADSProductAPIs");
         String exApiUrl = (String)row.get("API_URL");
         if (!exApiUrl.equalsIgnoreCase(apiURL)) {
            row.set("API_URL", apiURL);
            isUpdated = true;
         }

         String exMtCallName = (String)row.get("MTCALL_NAME");
         if (exMtCallName != null && !exMtCallName.equalsIgnoreCase(mtCallName) || mtCallName != null && !mtCallName.equalsIgnoreCase(exMtCallName)) {
            row.set("MTCALL_NAME", mtCallName);
            isUpdated = true;
         }

         String exMtCallValue = (String)row.get("MTCALL_VALUE");
         if (exMtCallValue != null && !exMtCallValue.equalsIgnoreCase(mtCallValue) || mtCallValue != null && !mtCallValue.equalsIgnoreCase(exMtCallValue)) {
            row.set("MTCALL_VALUE", mtCallValue);
            isUpdated = true;
         }

         if ((Boolean)row.get("IS_HS_REQUIRED") != isHSRequired) {
            row.set("IS_HS_REQUIRED", isHSRequired);
            isUpdated = true;
         }

         if ((Boolean)row.get("TOKEN_HANDSHAKE") != tokenHandshake) {
            row.set("TOKEN_HANDSHAKE", tokenHandshake);
            isUpdated = true;
         }

         if (isUpdated) {
            apIsDO.updateRow(row);
            CommonUtil.getPersistence(flags).update(apIsDO);
         }

         if (saveApiParams((Long)row.get("API_ID"), apiParams)) {
            isUpdated = true;
         }

         if (apiDetails.has("HTTP_METHOD") && saveHttpMethods((Long)row.get("API_ID"), apiDetails.getJSONArray("HTTP_METHOD"), flags)) {
            isUpdated = true;
         }

         return isUpdated;
      } catch (Exception var14) {
         out.log(Level.INFO, "Unable to update product APIs.", (Throwable)var14);
         return false;
      }
   }

   private static boolean saveHttpMethods(Long apiId, JSONArray params, boolean... flags) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSProductAPIsVsAllowedHTTPMethod", "API_ID"), apiId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSProductAPIsVsAllowedHTTPMethod", criteria);
         if (dO.isEmpty() && (params == null || params.length() == 0)) {
            return false;
         }

         if (!dO.isEmpty() && (params == null || params.length() == 0)) {
            dO.deleteRows("ADSProductAPIsVsAllowedHTTPMethod", criteria);
            CommonUtil.getPersistence(flags).update(dO);
            return true;
         }

         if (dO.isEmpty() && params != null && params.length() > 0) {
            for (int i = 0; i < params.length(); i++) {
               Row row = new Row("ADSProductAPIsVsAllowedHTTPMethod");
               row.set("API_ID", apiId);
               row.set("HTTP_METHOD", com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.getValue(params.getString(i)));
               dO.addRow(row);
            }

            CommonUtil.getPersistence(flags).update(dO);
            return true;
         }

         boolean isUpdated = false;
         if (!dO.isEmpty() && params != null && params.length() > 0) {
            Iterator itr = dO.getRows("ADSProductAPIsVsAllowedHTTPMethod");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               long httpMethod = (Long)row.get("HTTP_METHOD");
               boolean found = false;

               for (int i = 0; i < params.length(); i++) {
                  if (httpMethod == com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.getValue(params.getString(i))) {
                     found = true;
                     break;
                  }
               }

               if (!found) {
                  dO.deleteRow(row);
                  isUpdated = true;
               }
            }

            for (int ix = 0; ix < params.length(); ix++) {
               long httpMethod = com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.getValue(params.getString(ix));
               Criteria rowCriteria = new Criteria(Column.getColumn("ADSProductAPIsVsAllowedHTTPMethod", "API_ID"), apiId, 0);
               rowCriteria = rowCriteria.and(new Criteria(Column.getColumn("ADSProductAPIsVsAllowedHTTPMethod", "HTTP_METHOD"), httpMethod, 0));
               Row row = dO.getRow("ADSProductAPIsVsAllowedHTTPMethod", rowCriteria);
               if (row == null) {
                  row = new Row("ADSProductAPIsVsAllowedHTTPMethod");
                  row.set("API_ID", apiId);
                  row.set("HTTP_METHOD", httpMethod);
                  dO.addRow(row);
                  isUpdated = true;
               }
            }

            if (isUpdated) {
               CommonUtil.getPersistence(flags).update(dO);
            }

            return isUpdated;
         }
      } catch (Exception var12) {
         out.log(Level.INFO, "Unable to update API params.", (Throwable)var12);
      }

      return false;
   }

   public static JSONObject getConnectionData(String url, String params, boolean includeHeaders, Integer readTimeOut) throws Exception {
      URLConnection connection = null;
      OutputStreamWriter oSW = null;
      JSONObject connectionData = new JSONObject();

      try {
         connection = ADSURLConnection.openADSURLConnection(url, readTimeOut);
      } catch (Exception var22) {
         throw new Exception("00000002");
      }

      JSONObject var28;
      try {
         oSW = new OutputStreamWriter(connection.getOutputStream());
         oSW.write(params);
         oSW.flush();
         if (includeHeaders) {
            Map<String, List<String>> map = connection.getHeaderFields();
            JSONObject headers = new JSONObject();

            for (Entry<String, List<String>> entry : map.entrySet()) {
               String key = entry.getKey();
               if (key != null) {
                  key = key.toLowerCase();
                  if (entry.getValue().size() > 1) {
                     headers.putOpt(key, entry.getValue());
                  } else {
                     headers.put(key, entry.getValue().get(0));
                  }
               }
            }

            connectionData.put("headers", headers);
         }

         connectionData.put("data", IOUtils.toByteArray(connection.getInputStream()));
         var28 = connectionData;
      } catch (SSLHandshakeException var23) {
         out.log(Level.FINE, " ", (Throwable)var23);
         throw new Exception("00000012");
      } catch (IOException var24) {
         out.log(Level.SEVERE, "", (Throwable)var24);
         throw var24;
      } catch (Exception var25) {
         out.log(Level.FINE, " ", (Throwable)var25);
         throw new Exception("00000011");
      } finally {
         try {
            if (oSW != null) {
               oSW.close();
            }
         } catch (Exception var21) {
            out.log(Level.INFO, " ", (Throwable)var21);
         }
      }

      return var28;
   }

   public static List<String> getAllowedMethods(Long apiId) {
      List<String> allowedMethods = getHTTPMethods(apiId);
      if (!allowedMethods.isEmpty()) {
         return allowedMethods;
      } else {
         allowedMethods.add(com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.GET.toString());
         allowedMethods.add(com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.POST.toString());
         allowedMethods.add(com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.PUT.toString());
         allowedMethods.add(com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.DELETE.toString());
         return allowedMethods;
      }
   }

   public static List<String> getHTTPMethods(Long apiId) {
      List<String> httpMethods = new ArrayList<>();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSProductAPIsVsAllowedHTTPMethod", "API_ID"), apiId, 0);
         JSONArray table = JSONUtil.getTableDataAsJSON("ADSProductAPIsVsAllowedHTTPMethod", criteria);
         if (table.length() == 0) {
            return httpMethods;
         }

         for (int i = 0; i < table.length(); i++) {
            int httpMethod = table.getJSONObject(i).getInt("HTTP_METHOD");
            String httpMethodName = com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.toString(httpMethod);
            httpMethods.add(httpMethodName);
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Unable to get mapped HTTP methods for API. ", (Throwable)var7);
      }

      return httpMethods;
   }

   public static String getAPIRequestMethod(JSONObject apiDetails) {
      List<String> httpMethods;
      try {
         JSONArray methods = apiDetails.getJSONArray("HTTP_METHOD");
         httpMethods = new ArrayList<>();
         if (methods.length() <= 0) {
            return com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.POST.toString();
         }

         for (int i = 0; i < methods.length(); i++) {
            httpMethods.add(methods.getString(i));
         }
      } catch (Exception var4) {
         out.log(Level.SEVERE, "Unable to get Rest API HTTP method.", (Throwable)var4);
         return com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.POST.toString();
      }

      if (httpMethods.size() == 1) {
         return httpMethods.get(0);
      } else if (httpMethods.contains(com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.POST.toString())) {
         return com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.POST.toString();
      } else if (httpMethods.contains(com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.PUT.toString())) {
         return com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.PUT.toString();
      } else {
         return httpMethods.contains(com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.DELETE.toString())
            ? com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.DELETE.toString()
            : com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.POST.toString();
      }
   }

   public static Boolean isMandatoryParameter(Long apiId, String paramName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSProductAPIParams", "API_ID"), apiId, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSProductAPIParams", "PARAM_NAME"), paramName, 0));
         crit = crit.and(new Criteria(Column.getColumn("ADSProductAPIParams", "IS_MANDATORY"), true, 0));
         DataObject dO = CommonUtil.getPersistence().get("ADSProductAPIParams", crit);
         return !dO.isEmpty();
      } catch (Exception var4) {
         out.log(Level.INFO, "", (Throwable)var4);
         return false;
      }
   }

   public static boolean isRestAPIRequest(HttpServletRequest request, JSONObject filterParams) {
      String restApiUrlPattern = "/RestAPI/.*";

      try {
         restApiUrlPattern = filterParams.optString("API_URL_PATTERN", restApiUrlPattern);
      } catch (Exception var5) {
         out.log(Level.INFO, "Unable to get API_URL_PATTERN.", (Throwable)var5);
      }

      String reqURI = SecurityUtil.getNormalizedURI(request.getRequestURI());
      String contextPath = request.getContextPath() != null ? request.getContextPath() : "";
      reqURI = reqURI.replace(contextPath, "");
      reqURI = reqURI.replace("//", "/");
      return Pattern.matches(restApiUrlPattern, reqURI);
   }

   public static Properties getParameters(HttpServletRequest request) {
      Properties properties = new Properties();
      Enumeration<String> paramNames = request.getParameterNames();

      while (paramNames.hasMoreElements()) {
         String paramName = paramNames.nextElement();
         String paramValue = request.getParameter(paramName);
         if (paramValue != null) {
            properties.put(paramName, paramValue);
         }
      }

      return properties;
   }

   public static boolean isProductAPIAllowedOnDemo(HttpServletRequest request, HttpServletResponse response) {
      try {
         if (CommonUtil.isDemo()) {
            String requestURI = request.getRequestURI();
            String contextPath = request.getContextPath();
            requestURI = requestURI.replaceFirst(contextPath, "");
            requestURI = requestURI.replaceAll("//", "/");
            Properties parameters = getParameters(request);
            JSONObject apiDetails = getAPIDetails(requestURI, parameters);
            if (apiDetails == null) {
               return true;
            }

            if (!apiDetails.getBoolean("IS_ALLOWED_ON_DEMO")) {
               JSONObject responseObj = new JSONObject();
               responseObj.put("SEVERITY", "SEVERE");
               responseObj.put("STATUS_MESSAGE", "ads.restapi.error.url_restricted_for_demo");
               responseObj.put("eSTATUS", "ads.restapi.error.url_restricted_for_demo");
               responseObj.put("ERROR_CODE", "00000014");
               CommonUtil.setResponseJSON(response, responseObj);
               return false;
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception occured in ADSFilter isAPIAllowedOnDemo :" + var7);
      }

      return true;
   }

   public static boolean isAuthorizationFailed(String responseText) {
      try {
         boolean isJSON = JSONUtil.isJSONValid(responseText);
         JSONObject responseJSON;
         if (isJSON) {
            responseJSON = new JSONObject(responseText);
         } else {
            responseJSON = new JSONObject();
            responseJSON.put("ERROR_CODE", responseText);
         }

         return isAuthorizationFailed(responseJSON);
      } catch (Exception var3) {
         out.log(Level.FINE, "Unable to check if authorization is failed.", (Throwable)var3);
         return false;
      }
   }

   public static boolean isAuthorizationFailed(JSONObject responseJSON) {
      try {
         if (responseJSON.length() > 0 && responseJSON.has("ERROR_CODE")) {
            String errorCode = responseJSON.optString("ERROR_CODE");
            if (errorCode.equals("00000009") || errorCode.equals("00000008") || errorCode.equals("00000013") || errorCode.equals("00000004")) {
               return true;
            }
         }
      } catch (Exception var2) {
         out.log(Level.FINE, "Unable to check if authorization is failed.", (Throwable)var2);
      }

      return false;
   }
}
