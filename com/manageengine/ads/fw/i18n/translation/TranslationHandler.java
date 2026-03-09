package com.manageengine.ads.fw.i18n.translation;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.OutputStream;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class TranslationHandler {
   private static TranslationHandler th = null;
   private static Logger out = Logger.getLogger("ADSLogger");
   public static HashMap<Long, HashMap<String, JSONObject>> resultMapping = new HashMap<>();
   public static boolean isTimerDisabled = true;
   public static int resultLength = 0;

   public static TranslationHandler getInstance() throws Exception {
      if (th == null) {
         if (!TranslationUtil.loadResourceConfigFile()) {
            th = null;
         } else {
            th = new TranslationHandler();
         }
      }

      return th;
   }

   public JSONObject search(Locale locale, JSONObject queryParams) throws Exception {
      return queryParams.optString("SEARCH_QUERY", null).equals("") ? this.initialSearch(locale, queryParams) : this.searchWithQuery(locale, queryParams);
   }

   public JSONObject initialSearch(Locale locale, JSONObject queryParams) throws Exception {
      JSONObject cResult = new JSONObject();
      I18N i18n = new I18N();
      Properties props = null;

      for (int i = 0; i < TranslationUtil.totalResourceFile; i++) {
         String basePath = TranslationUtil.resourceFilePath.optString(i, null);
         String extendedBaseName = TranslationUtil.getCustomerExtPath(basePath);
         basePath = System.getProperty("server.home") + File.separator + "resources" + File.separator + basePath;
         if (TranslationUtil.isFileExist(locale, basePath)) {
            boolean fileExist = TranslationUtil.isFileExist(locale, extendedBaseName);
            if (fileExist) {
               extendedBaseName = extendedBaseName + "_" + locale + ".properties";
               props = TranslationUtil.getModifiedKeys(locale, extendedBaseName);
            }

            try {
               String baseName = TranslationUtil.resourceFilePath.optString(i, null);
               String propType = TranslationUtil.resourceFileType.optString(baseName);
               ADSResourceBundle rb = i18n.getBundle(locale, propType);
               if (rb != null) {
                  String value = null;
                  Enumeration EnumKeys = rb.getKeys();

                  for (Object k : new HashSet(Collections.list(EnumKeys))) {
                     JSONObject Result = new JSONObject();
                     String key = (String)k;
                     Result.put("KEY", key);
                     Result.put("PATH", baseName);
                     if (fileExist && props.containsKey(key)) {
                        Result.put("CUSTOMIZED", true);
                        Result.put("VALUE", props.getProperty(key));
                     } else if (fileExist && rb.getParentValue(key) != key && rb.getParentValue(key) != null) {
                        value = rb.getParentValue(key);
                        Result.put("CUSTOMIZED", false);
                        Result.put("VALUE", value);
                     } else {
                        if (rb.getLocale().equals(locale)) {
                           value = rb.getString(key);
                        } else {
                           value = rb.getParentValue(key) != null ? rb.getParentValue(key) : "";
                        }

                        Result.put("CUSTOMIZED", false);
                        Result.put("VALUE", value);
                     }

                     cResult.put(key + "_" + propType, Result);
                  }
               }
            } catch (Exception var20) {
               out.log(Level.INFO, " ", (Throwable)var20);
            }
         }
      }

      return this.removeSkippedKeys(cResult);
   }

   public JSONObject searchWithQuery(Locale locale, JSONObject queryParams) throws Exception {
      String searchQuery = queryParams.optString("SEARCH_QUERY", null);
      JSONObject cResult = new JSONObject();
      Properties props = null;
      I18N i18n = new I18N();

      for (int i = 0; i < TranslationUtil.totalResourceFile; i++) {
         String bPath = TranslationUtil.resourceFilePath.optString(i, null);
         String extendedBaseName = TranslationUtil.getCustomerExtPath(bPath);
         bPath = System.getProperty("server.home") + File.separator + "resources" + File.separator + bPath;
         if (TranslationUtil.isFileExist(locale, bPath)) {
            boolean fileExist = TranslationUtil.isFileExist(locale, extendedBaseName);
            if (fileExist) {
               extendedBaseName = extendedBaseName + "_" + locale + ".properties";
               props = TranslationUtil.getModifiedKeys(locale, extendedBaseName);
            }

            try {
               String baseName = TranslationUtil.resourceFilePath.optString(i, null);
               String propType = TranslationUtil.resourceFileType.optString(baseName);
               ADSResourceBundle rb = i18n.getBundle(locale, propType);
               if (rb != null) {
                  Enumeration EnumKeys = rb.getKeys();

                  for (Object k : new HashSet(Collections.list(EnumKeys))) {
                     String key = (String)k;
                     String value = null;
                     boolean customized = false;
                     if (fileExist && props.containsKey(key)) {
                        value = props.getProperty(key);
                        customized = true;
                     } else if (fileExist && rb.getParentValue(key) != null && rb.getParentValue(key) != key) {
                        value = rb.getParentValue(key);
                        customized = false;
                     } else {
                        if (rb.getLocale().equals(locale)) {
                           value = rb.getString(key);
                        } else {
                           value = rb.getParentValue(key) != null ? rb.getParentValue(key) : "";
                        }

                        customized = false;
                     }

                     if (value.toLowerCase().contains(searchQuery.toLowerCase())) {
                        JSONObject Result = new JSONObject();
                        Result.put("KEY", key);
                        Result.put("VALUE", value);
                        Result.put("CUSTOMIZED", customized);
                        Result.put("PATH", baseName);
                        cResult.put(key + "_" + propType, Result);
                     }
                  }
               }
            } catch (Exception var22) {
               out.log(Level.INFO, " ", (Throwable)var22);
            }
         }
      }

      return this.removeSkippedKeys(cResult);
   }

   public JSONArray processResult(JSONObject cResult, JSONObject queryParams) throws JSONException {
      JSONArray searchResult = new JSONArray();
      String searchQuery = queryParams.optString("SEARCH_QUERY");
      boolean isCaseSensitive = queryParams.getBoolean("IS_CASE_SENSITIVE");
      boolean matchWholeWord = queryParams.getBoolean("MATCH_WHOLE_WORD");
      Pattern p = getRegExPattern(searchQuery, isCaseSensitive, matchWholeWord);
      Iterator keys = cResult.keys();

      while (keys.hasNext()) {
         String key = (String)keys.next();
         String sValue = cResult.getJSONObject(key).optString("VALUE", null);
         if (p.matcher(sValue).find()) {
            searchResult.put(cResult.getJSONObject(key));
         }
      }

      return searchResult;
   }

   public static void updateCache(String key, String value, Long localeId, boolean customized) throws JSONException {
      if (resultMapping.containsKey(localeId)) {
         HashMap<String, JSONObject> resultCache = resultMapping.get(localeId);

         for (String searchQuery : resultCache.keySet()) {
            JSONObject cResult = resultCache.get(searchQuery);
            if (cResult.has(key)) {
               JSONObject result = cResult.getJSONObject(key);
               result.put("VALUE", value);
               result.put("CUSTOMIZED", customized);
               cResult.put(searchQuery, result);
            }
         }

         resultMapping.put(localeId, resultCache);
      }
   }

   public static boolean modifyProperty(JSONObject queryParams) throws Exception {
      boolean status = false;
      Long localeId = queryParams.getLong("LOCALE_ID");
      Locale locale = I18NUtil.getLocale(localeId);
      if (!I18NUtil.isResourceBundleExist(locale)) {
         locale = I18NUtil.getDefaultLocale();
      }

      String bPath = queryParams.optString("PATH", null);
      TranslationUtil.createExtResourceFile(locale, bPath);
      String key = queryParams.optString("KEY", null);
      if (checkScript(queryParams.optString("VALUE"))) {
         String value = queryParams.optString("VALUE", null);
         return updateResourceBundle(bPath, key, value, true, localeId, locale);
      } else {
         return false;
      }
   }

   private static boolean checkScript(String name) {
      if (null != name && !name.contains("<script") && !name.contains("</script>")) {
         String patternString = ".*javascript:.*|.*//.*|.*<.*|.*>.*";
         Pattern pattern = Pattern.compile(patternString);
         String[] values = name.split("\n");

         for (String value : values) {
            if (pattern.matcher(value.trim()).matches()) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public static boolean modifyProperty(JSONObject queryParams, Locale locale) throws Exception {
      boolean status = false;
      Long localeId = queryParams.getLong("LOCALE_ID");
      String bPath = queryParams.optString("PATH", null);
      TranslationUtil.createExtResourceFile(locale, bPath);
      String key = queryParams.optString("KEY", null);
      if (checkScript(queryParams.optString("VALUE"))) {
         String value = queryParams.optString("VALUE", null);
         return updateResourceBundle(bPath, key, value, true, localeId, locale);
      } else {
         return false;
      }
   }

   public static boolean bulkModifyPropertyFile(HttpServletRequest request) {
      Locale locale;
      try {
         String str = request.getParameter("DATA");
         JSONObject obj = new JSONObject(str);
         Long localeId = obj.getLong("LOCALE_ID");
         locale = I18NUtil.getLocale(localeId);
      } catch (Exception var5) {
         locale = I18NUtil.getDefaultLocale();
         var5.printStackTrace();
      }

      return bulkModifyPropertyFile(request, locale);
   }

   public static boolean bulkModifyPropertyFile(HttpServletRequest request, Locale locale) {
      boolean status = true;

      try {
         String str = request.getParameter("DATA");
         JSONObject obj = new JSONObject(str);
         Long localeId = obj.getLong("LOCALE_ID");
         String replaceWith = obj.optString("REPLACE_WITH", null);
         if (!checkScript(replaceWith)) {
            return false;
         }

         String searchFor = obj.optString("SEARCH_FOR", null);
         boolean isCaseSensitive = obj.getBoolean("IS_CASE_SENSITIVE");
         boolean matchWholeWord = obj.getBoolean("MATCH_WHOLE_WORD");
         Pattern p = getRegExPattern(searchFor, isCaseSensitive, matchWholeWord);
         String keyString = obj.optString("KEY_ARRAY", null);
         JSONArray keys = new JSONArray(keyString);

         for (int index = 0; keys.length() > index; index++) {
            JSONObject keyInstance = new JSONObject(keys.get(index).toString());
            String bPath = keyInstance.optString("PATH", null);
            TranslationUtil.createExtResourceFile(locale, bPath);
            String key = keyInstance.optString("KEY", null);
            String extPath = TranslationUtil.getCustomerExtPath(bPath);
            if (!SecurityFileUtil.isFilePathMatched(extPath + "_" + locale + ".properties", extPath)) {
               throw BaseStatusCode.getBaseStatusCode(7434);
            }

            extPath = extPath + "_" + locale + ".properties";
            FileReader in = new FileReader(extPath);
            Properties props = new Properties();
            props.load(in);
            FileOutputStream os = new FileOutputStream(extPath);
            String value;
            if (props.containsKey(key)) {
               value = props.getProperty(key);
            } else {
               value = TranslationUtil.getParentValue(locale, key, bPath);
            }

            try {
               String result = p.matcher(value).replaceAll(replaceWith);
               props.setProperty(key, result);
               updateCache(key, result, localeId, true);
               props.store(os, null);
            } catch (Exception var23) {
               out.log(Level.INFO, "Exception in TranslationHandler.bulkModifyPropertyFile():" + var23.getMessage());
               props.store(os, null);
               status = false;
            }

            os.close();
            in.close();
         }
      } catch (Exception var24) {
         out.log(Level.INFO, " ", (Throwable)var24);
         status = false;
      }

      return status;
   }

   public static boolean reset(String key, String bPath, Long localeId) {
      Locale locale = I18NUtil.getLocale(localeId);
      return reset(key, bPath, localeId, locale);
   }

   public static boolean reset(String key, String bPath, Long localeId, Locale locale) {
      boolean status = false;

      try {
         if (key == null) {
            for (int i = 0; i < TranslationUtil.totalResourceFile; i++) {
               bPath = TranslationUtil.resourceFilePath.optString(i, null);
               String extPath = TranslationUtil.getCustomerExtPath(bPath);
               if (TranslationUtil.isFileExist(locale, extPath)) {
                  if (!SecurityFileUtil.isFilePathMatched(extPath + "_" + locale + ".properties", extPath)) {
                     throw BaseStatusCode.getBaseStatusCode(7434);
                  }

                  extPath = extPath + "_" + locale + ".properties";
                  FileReader in = new FileReader(extPath);
                  Properties props = new Properties();
                  props.load(in);

                  for (String var13 : props.keySet()) {
                     String value = TranslationUtil.getParentValue(locale, var13, bPath);
                     updateCache(var13, value, localeId, false);
                  }

                  props.clear();
                  OutputStream os = new FileOutputStream(extPath);
                  props.store(os, null);
                  os.close();
                  in.close();
               }
            }

            status = true;
         } else {
            String extPath = TranslationUtil.getCustomerExtPath(bPath);
            if (extPath == null) {
               return status;
            }

            status = updateResourceBundle(bPath, key, null, false, localeId, locale);
         }
      } catch (Exception var12) {
         out.log(Level.INFO, " ", (Throwable)var12);
      }

      return status;
   }

   public JSONObject removeSkippedKeys(JSONObject cResult) throws Exception {
      for (String baseName : TranslationUtil.skipKeys.keySet()) {
         String propType = TranslationUtil.resourceFileType.optString(baseName);
         List<String> skipKeys = TranslationUtil.skipKeys.get(baseName);

         for (int i = 0; i < skipKeys.size(); i++) {
            String skipKey = skipKeys.get(i);
            if (cResult.has(skipKey + "_" + propType)) {
               cResult.remove(skipKey + "_" + propType);
            }
         }
      }

      return cResult;
   }

   public JSONArray getRTLLanguages() {
      JSONArray rtlLanguageArray = new JSONArray();
      Set<String> keys = TranslationUtil.rtlLanguage.keySet();
      Iterator its = keys.iterator();

      while (its.hasNext()) {
         rtlLanguageArray.put(TranslationUtil.rtlLanguage.get(its.next()));
      }

      return rtlLanguageArray;
   }

   public static Pattern getRegExPattern(String searchFor, boolean isCaseSensitive, boolean matchWholeWord) {
      if (isCaseSensitive && matchWholeWord) {
         return Pattern.compile("(?<=^|\\s)" + Pattern.quote(searchFor) + "(?=\\s|$)");
      } else if (isCaseSensitive) {
         return Pattern.compile(Pattern.quote(searchFor));
      } else {
         return matchWholeWord ? Pattern.compile("(?<=^|\\s)" + Pattern.quote(searchFor) + "(?=\\s|$)", 2) : Pattern.compile(Pattern.quote(searchFor), 2);
      }
   }

   public static boolean updateResourceBundle(String bPath, String key, String value, boolean isModify, Long localeId, Locale locale) throws Exception {
      String extPath = TranslationUtil.getCustomerExtPath(bPath);
      if (SecurityFileUtil.isFilePathMatched(extPath + "_" + locale + ".properties", extPath)) {
         extPath = extPath + "_" + locale + ".properties";

         try {
            FileReader in = new FileReader(extPath);
            Properties props = new Properties();
            props.load(in);
            OutputStream os = new FileOutputStream(extPath);
            boolean customized;
            if (isModify) {
               props.setProperty(key, value);
               customized = true;
            } else {
               value = TranslationUtil.getParentValue(locale, key, bPath);
               props.remove(key);
               customized = false;
            }

            props.store(os, null);
            os.close();
            in.close();
            updateCache(key, value, localeId, customized);
            return true;
         } catch (Exception var11) {
            out.log(Level.INFO, " ", (Throwable)var11);
            return false;
         }
      } else {
         throw BaseStatusCode.getBaseStatusCode(7434);
      }
   }
}
