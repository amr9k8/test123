package com.manageengine.ads.fw.webhook;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class WebhookTemplate {
   protected static final Logger LOGGER = Logger.getLogger("ADSLogger");
   private Long id;
   private String name;
   private String description;
   private String url;
   private int status;
   private Long userId;
   private Long createdOn;
   private Long lastModified;
   private String method;
   private int messageType;
   private String messageBody;
   private JSONArray params;
   private JSONArray headers;

   public WebhookTemplate(JSONObject webhookDetails) {
      try {
         this.id = webhookDetails.getLong("ID");
         this.name = webhookDetails.optString("NAME", null);
         this.description = webhookDetails.optString("DESCRIPTION", null);
         this.url = webhookDetails.optString("URL", null);
         this.status = webhookDetails.getInt("STATUS");
         this.userId = webhookDetails.getLong("USER_ID");
         this.createdOn = webhookDetails.getLong("CREATED_ON");
         this.lastModified = webhookDetails.getLong("LAST_MODIFIED");
         this.method = webhookDetails.optString("METHOD", null);
         this.messageType = webhookDetails.getInt("MESSAGE_TYPE");
         this.messageBody = webhookDetails.optString("MESSAGE_BODY", null);
         this.params = webhookDetails.getJSONArray("PARAMS");
         this.headers = webhookDetails.getJSONArray("HEADERS");
      } catch (JSONException var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public WebhookTemplate(Long webhookId) {
      try {
         this.id = webhookId;
         new JSONObject();
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSWebhookTemplates"));
         query.addJoin(
            new Join(Table.getTable("ADSWebhookTemplates"), Table.getTable("ADSWebhookParams"), new String[]{"WEBHOOK_ID"}, new String[]{"WEBHOOK_ID"}, 1)
         );
         query.addJoin(
            new Join(Table.getTable("ADSWebhookTemplates"), Table.getTable("ADSWebhookHeaders"), new String[]{"WEBHOOK_ID"}, new String[]{"WEBHOOK_ID"}, 1)
         );
         query.addSelectColumn(Column.getColumn("ADSWebhookTemplates", "*"));
         query.addSelectColumn(Column.getColumn("ADSWebhookParams", "*"));
         query.addSelectColumn(Column.getColumn("ADSWebhookHeaders", "*"));
         query.setCriteria(new Criteria(Column.getColumn("ADSWebhookTemplates", "WEBHOOK_ID"), webhookId, 0));
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         Row row = dataObj.getRow("ADSWebhookTemplates");
         this.name = (String)row.get("NAME");
         this.description = (String)row.get("DESCRIPTION");
         this.url = (String)row.get("URL");
         this.status = (Integer)row.get("STATUS");
         this.userId = (Long)row.get("USER_ID");
         this.createdOn = (Long)row.get("CREATED_ON");
         this.lastModified = (Long)row.get("LAST_MODIFIED");
         this.method = (String)row.get("METHOD");
         this.messageType = (Integer)row.get("MESSAGE_TYPE");
         this.messageBody = (String)row.get("MESSAGE_BODY");
         Iterator it = dataObj.getRows("ADSWebhookParams");
         this.params = new JSONArray();

         while (it.hasNext()) {
            JSONObject obj = new JSONObject();
            row = (Row)it.next();
            obj.put("PARAM_ID", (Long)row.get("PARAM_ID"));
            obj.put("NAME", (String)row.get("PARAM_NAME"));
            obj.put("VALUE", (String)row.get("PARAM_VALUE"));
            this.params.put(obj);
         }

         it = dataObj.getRows("ADSWebhookHeaders");
         this.headers = new JSONArray();

         while (it.hasNext()) {
            JSONObject obj = new JSONObject();
            row = (Row)it.next();
            obj.put("HEADER_ID", (Long)row.get("HEADER_ID"));
            obj.put("NAME", (String)row.get("HEADER_NAME"));
            obj.put("VALUE", (String)row.get("HEADER_VALUE"));
            this.headers.put(obj);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "", (Throwable)var8);
      }
   }

   public void setRow(Row row) {
      try {
         row.set("NAME", this.name);
         row.set("DESCRIPTION", this.description);
         row.set("URL", this.url);
         row.set("STATUS", this.status);
         row.set("USER_ID", this.userId);
         row.set("CREATED_ON", this.createdOn);
         row.set("LAST_MODIFIED", this.lastModified);
         row.set("METHOD", this.method);
         row.set("MESSAGE_TYPE", this.messageType);
         row.set("MESSAGE_BODY", this.messageBody);
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public JSONObject serializeToJson() {
      JSONObject webhookTemplate = new JSONObject();

      try {
         webhookTemplate.put("ID", this.id);
         webhookTemplate.put("NAME", this.name);
         webhookTemplate.put("DESCRIPTION", this.description);
         webhookTemplate.put("URL", this.url);
         webhookTemplate.put("STATUS", this.status);
         webhookTemplate.put("USER_ID", this.userId);
         webhookTemplate.put("CREATED_ON", this.createdOn);
         webhookTemplate.put("LAST_MODIFIED", this.lastModified);
         webhookTemplate.put("METHOD", this.method);
         webhookTemplate.put("MESSAGE_TYPE", this.messageType);
         webhookTemplate.put("MESSAGE_BODY", this.messageBody);
         webhookTemplate.put("PARAMS", this.params);
         webhookTemplate.put("HEADERS", this.headers);
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
      }

      return webhookTemplate;
   }

   public HashMap executeWebhookTemplate() {
      HashMap result = new HashMap();
      BufferedReader rd = null;
      HttpURLConnection connection = null;

      try {
         StringBuilder modifiedUrl = new StringBuilder(this.url);
         StringBuilder paramStr = new StringBuilder();
         String contentTypeHeader = null;
         boolean isContentTypeJSON = false;
         JSONObject finalJsonParams = new JSONObject();

         for (int i = 0; i < this.headers.length(); i++) {
            JSONObject header = (JSONObject)this.headers.get(i);
            String headerName = header.optString("NAME", null);
            String headerValue = header.optString("VALUE", null);
            if (headerName != null && headerName.equalsIgnoreCase("Content-Type")) {
               contentTypeHeader = headerValue;
            }
         }

         isContentTypeJSON = "application/json".equalsIgnoreCase(contentTypeHeader);

         for (int ix = 0; ix < this.params.length(); ix++) {
            JSONObject param = (JSONObject)this.params.get(ix);
            String paramName = param.optString("NAME", null);
            String paramValue = param.optString("VALUE", null);
            if (isContentTypeJSON) {
               finalJsonParams.put(paramName, paramValue);
            } else {
               if (ix > 0) {
                  paramStr.append("&");
               }

               paramStr.append(URLEncoder.encode(paramName, "UTF-8")).append("=").append(URLEncoder.encode(paramValue, "UTF-8"));
            }
         }

         if (this.method.equalsIgnoreCase("GET") && this.params.length() > 0 && modifiedUrl.indexOf("?") == -1) {
            modifiedUrl.append("?");
            modifiedUrl.append(paramStr.toString());
         }

         connection = ADSURLConnection.openADSURLConnection(modifiedUrl.toString(), 75000, this.method);

         for (int ixx = 0; ixx < this.headers.length(); ixx++) {
            JSONObject header = (JSONObject)this.headers.get(ixx);
            String headerName = header.optString("NAME", null);
            String headerValue = header.optString("VALUE", null);
            connection.setRequestProperty(headerName, headerValue);
         }

         if (contentTypeHeader == null) {
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
         }

         if (this.method.equalsIgnoreCase("POST")) {
            byte[] paramBytes;
            if (isContentTypeJSON) {
               paramBytes = finalJsonParams.toString().getBytes("UTF-8");
            } else {
               paramBytes = paramStr.toString().getBytes("UTF-8");
            }

            connection.setRequestProperty("Content-Length", String.valueOf(paramBytes.length));
            connection.getOutputStream().write(paramBytes);
         }

         int status = connection.getResponseCode();
         String contentType = connection.getContentType().toLowerCase();
         int contentLength = connection.getContentLength();
         if (status < 400) {
            rd = new BufferedReader(new InputStreamReader(connection.getInputStream()));
            result.put("isSuccess", true);
         } else {
            rd = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
            result.put("isSuccess", false);
         }

         boolean showResponse = false;
         if (contentType.contains("application/json")
            || contentType.contains("text/html")
            || contentType.contains("text/plain")
            || contentType.contains("text/xml")) {
            showResponse = true;
         }

         result.put("showResponse", showResponse);
         LOGGER.log(Level.FINE, "HTTP request error code :: " + status);
         if (showResponse) {
            String line = "";
            StringBuilder response = new StringBuilder();

            while ((line = rd.readLine()) != null) {
               response.append(line);
               response.append(System.lineSeparator());
            }

            result.put("response", response.toString());
         }
      } catch (Exception var23) {
         LOGGER.log(Level.INFO, "", (Throwable)var23);
         result.put("isSuccess", false);
      } finally {
         if (rd != null) {
            try {
               rd.close();
            } catch (Exception var22) {
               LOGGER.log(Level.INFO, "", (Throwable)var22);
            }
         }
      }

      return result;
   }

   public Long getId() {
      return this.id;
   }

   public String getUrl() {
      return this.url;
   }

   public JSONArray getParams() {
      return this.params;
   }

   public JSONArray getHeaders() {
      return this.headers;
   }

   public void setUrl(String url) {
      this.url = url;
   }

   public void setParams(JSONArray params) {
      this.params = params;
   }

   public void setHeaders(JSONArray params) {
      this.headers = this.headers;
   }
}
