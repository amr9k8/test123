package com.manageengine.adssp.client.admin;

import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.i18n.translation.CacheHandler;
import com.manageengine.ads.fw.i18n.translation.TranslationHandler;
import com.manageengine.ads.fw.i18n.translation.TranslationUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class LangCustomizationServlet {
   private static volatile LangCustomizationServlet instance = null;
   private static JSONArray rtlLanguages = null;

   public static LangCustomizationServlet getInstance() {
      if (instance == null) {
         synchronized (LangCustomizationServlet.class) {
            if (instance == null) {
               instance = new LangCustomizationServlet();
            }
         }
      }

      return instance;
   }

   private LangCustomizationServlet() {
   }

   public void getResources(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
         String searchQuery = requestDetails.optString("SEARCH_QUERY", null);
         Long localeId = requestDetails.getLong("LOCALE_ID");
         TranslationHandler th = TranslationHandler.getInstance();
         Locale locale = ResourceBundleMgr.getInstance().getLocale(localeId);
         if (th == null) {
            return;
         }

         JSONArray result;
         if (TranslationHandler.resultMapping.containsKey(localeId)) {
            HashMap<String, JSONObject> resultCache = (HashMap<String, JSONObject>)TranslationHandler.resultMapping.get(localeId);
            JSONObject cResult = th.search(locale, requestDetails);
            resultCache.put(searchQuery, cResult);
            JSONArray searchResult = th.processResult(cResult, requestDetails);
            TranslationHandler.resultLength = searchResult.length();
            result = TranslationUtil.getPagination(requestDetails, searchResult);
         } else {
            JSONObject cResult = th.search(locale, requestDetails);
            HashMap<String, JSONObject> resultCache = new HashMap<>();
            resultCache.put(searchQuery, cResult);
            TranslationHandler.resultMapping.put(localeId, resultCache);
            JSONArray searchResult = th.processResult(cResult, requestDetails);
            TranslationHandler.resultLength = searchResult.length();
            result = TranslationUtil.getPagination(requestDetails, searchResult);
            if (TranslationHandler.isTimerDisabled) {
               ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
               scheduler.schedule(() -> {
                  new CacheHandler().run();
               }, 180L, TimeUnit.SECONDS);
               scheduler.shutdown();
               TranslationHandler.isTimerDisabled = false;
            }
         }

         CommonUtil.setResponseJSON(response, result.toString());
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }

   public void modify(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject obj = new JSONObject();
      JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      Long localeId = requestDetails.getLong("LOCALE_ID");
      Locale locale = ResourceBundleMgr.getInstance().getLocale(localeId);
      if (!ClusterUtil.isFileUpdateAllowed()) {
         obj.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
         CommonUtil.setResponseText(response, obj.toString());
      } else {
         if (TranslationHandler.modifyProperty(requestDetails, locale)) {
            obj.put("sSTATUS", rb.getString("ads.common.text.modify.success"));
            CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "I18N_CLEAR_CACHE", "true");
            I18N.clearCache();
            if (ClusterUtil.isClusteringEnabled()) {
               this.setI18nClearCacheParam();
            }
         } else {
            obj.put("eSTATUS", rb.getString("ads.common.text.modify.failure"));
         }

         CommonUtil.setResponseJSON(response, obj.toString());
      }
   }

   public void bulkModify(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject obj = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         String str = request.getParameter("DATA");
         JSONObject data = new JSONObject(str);
         Long localeId = data.getLong("LOCALE_ID");
         Locale locale = ResourceBundleMgr.getInstance().getLocale(localeId);
         if (!ClusterUtil.isFileUpdateAllowed()) {
            obj.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
            CommonUtil.setResponseText(response, obj.toString());
            return;
         }

         if (TranslationHandler.bulkModifyPropertyFile(request, locale)) {
            obj.put("sSTATUS", rb.getString("ads.common.text.modify.success"));
            CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "I18N_CLEAR_CACHE", "true");
            if (ClusterUtil.isClusteringEnabled()) {
               this.setI18nClearCacheParam();
            }
         } else {
            obj.put("eSTATUS", rb.getString("ads.common.text.modify.failure"));
         }
      } catch (Exception var9) {
         obj.put("eSTATUS", rb.getString("ads.common.text.modify.failure"));
         var9.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, obj.toString());
   }

   public void reset(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
      JSONObject obj = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      String key = requestDetails.optString("KEY", null);
      Long localeId = requestDetails.getLong("LOCALE_ID");
      Locale locale = ResourceBundleMgr.getInstance().getLocale(localeId);
      String bPath = requestDetails.optString("PATH", null);
      if (!ClusterUtil.isFileUpdateAllowed()) {
         obj.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
         CommonUtil.setResponseText(response, obj.toString());
      } else {
         if (TranslationHandler.reset(key, bPath, localeId, locale)) {
            obj.put("sSTATUS", rb.getString("ads.common.text_remove.success_message"));
            CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "I18N_CLEAR_CACHE", "true");
            if (ClusterUtil.isClusteringEnabled()) {
               this.setI18nClearCacheParam();
            }
         } else {
            obj.put("eSTATUS", rb.getString("ads.common.text_remove.error_message"));
         }

         CommonUtil.setResponseJSON(response, obj.toString());
      }
   }

   public void resetAll(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
      JSONObject obj = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      Long localeId = requestDetails.getLong("LOCALE_ID");
      Locale locale = ResourceBundleMgr.getInstance().getLocale(localeId);
      if (!ClusterUtil.isFileUpdateAllowed()) {
         obj.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
         CommonUtil.setResponseText(response, obj.toString());
      } else {
         if (TranslationHandler.reset(null, null, localeId, locale)) {
            obj.put("sSTATUS", rb.getString("ads.common.text_remove.success_message"));
            CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "I18N_CLEAR_CACHE", "true");
            if (ClusterUtil.isClusteringEnabled()) {
               this.setI18nClearCacheParam();
            }
         } else {
            obj.put("eSTATUS", rb.getString("ads.common.text_remove.error_message"));
         }

         CommonUtil.setResponseJSON(response, obj.toString());
      }
   }

   private void setI18nClearCacheParam() {
      for (Map<String, Object> node : ClusterUtil.getSecondaryNodeDetails()) {
         CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "I18N_CLEAR_CACHE_" + node.get("NODE_NAME"), "true");
      }
   }

   public void getInitValues(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject initialValues = new JSONObject();
      JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
      int size = 0;
      int resultCount = 0;
      Long localeId = requestDetails.getLong("LOCALE_ID");
      String searchQuery = requestDetails.optString("SEARCH_QUERY", null);
      Locale locale = ResourceBundleMgr.getInstance().getLocale(localeId);
      size = TranslationUtil.getModifiedCount(locale);
      if (TranslationHandler.resultMapping.containsKey(localeId) && ((HashMap)TranslationHandler.resultMapping.get(localeId)).containsKey(searchQuery)) {
         resultCount = TranslationHandler.resultLength;
      }

      try {
         initialValues.put("resultCount", resultCount);
         initialValues.put("modifiedCount", size);
         boolean cache = false;
         String i18nClearCache = null;
         if (ClusterUtil.isClusteringEnabled() && !ClusterUtil.isPrimaryNode()) {
            i18nClearCache = CommonUtil.getProductParamValue("I18N_CLEAR_CACHE_" + ClusterUtil.getCurrNodeName());
         } else {
            i18nClearCache = CommonUtil.getProductParamValue("I18N_CLEAR_CACHE");
         }

         if (i18nClearCache != null) {
            cache = true;
         }

         initialValues.put("i18nCache", cache);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, initialValues.toString());
   }

   public void getModifiedText(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
      JSONArray modifiedValue = new JSONArray();
      Long localeId = requestDetails.getLong("LOCALE_ID");
      Locale locale = ResourceBundleMgr.getInstance().getLocale(localeId);

      try {
         modifiedValue = TranslationUtil.loadCustomerExtResourceFile(locale);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, modifiedValue.toString());
   }

   public void getParentText(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
      JSONObject obj = new JSONObject();
      String key = requestDetails.optString("KEY", null);
      Long localeId = requestDetails.getLong("LOCALE_ID");
      String bPath = requestDetails.optString("PATH", null);
      Locale locale = ResourceBundleMgr.getInstance().getLocale(localeId);
      String toBeReplaced = TranslationUtil.getParentValueIfExist(locale, key, bPath);
      if (toBeReplaced != null) {
         obj.put("to_be_replaced", toBeReplaced);
      } else {
         obj.put("to_be_replaced", "");
      }

      CommonUtil.setResponseJSON(response, obj.toString());
   }

   public void getParams(HttpServletRequest request, HttpServletResponse response) throws Exception {
      boolean isNoteEnabled = true;
      HttpSession session = request.getSession();
      ResourceBundleMgr rbMgr = ResourceBundleMgr.getInstance();
      if (session.getAttribute("isNoteEnabled") != null) {
         isNoteEnabled = false;
      }

      JSONObject obj = new JSONObject();
      if (rtlLanguages == null) {
         rtlLanguages = ResourceBundleMgr.getRTLLanguages();
      }

      Locale locale = rbMgr.getServerLocale();
      Long selectedLanguage = rbMgr.getLocaleId(locale.toString());
      if (selectedLanguage == -1L || selectedLanguage == 0L) {
         selectedLanguage = rbMgr.getLocaleId("en_US");
         if (selectedLanguage == 0L) {
            selectedLanguage = 1L;
         }
      }

      obj.put("rtl", rtlLanguages);
      obj.put("SELECTED_LANGUAGE", selectedLanguage);
      obj.put("IS_NOTE_ENABLED", isNoteEnabled);
      CommonUtil.setResponseJSON(response, obj.toString());
   }

   public void disableNote(HttpServletRequest request, HttpServletResponse response) throws Exception {
      HttpSession session = request.getSession();
      session.setAttribute("isNoteEnabled", false);
   }
}
