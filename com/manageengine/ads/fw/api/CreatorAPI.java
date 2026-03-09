package com.manageengine.ads.fw.api;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.MessageFormat;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class CreatorAPI implements RestAPIConstants {
   private static Logger out = Logger.getLogger(CreatorAPI.class.getName());
   private JSONObject mandatoryParams = new JSONObject();
   private String format = CreatorAPI.FORMAT.JSON.toString().toLowerCase();
   private JSONObject deniedAccessState = new JSONObject();

   public CreatorAPI(String authtoken, String ownerName, String applicationLinkName, CreatorAPI.FORMAT responseFormat) throws Exception {
      this.mandatoryParams.put("AUTH_TOKEN", authtoken);
      this.mandatoryParams.put("OWNER_NAME", ownerName);
      this.mandatoryParams.put("APPLICATION_LINK_NAME", applicationLinkName);
      this.mandatoryParams.put("SCOPE", "creatorapi");
      this.format = responseFormat.toString().toLowerCase();
      this.deniedAccessState.put("RESPONSE_CODE", 404);
      this.deniedAccessState.put("RESPONSE_STR", "ads.creator.access.restricted");
   }

   public CreatorAPI(String authToken, String ownerName, String applicationLinkName) throws Exception {
      this.mandatoryParams.put("AUTH_TOKEN", authToken);
      this.mandatoryParams.put("OWNER_NAME", ownerName);
      this.mandatoryParams.put("APPLICATION_LINK_NAME", applicationLinkName);
      this.mandatoryParams.put("SCOPE", "creatorapi");
      this.deniedAccessState.put("RESPONSE_CODE", 404);
      this.deniedAccessState.put("RESPONSE_STR", "ads.creator.access.denied");
   }

   public void setResponseFormat(CreatorAPI.FORMAT responseFormat) {
      this.format = responseFormat.toString().toLowerCase();
   }

   private String getParameters(JSONObject parameters) {
      StringBuilder paramBuilder = new StringBuilder();

      try {
         Iterator it = parameters.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            String value = (String)parameters.get(key);
            paramBuilder.append(key);
            paramBuilder.append("=");
            paramBuilder.append(URLEncoder.encode(value));
            paramBuilder.append("&");
         }

         paramBuilder.append("authtoken=");
         paramBuilder.append(this.mandatoryParams.optString("AUTH_TOKEN"));
         paramBuilder.append("&scope=");
         paramBuilder.append(this.mandatoryParams.optString("SCOPE"));
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return paramBuilder.toString();
   }

   public JSONObject addRecord(String formLinkName, JSONObject parameters) {
      String creatorAPIURL = "https://creator.zoho.com/api/{0}/{1}/{2}/form/{3}/record/add";
      String apiURL = MessageFormat.format(
         creatorAPIURL, this.mandatoryParams.optString("OWNER_NAME"), this.format, this.mandatoryParams.optString("APPLICATION_LINK_NAME"), formLinkName
      );
      String strParams = this.getParameters(parameters);
      out.log(Level.INFO, "CreatorAPI - Add Record Called");
      return this.sendPostRequest(apiURL, strParams);
   }

   public JSONObject updateRecord(String formLinkName, JSONObject parameters, String criteria) throws Exception {
      String creatorAPIURL = "https://creator.zoho.com/api/{0}/{1}/{2}/form/{3}/record/update";
      String apiURL = MessageFormat.format(
         creatorAPIURL, this.mandatoryParams.optString("OWNER_NAME"), this.format, this.mandatoryParams.optString("APPLICATION_LINK_NAME"), formLinkName
      );
      parameters.put("criteria", "(" + criteria + ")");
      String strParams = this.getParameters(parameters);
      out.log(Level.INFO, "CreatorAPI - Update Record Called");
      return this.sendPostRequest(apiURL, strParams);
   }

   public JSONObject viewRecords(String viewLinkName, String criteria) throws Exception {
      String creatorAPIURL = "https://creator.zoho.com/api/{0}/{1}/view/{2}";
      String apiURL = MessageFormat.format(creatorAPIURL, this.format, this.mandatoryParams.optString("APPLICATION_LINK_NAME"), viewLinkName);
      JSONObject parameters = new JSONObject();
      parameters.put("zc_ownername", this.mandatoryParams.optString("OWNER_NAME", null));
      if (CreatorAPI.FORMAT.valueOf(this.format.toUpperCase()) == CreatorAPI.FORMAT.JSON) {
         parameters.put("raw", "true");
      }

      if (criteria != null) {
         parameters.put("criteria", "(" + criteria + ")");
      }

      String strParams = this.getParameters(parameters);
      out.log(Level.INFO, "CreatorAPI - View Records Called");
      return this.sendGetRequest(apiURL, strParams);
   }

   public JSONObject deleteRecord(String formLinkName, String criteria) throws Exception {
      String creatorAPIURL = "https://creator.zoho.com/api/{0}/{1}/{2}/form/{3}/record/delete";
      String apiURL = MessageFormat.format(
         creatorAPIURL, this.mandatoryParams.optString("OWNER_NAME"), this.format, this.mandatoryParams.optString("APPLICATION_LINK_NAME"), formLinkName
      );
      JSONObject parameters = new JSONObject();
      parameters.put("criteria", "(" + criteria + ")");
      String strParams = this.getParameters(parameters);
      out.log(Level.INFO, "CreatorAPI - Delete Record Called");
      return this.sendPostRequest(apiURL, strParams);
   }

   private JSONObject sendGetRequest(String serverUrl, String params) {
      JSONObject getResponse = new JSONObject();

      try {
         if (Boolean.parseBoolean(System.getProperty("DENY_INTERNET_ACCESS"))) {
            return this.deniedAccessState;
         }

         String getURL = serverUrl + "?" + params;
         URL url = new URL(getURL);
         HttpURLConnection connection = ADSURLConnection.openADSURLConnectionWithProxy(url, true);
         connection.setDoInput(true);
         connection.setRequestMethod("GET");
         BufferedReader rd = null;
         new StringBuilder();
         String response = null;
         int responseCode = connection.getResponseCode();
         if (responseCode == 200) {
            rd = new BufferedReader(new InputStreamReader(connection.getInputStream()));
            StringBuilder var15 = new StringBuilder();

            String inputLine;
            while ((inputLine = rd.readLine()) != null) {
               var15.append(inputLine);
            }

            rd.close();
            response = var15.toString();
         } else {
            rd = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
            StringBuilder responseBuilder = new StringBuilder();

            String errorLine;
            while ((errorLine = rd.readLine()) != null) {
               responseBuilder.append(errorLine);
            }

            rd.close();
            response = responseBuilder.toString();
         }

         getResponse.put("RESPONSE_CODE", responseCode);
         getResponse.put("RESPONSE_STR", response);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return getResponse;
   }

   private JSONObject sendPostRequest(String serverUrl, String params) {
      JSONObject postResponse = new JSONObject();
      DataOutputStream dos = null;

      JSONObject e;
      try {
         if (!Boolean.parseBoolean(System.getProperty("DENY_INTERNET_ACCESS"))) {
            URL url = new URL(serverUrl);
            HttpURLConnection connection = ADSURLConnection.openADSURLConnectionWithProxy(url, true);
            connection.setDoInput(true);
            connection.setDoOutput(true);
            connection.setRequestMethod("POST");
            dos = new DataOutputStream(connection.getOutputStream());
            dos.writeBytes(params);
            dos.flush();
            BufferedReader rd = null;
            new StringBuilder();
            String response = null;
            int responseCode = connection.getResponseCode();
            if (responseCode == 200) {
               rd = new BufferedReader(new InputStreamReader(connection.getInputStream()));
               StringBuilder var26 = new StringBuilder();

               String inputLine;
               while ((inputLine = rd.readLine()) != null) {
                  var26.append(inputLine);
               }

               rd.close();
               response = var26.toString();
            } else {
               rd = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
               StringBuilder responseBuilder = new StringBuilder();

               String errorLine;
               while ((errorLine = rd.readLine()) != null) {
                  responseBuilder.append(errorLine);
               }

               rd.close();
               response = responseBuilder.toString();
            }

            postResponse.put("RESPONSE_CODE", responseCode);
            postResponse.put("RESPONSE_STR", response);
            return postResponse;
         }

         e = this.deniedAccessState;
      } catch (Exception var21) {
         var21.printStackTrace();
         return postResponse;
      } finally {
         try {
            if (dos != null) {
               dos.close();
            }
         } catch (Exception var20) {
            var20.printStackTrace();
         }
      }

      return e;
   }

   public static JSONObject getCreatorDetails(String module) {
      JSONObject creatorDetails = new JSONObject();

      try {
         Long productId = CommonUtil.getProductId();
         Criteria criteria = new Criteria(new Column("ADSCreatorDetails", "PRODUCT_ID"), productId, 0);
         criteria = criteria.and(new Criteria(new Column("ADSCreatorDetails", "MODULE_NAME"), module, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("ADSCreatorDetails", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSCreatorDetails");
            creatorDetails.put("OWNER_NAME", (String)row.get("OWNER_NAME"));
            creatorDetails.put("AUTH_TOKEN", (String)row.get("AUTH_TOKEN"));
            creatorDetails.put("APP_LINK_NAME", (String)row.get("APP_LINK_NAME"));
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return creatorDetails;
   }

   public static enum FORMAT {
      XML,
      JSON;
   }
}
