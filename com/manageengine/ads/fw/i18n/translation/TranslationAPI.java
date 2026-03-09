package com.manageengine.ads.fw.i18n.translation;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.util.HashMap;
import java.util.Locale;
import java.util.Timer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class TranslationAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile TranslationAPI instance = null;

   private TranslationAPI() {
   }

   public static TranslationAPI getInstance() {
      if (instance == null) {
         synchronized (TranslationAPI.class) {
            if (instance == null) {
               instance = new TranslationAPI();
            }
         }
      }

      return instance;
   }

   public String getResources(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
      String searchQuery = requestDetails.optString("SEARCH_QUERY", null);
      Long localeId = requestDetails.getLong("LOCALE_ID");
      TranslationHandler th = TranslationHandler.getInstance();
      Locale locale = I18NUtil.getLocale(localeId);
      new JSONArray();
      if (th == null) {
         return null;
      } else {
         if (!I18NUtil.isResourceBundleExist(locale)) {
            locale = I18NUtil.getDefaultLocale();
         }

         JSONArray var13;
         if (TranslationHandler.resultMapping.containsKey(localeId)) {
            if (TranslationHandler.resultMapping.get(localeId).containsKey(searchQuery)) {
               JSONObject cResult = TranslationHandler.resultMapping.get(localeId).get(searchQuery);
               JSONArray searchResult = th.processResult(cResult, requestDetails);
               var13 = TranslationUtil.getPagination(requestDetails, searchResult);
            }

            HashMap<String, JSONObject> resultCache = TranslationHandler.resultMapping.get(localeId);
            JSONObject cResult = th.search(locale, requestDetails);
            resultCache.put(searchQuery, cResult);
            JSONArray searchResult = th.processResult(cResult, requestDetails);
            TranslationHandler.resultLength = searchResult.length();
            var13 = TranslationUtil.getPagination(requestDetails, searchResult);
         } else {
            JSONObject cResult = th.search(locale, requestDetails);
            HashMap<String, JSONObject> resultCache = new HashMap<>();
            resultCache.put(searchQuery, cResult);
            TranslationHandler.resultMapping.put(localeId, resultCache);
            JSONArray searchResult = th.processResult(cResult, requestDetails);
            TranslationHandler.resultLength = searchResult.length();
            var13 = TranslationUtil.getPagination(requestDetails, searchResult);
            if (TranslationHandler.isTimerDisabled) {
               Timer timer = new Timer();
               timer.schedule(new CacheHandler(), 180000L, 180000L);
               TranslationHandler.isTimerDisabled = false;
            }
         }

         CommonUtil.setResponseText(response, var13.toString());
         return null;
      }
   }

   public String modify(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject obj = new JSONObject();
      JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      if (TranslationHandler.modifyProperty(requestDetails)) {
         obj.put("sSTATUS", rb.getString("ads.common.text.modify.success"));
         CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "I18N_CLEAR_CACHE", "true");
      } else {
         obj.put("eSTATUS", rb.getString("ads.common.text.modify.failure"));
      }

      CommonUtil.setResponseText(response, obj.toString());
      return null;
   }

   public String bulkModify(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject obj = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      if (TranslationHandler.bulkModifyPropertyFile(request)) {
         obj.put("sSTATUS", rb.getString("ads.common.text.modify.success"));
         CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "I18N_CLEAR_CACHE", "true");
      } else {
         obj.put("eSTATUS", rb.getString("ads.common.text.modify.failure"));
      }

      CommonUtil.setResponseText(response, obj.toString());
      return null;
   }

   public String reset(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
      JSONObject obj = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      String key = requestDetails.optString("KEY", null);
      Long localeId = requestDetails.getLong("LOCALE_ID");
      String bPath = requestDetails.optString("PATH", null);
      if (TranslationHandler.reset(key, bPath, localeId)) {
         obj.put("sSTATUS", rb.getString("ads.common.text_remove.success_message"));
         CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "I18N_CLEAR_CACHE", "true");
      } else {
         obj.put("eSTATUS", rb.getString("ads.common.text_remove.error_message"));
      }

      CommonUtil.setResponseText(response, obj.toString());
      return null;
   }

   public String resetAll(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
      JSONObject obj = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      Long localeId = requestDetails.getLong("LOCALE_ID");
      if (TranslationHandler.reset(null, null, localeId)) {
         obj.put("sSTATUS", rb.getString("ads.common.text_remove.success_message"));
         CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "I18N_CLEAR_CACHE", "true");
      } else {
         obj.put("eSTATUS", rb.getString("ads.common.text_remove.error_message"));
      }

      CommonUtil.setResponseText(response, obj.toString());
      return null;
   }

   public String getInitValues(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject initialValues = new JSONObject();
      JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
      int size = 0;
      int resultCount = 0;
      Long localeId = requestDetails.getLong("LOCALE_ID");
      String searchQuery = requestDetails.optString("SEARCH_QUERY", null);
      Locale locale = I18NUtil.getLocale(localeId);
      if (!I18NUtil.isResourceBundleExist(locale)) {
         locale = I18NUtil.getDefaultLocale();
      }

      size = TranslationUtil.getModifiedCount(locale);
      if (TranslationHandler.resultMapping.containsKey(localeId) && TranslationHandler.resultMapping.get(localeId).containsKey(searchQuery)) {
         resultCount = TranslationHandler.resultLength;
      }

      try {
         initialValues.put("resultCount", resultCount);
         initialValues.put("modifiedCount", size);
         boolean cache = false;
         if (CommonUtil.getProductParamValue("I18N_CLEAR_CACHE") != null) {
            cache = true;
         }

         initialValues.put("i18nCache", cache);
      } catch (Exception var11) {
         out.log(Level.INFO, "Exception in TranslationAction.getInitValues():" + var11.getMessage());
      }

      CommonUtil.setResponseText(response, initialValues.toString());
      return null;
   }

   public String getModifiedText(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
      JSONArray modifiedValue = new JSONArray();
      Long localeId = requestDetails.getLong("LOCALE_ID");
      Locale locale = I18NUtil.getLocale(localeId);
      if (!I18NUtil.isResourceBundleExist(locale)) {
         locale = I18NUtil.getDefaultLocale();
      }

      try {
         modifiedValue = TranslationUtil.loadCustomerExtResourceFile(locale);
      } catch (Exception var8) {
         out.log(Level.INFO, "Exception in TranslationAction.getModifiedText():" + var8.getMessage());
      }

      CommonUtil.setResponseText(response, modifiedValue.toString());
      return null;
   }

   public String getParentText(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
      JSONObject obj = new JSONObject();
      String key = requestDetails.optString("KEY", null);
      Long localeId = requestDetails.getLong("LOCALE_ID");
      String bPath = requestDetails.optString("PATH", null);
      Locale locale = I18NUtil.getLocale(localeId);
      if (!I18NUtil.isResourceBundleExist(locale)) {
         locale = I18NUtil.getDefaultLocale();
      }

      String toBeReplaced = TranslationUtil.getParentValue(locale, key, bPath);
      if (toBeReplaced != null) {
         obj.put("to_be_replaced", toBeReplaced);
      }

      CommonUtil.setResponseText(response, obj.toString());
      return null;
   }

   public String getParams(HttpServletRequest request, HttpServletResponse response) throws Exception {
      boolean isNoteEnabled = true;
      HttpSession session = request.getSession();
      if (session.getAttribute("isNoteEnabled") != null) {
         isNoteEnabled = false;
      }

      JSONObject obj = new JSONObject();
      TranslationHandler th = TranslationHandler.getInstance();
      JSONArray rtlLanguage = th.getRTLLanguages();
      int selectedLanguage = TranslationUtil.getSelectedLanguage(request);
      obj.put("rtl", rtlLanguage);
      obj.put("SELECTED_LANGUAGE", selectedLanguage);
      obj.put("IS_NOTE_ENABLED", isNoteEnabled);
      CommonUtil.setResponseText(response, obj.toString());
      return null;
   }

   public String disableNote(HttpServletRequest request, HttpServletResponse response) {
      HttpSession session = request.getSession();
      session.setAttribute("isNoteEnabled", false);
      return null;
   }
}
