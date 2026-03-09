package com.manageengine.ads.fw.i18n.translation;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class TranslationUtil {
   public static JSONArray resourceFilePath = new JSONArray();
   public static JSONObject resourceFileType = new JSONObject();
   public static HashMap<String, Integer> rtlLanguage = new HashMap<>();
   public static HashMap<String, List> skipKeys = new HashMap<>();
   public static int totalResourceFile;
   private static Logger out = Logger.getLogger("ADSLogger");

   public static int getModifiedCount(Locale locale) throws Exception {
      int size = 0;
      Properties props = null;

      for (int i = 0; i < totalResourceFile; i++) {
         String path = getCustomerExtPath(resourceFilePath.optString(i, null));
         if (isFileExist(locale, path)) {
            path = path + "_" + locale + ".properties";
            props = getModifiedKeys(locale, path);
            size += props.size();
         }
      }

      return size;
   }

   public static Properties getModifiedKeys(Locale locale, String filePath) throws BaseStatusCode {
      Properties props = new Properties();
      String path = null;
      if (SecurityFileUtil.isFilePathMatched(filePath, System.getProperty("server.home"))) {
         path = filePath;

         try {
            FileReader in = new FileReader(path);
            props.load(in);
            in.close();
         } catch (Exception var5) {
            out.log(Level.INFO, " ", (Throwable)var5);
         }

         return props;
      } else {
         throw BaseStatusCode.getBaseStatusCode(7434);
      }
   }

   public static JSONArray getPagination(JSONObject queryParams, JSONArray searchResult) throws Exception {
      JSONArray result = new JSONArray();
      if (searchResult.length() == 0) {
         return result;
      } else {
         int recPerPage = queryParams.getInt("RECORDS_PER_PAGE");
         int pageNav = queryParams.getInt("PAGE");
         int startCount = recPerPage * pageNav - recPerPage;
         startCount = startCount < 0 ? 0 : startCount;
         int endCount = startCount + recPerPage;
         endCount = endCount < searchResult.length() ? endCount : searchResult.length();
         if (searchResult.length() < startCount) {
            return result;
         } else {
            while (startCount != endCount) {
               result.put(searchResult.getJSONObject(startCount));
               startCount++;
            }

            return result;
         }
      }
   }

   public static boolean loadResourceConfigFile() {
      totalResourceFile = 0;
      String xmlFilePath = System.getProperty("server.home") + File.separator + "conf" + File.separator + "i18n-config.xml";
      boolean status = false;

      try {
         File fXmlFile = new File(xmlFilePath);
         DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
         DocumentBuilder dBuilder = dbFactory.newDocumentBuilder();
         Document doc = dBuilder.parse(fXmlFile);
         doc.getDocumentElement().normalize();
         NodeList translationTag = doc.getElementsByTagName("translation");
         Node translationNode = translationTag.item(0);
         NodeList nList = ((Element)translationNode).getElementsByTagName("directory");

         for (int temp = 0; temp < nList.getLength(); temp++) {
            Node nNode = nList.item(temp);
            if (nNode.getNodeType() == 1) {
               Element eElement = (Element)nNode;
               String directory = eElement.getAttribute("path");
               String type = eElement.getAttribute("type");
               if (!directory.isEmpty()) {
                  directory = directory + "/";
               }

               String filename = eElement.getElementsByTagName("filename").item(0).getTextContent();
               String baseName = directory + filename;
               totalResourceFile++;
               resourceFilePath.put(baseName);
               resourceFileType.put(baseName, type);
               NodeList nkeysList = eElement.getElementsByTagName("skipped-key");
               List<String> keysList = new ArrayList<>();

               for (int count = 0; count < nkeysList.getLength(); count++) {
                  Node node1 = nkeysList.item(count);
                  if (node1.getNodeType() == 1) {
                     Element key = (Element)node1;
                     keysList.add(key.getTextContent());
                  }
               }

               skipKeys.put(baseName, keysList);
            }
         }

         nList = doc.getElementsByTagName("rtl");

         for (int tempx = 0; tempx < nList.getLength(); tempx++) {
            Node nNode = nList.item(tempx);
            if (nNode.getNodeType() == 1) {
               Element eElement = (Element)nNode;
               String language = eElement.getAttribute("language");
               if (language != null) {
                  int lID = Integer.parseInt(language);
                  rtlLanguage.put(language, lID);
               }
            }
         }

         status = true;
      } catch (Exception var21) {
         out.log(Level.INFO, " ", (Throwable)var21);
      }

      return status;
   }

   public static boolean isFileExist(Locale locale, String path) {
      boolean fileExist = false;
      path = path + "_" + locale + ".properties";

      try {
         fileExist = new File(path).exists();
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }

      return fileExist;
   }

   public static void createExtResourceFile(Locale locale, String bPath) throws Exception {
      new JSONObject();
      String extPath = getCustomerExtPath(bPath);

      try {
         File file = new File(extPath + "_" + locale + ".properties");
         if (!file.exists()) {
            file.createNewFile();
         }
      } catch (Exception var9) {
         String path = extPath.substring(0, extPath.lastIndexOf("/"));
         File filex = new File(path);
         filex.mkdirs();
         filex = new File(extPath + "_" + locale + ".properties");

         try {
            filex.createNewFile();
         } catch (Exception var8) {
            out.log(Level.INFO, " ", (Throwable)var8);
         }
      }
   }

   public static JSONArray loadCustomerExtResourceFile(Locale locale) throws Exception {
      JSONArray result = new JSONArray();

      for (int i = 0; i < totalResourceFile; i++) {
         String extPath = getCustomerExtPath(resourceFilePath.optString(i, null));
         if (isFileExist(locale, extPath)) {
            Properties props = new Properties();
            extPath = extPath + "_" + locale + ".properties";

            try {
               FileReader in = new FileReader(extPath);
               props.load(in);

               for (Object k : props.keySet()) {
                  String key = (String)k;
                  String value = props.getProperty(key);
                  JSONObject obj = new JSONObject();
                  obj.put("KEY", key);
                  obj.put("VALUE", value);
                  obj.put("PATH", resourceFilePath.optString(i, null));
                  result.put(obj);
               }

               in.close();
            } catch (Exception var12) {
               out.log(Level.INFO, " ", (Throwable)var12);
            }
         }
      }

      return result;
   }

   public static String getParentValue(Locale locale, String key, String baseName) throws Exception {
      String value = null;
      I18N i18n = new I18N();
      String propType = resourceFileType.optString(baseName);
      ADSResourceBundle rb = i18n.getBundle(locale, propType);
      return rb.getParentValue(key) != null && rb.getParentValue(key) != key ? rb.getParentValue(key) : rb.getString(key);
   }

   public static String getParentValueIfExist(Locale locale, String key, String baseName) throws Exception {
      String value = null;
      I18N i18n = new I18N();
      String propType = resourceFileType.optString(baseName);
      ADSResourceBundle rb = i18n.getBundle(locale, propType);
      if (rb.isParentContainsKey(key)) {
         value = rb.getParentValue(key) != null && rb.getParentValue(key) != key ? rb.getParentValue(key) : rb.getString(key);
      }

      return value;
   }

   public static String getCustomerExtPath(String basePath) {
      String extPath = null;

      try {
         String propType = resourceFileType.optString(basePath);
         extPath = I18NUtil.getCustomerExtendedBN(propType);
         if (!SecurityFileUtil.isFilePathMatched(
            System.getProperty("server.home") + File.separator + "resources" + File.separator + extPath,
            System.getProperty("server.home") + File.separator + "resources"
         )) {
            throw BaseStatusCode.getBaseStatusCode(7434);
         }

         extPath = System.getProperty("server.home") + File.separator + "resources" + File.separator + extPath;
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception while getting customer extended path: ", (Throwable)var3);
      }

      return extPath;
   }

   public static int getSelectedLanguage(HttpServletRequest request) {
      Locale defaultLocale = I18NUtil.getDefaultLocale();
      int languageId = 1;
      int i = 0;

      try {
         Locale locale = request.getLocale();
         DataObject dO = DataAccess.get("ADSLOCALEDETAILS", (Criteria)null);

         for (Iterator it = dO.getRows("ADSLOCALEDETAILS"); it.hasNext(); i++) {
            Row r = (Row)it.next();
            String language = (String)r.get("LANGUAGE");
            String country = (String)r.get("COUNTRY");
            if (!language.equals("--") && !country.equals("--")) {
               Locale localeTemp = new Locale(language, country);
               if (locale.equals(localeTemp) || locale.getLanguage().toString().equals(language)) {
                  languageId = i;
                  break;
               }

               if (defaultLocale.equals(localeTemp)) {
                  languageId = i;
               }
            }
         }
      } catch (Exception var11) {
         out.log(Level.INFO, " ", (Throwable)var11);
      }

      return languageId;
   }
}
