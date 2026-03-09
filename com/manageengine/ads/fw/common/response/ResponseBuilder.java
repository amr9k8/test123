package com.manageengine.ads.fw.common.response;

import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ResponseBuilder {
   private static final Logger LOGGER = Logger.getLogger(ResponseBuilder.class.getName());
   private static Boolean stringifyResponseLargeNumerics = null;
   private JSONObject result = new JSONObject();

   public ResponseBuilder() {
      this.setStatus(BaseStatusCode.getBaseStatusCode(0));
   }

   public static boolean stringifyResponseLargeNumerics() {
      if (stringifyResponseLargeNumerics == null) {
         stringifyResponseLargeNumerics = Boolean.parseBoolean(ObjectFactory.getServiceProperty("ads.response.stringify_large_numerics", "false"));
      }

      return stringifyResponseLargeNumerics;
   }

   public void reset() {
      this.result = new JSONObject();
   }

   public void setCustomResponse(JSONObject response) throws JSONException {
      Iterator<String> keys = this.result.keys();

      while (keys.hasNext()) {
         String key = keys.next();
         response.put(key, this.result.get(key));
      }

      this.result = response;
   }

   public void setResponse(Object response) throws JSONException {
      this.result.put("response", response);
   }

   public void setTotalCount(Long count) throws JSONException {
      this.result.put("totalCount", count);
   }

   public void setCustomTotalCount(Long count) throws JSONException {
      this.result.put("custom_totalCount", count);
   }

   public void setStatus(BaseStatusCode status) {
      try {
         this.result.put("STATUS_CODE", status.getStatusCode());
         this.result.put("STATUS_MSG", status.getDisplayTextKey());
         this.result.put("TB_SHOOTING_LINK", status.getTbShootingLink());
      } catch (JSONException var3) {
         LOGGER.log(Level.SEVERE, "JSON Exception while setting status", (Throwable)var3);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while setting status", (Throwable)var4);
      }
   }

   public void setStatus(JSONObject status) {
      try {
         this.result.put("CUSTOM_STATUS", status);
      } catch (JSONException var3) {
         LOGGER.log(Level.SEVERE, "JSON Exception while setting status", (Throwable)var3);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while setting status", (Throwable)var4);
      }
   }

   public void setCustomStatusMsg(String msg) throws JSONException {
      if (msg == null) {
         this.result.put("STATUS_MSG", BaseStatusCode.getBaseStatusCode(65535).getDisplayText());
      } else {
         this.result.put("STATUS_MSG", msg);
      }
   }

   public void safeSetCustomStatusMsg(String msg) {
      JSONUtil.safePut(this.result, "STATUS_MSG", msg != null ? msg : BaseStatusCode.getBaseStatusCode(65535).getDisplayText());
   }

   public ResponseBuilder resolveStatusMsg(Locale locale) {
      try {
         if (!this.result.isNull("STATUS_MSG")) {
            this.result.put("STATUS_MSG", I18N.getInstance().getBundle(locale).getString(this.result.optString("STATUS_MSG", null)));
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while resolving Status Message", (Throwable)var3);
      }

      return this;
   }

   public String getResponse() {
      return this.getResponse(stringifyResponseLargeNumerics());
   }

   public String getResponse(boolean stringifyResponseLargeNumerics) {
      if (stringifyResponseLargeNumerics) {
         StringUtil.convertLongToString(this.result);
      }

      return this.result.toString();
   }

   public JSONObject getResponseJson() {
      return this.result;
   }

   public boolean hasKey(String key) {
      return !this.result.isNull(key);
   }

   public void appendValue(String key, JSONArray value) throws JSONException {
      if (this.result.has(key)) {
         int len = value.length();
         JSONArray org = this.result.getJSONArray(key);

         for (int index = 0; index < len; index++) {
            org.put(value.get(index));
         }
      } else {
         this.result.put(key, value);
      }
   }

   public void addKeyPair(String key, Object value) throws JSONException {
      this.result.put(key, value);
   }

   public void addKeyPair(String key, ArrayList<?> arrayList) throws JSONException {
      if (arrayList.size() > 0) {
         this.result.put(key, new JSONArray(arrayList));
      }
   }

   public void safeAddKeyPair(String key, Object value) {
      JSONUtil.safePut(this.result, key, value);
   }

   public boolean isSuccess() {
      return "0".equals(this.result.optString("STATUS_CODE"));
   }

   @Override
   public String toString() {
      return this.getResponse();
   }
}
