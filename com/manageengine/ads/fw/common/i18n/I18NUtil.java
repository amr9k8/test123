package com.manageengine.ads.fw.common.i18n;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.product.ProductAdapter;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Iterator;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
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

public class I18NUtil {
   public static final String ADSUSERVSLOCALE = "ADSUserVsLocale";
   public static final String ADSLOCALEDETAILS = "ADSLocaleDetails";
   public static final String USER_ID = "USER_ID";
   public static final String LOCALE_ID = "LOCALE_ID";
   public static final String LANGUAGE = "LANGUAGE";
   public static final String COUNTRY = "COUNTRY";
   public static final String DISPLAY_NAME = "DISPLAY_NAME";
   public static ConcurrentHashMap<String, JSONObject> typeVsBaseName = new ConcurrentHashMap<>();
   public static DataObject supportedLocales = new WritableDataObject();
   public static final String CONFIG_FILE = "i18n-config.xml";
   private static final Logger LOGGER = Logger.getLogger(I18NUtil.class.getName());

   public static void setUserLocale(Long userId, Long localeId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSUserVsLocale", "USER_ID"), userId, 0);
         DataObject dO = DBHandler.getPersistenceObject().get("ADSUserVsLocale", c);
         dO.deleteRows("ADSUserVsLocale", c);
         Row r = new Row("ADSUserVsLocale");
         r.set("USER_ID", userId);
         r.set("LOCALE_ID", localeId);
         dO.addRow(r);
         DBHandler.getPersistenceObject().update(dO);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while setting user locale ", (Throwable)var5);
      }
   }

   public static Long getLocaleId(Long userId) {
      Long localeId = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSUserVsLocale", "USER_ID"), userId, 0);
         DataObject dO = DBHandler.getPersistenceObject().get("ADSUserVsLocale", c);
         if (!dO.isEmpty()) {
            Row r = dO.getFirstRow("ADSUserVsLocale");
            localeId = (Long)r.get("LOCALE_ID");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getLocaleId: {0}", var5.getMessage());
      }

      return localeId;
   }

   public static Locale getDefaultLocale() {
      try {
         Long userId = UserHandler.getUserId();
         return UserHandler.getUserAdapter().getLocale(userId);
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception in getDefaultLocale:", (Throwable)var1);
         return getLocale((Long)null);
      }
   }

   public static Locale getLocale(Long localeId) {
      Locale locale = new Locale("en", "US");

      try {
         if (localeId != null) {
            Criteria c = new Criteria(Column.getColumn("ADSLocaleDetails", "LOCALE_ID"), localeId, 0);
            DataObject dO = DBHandler.getPersistenceObject().get("ADSLocaleDetails", c);
            if (!dO.isEmpty()) {
               Row r = dO.getFirstRow("ADSLocaleDetails");
               String language = (String)r.get("LANGUAGE");
               String country = (String)r.get("COUNTRY");
               if ("--".equalsIgnoreCase(language)) {
                  locale = Locale.getDefault();
               } else {
                  locale = country != null ? new Locale(language, country) : new Locale(language);
               }
            }
         } else {
            ProductAdapter adapter = (ProductAdapter)ObjectFactory.getInstance().getImpl("PRODUCT_ADAPTER");
            Locale defaultLocale = null;
            if (adapter != null) {
               defaultLocale = adapter.getDefaultLocale(true);
            }

            locale = defaultLocale != null ? defaultLocale : Locale.getDefault();
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, " Exception in getLocale {0}", var7.getMessage());
      }

      return locale;
   }

   public static Locale getLocale(Long localeId, Locale browserLocale) {
      Locale locale = new Locale("en", "US");

      try {
         if (localeId != null) {
            Criteria c = new Criteria(Column.getColumn("ADSLocaleDetails", "LOCALE_ID"), localeId, 0);
            DataObject dO = DBHandler.getPersistenceObject().get("ADSLocaleDetails", c);
            if (!dO.isEmpty()) {
               Row r = dO.getFirstRow("ADSLocaleDetails");
               String language = (String)r.get("LANGUAGE");
               String country = (String)r.get("COUNTRY");
               if ("--".equalsIgnoreCase(language)) {
                  locale = browserLocale;
               } else {
                  locale = country != null ? new Locale(language, country) : new Locale(language);
               }
            }
         } else {
            ProductAdapter adapter = (ProductAdapter)ObjectFactory.getInstance().getImpl("PRODUCT_ADAPTER");
            Locale defaultLocale = null;
            if (adapter != null) {
               defaultLocale = adapter.getDefaultLocale(true);
            }

            locale = defaultLocale != null ? defaultLocale : Locale.getDefault();
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, " Exception in getLocale {0}", var8.getMessage());
      }

      return locale;
   }

   public static Locale getLocale(HttpServletRequest request) {
      Locale locale;
      try {
         locale = UserHandler.getLocale(request);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in getLocale(HttpRequest) : {0}", var3.getMessage());
         locale = getDefaultLocale();
      }

      return locale;
   }

   public static void initializeSupportedLocales() throws DataAccessException {
      if (supportedLocales.size("ADSLocaleDetails") <= 0) {
         synchronized (supportedLocales) {
            if (supportedLocales.size("ADSLocaleDetails") <= 0) {
               DataObject dataObject = DBHandler.getPersistence("DEFAULT_DATASPACE").get("ADSLocaleDetails", (Criteria)null);
               Iterator<Row> iterator = dataObject.getRows("ADSLocaleDetails");

               while (iterator.hasNext()) {
                  Row row = iterator.next();
                  Row newRow = new Row("ADSLocaleDetails");
                  newRow.set("LANGUAGE", row.get("LANGUAGE"));
                  newRow.set("COUNTRY", row.get("COUNTRY"));
                  newRow.set("DISPLAY_NAME", row.get("DISPLAY_NAME"));
                  supportedLocales.addRow(newRow);
               }

               LOGGER.log(Level.INFO, "Initialized supported Locales {0}", new Object[]{supportedLocales});
            }
         }
      }
   }

   public static DataObject getSupportedLocales() throws DataAccessException {
      initializeSupportedLocales();
      return supportedLocales;
   }

   public static JSONArray getLocaleSettings() throws Exception {
      JSONArray localeSettings = new JSONArray();

      try {
         DataObject dO = DBHandler.getPersistenceObject().get("ADSLocaleDetails", (Criteria)null);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSLocaleDetails");

            while (it.hasNext()) {
               JSONObject labelList = new JSONObject();
               Row row = (Row)it.next();

               for (String col : row.getColumns()) {
                  if (row.get(col) != null) {
                     labelList.put(col, row.get(col));
                  }
               }

               localeSettings.put(labelList);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting user locale: ", (Throwable)var8);
      }

      return localeSettings;
   }

   public static String getDisplayName(Locale locale) {
      new Locale("en", "US");

      try {
         initializeSupportedLocales();
         Iterator it = supportedLocales.getRows("ADSLocaleDetails");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            String dblanguage = (String)row.get("LANGUAGE");
            String dbcountry = (String)row.get("COUNTRY");
            Locale localeDb;
            if (locale.getCountry() != null && dbcountry != null) {
               localeDb = new Locale(dblanguage, dbcountry);
            } else {
               localeDb = new Locale(dblanguage);
               locale = new Locale(locale.getLanguage());
            }

            if (localeDb.equals(locale)) {
               return (String)row.get("DISPLAY_NAME");
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting display name: ", (Throwable)var6);
      }

      return null;
   }

   public static Locale getLocale(String localeString) {
      Locale locale = new Locale("en", "US");

      try {
         if (localeString != null) {
            String[] localeParams = localeString.split("_");
            if (localeParams.length == 1) {
               locale = new Locale(localeString);
            } else if (localeParams.length == 2) {
               locale = new Locale(localeParams[0], localeParams[1]);
            } else {
               locale = new Locale(localeParams[0], localeParams[1], localeParams[2]);
            }
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting locale", (Throwable)var3);
      }

      return locale;
   }

   public static Locale getProductLocale() {
      Locale locale = new Locale("en", "US");

      try {
         ProductAdapter adapter = (ProductAdapter)ObjectFactory.getInstance().getImpl("PRODUCT_ADAPTER");
         if (adapter != null) {
            Locale tempLocale = adapter.getDefaultLocale(true);
            if (tempLocale != null) {
               locale = tempLocale;
            }
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting product locale", (Throwable)var3);
      }

      return locale;
   }

   public static Locale getLocalizedSystemLocale() {
      Locale locale = Locale.getDefault();

      try {
         ProductAdapter adapter = (ProductAdapter)ObjectFactory.getInstance().getImpl("PRODUCT_ADAPTER");
         if (adapter != null) {
            Locale tempLocale = adapter.getDefaultLocale(false);
            if (tempLocale != null) {
               locale = tempLocale;
            }
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting localized System locale", (Throwable)var3);
      }

      return locale;
   }

   public static boolean propFileExists(String baseName, Locale locale) {
      boolean fileExists = false;

      try {
         locale = getSupportedLocale(locale);
         fileExists = new File(System.getProperty("server.home") + File.separator + "resources" + File.separator + baseName + "_" + locale + ".properties")
            .exists();
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception during property file existence check: ", (Throwable)var4);
      }

      return fileExists;
   }

   public static boolean isResourceBundleExist(Locale locale) {
      try {
         DataObject dO = DBHandler.getPersistenceObject().get("ADSLOCALEDETAILS", (Criteria)null);
         Iterator it = dO.getRows("ADSLOCALEDETAILS");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String language = (String)r.get("LANGUAGE");
            String country = (String)r.get("COUNTRY");
            if (!language.equals("--") && !country.equals("--")) {
               Locale localeTemp = new Locale(language, country);
               if (locale.equals(localeTemp)) {
                  return true;
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while checking resource bundle existence: ", (Throwable)var7);
      }

      return false;
   }

   public static Locale getSupportedLocale(Locale locale) {
      try {
         initializeSupportedLocales();
         Criteria languageCriteria = new Criteria(Column.getColumn("ADSLocaleDetails", "LANGUAGE"), locale.getLanguage(), 0, false);
         Iterator iterator = supportedLocales.getRows(
            "ADSLocaleDetails", new Criteria(Column.getColumn("ADSLocaleDetails", "LANGUAGE"), locale.getLanguage(), 0, false)
         );
         if (iterator.hasNext()) {
            Row r = null;
            if (!"".equals(locale.getCountry())) {
               r = supportedLocales.getRow(
                  "ADSLocaleDetails", languageCriteria.and(new Criteria(Column.getColumn("ADSLocaleDetails", "COUNTRY"), locale.getCountry(), 0, false))
               );
            }

            if (r == null) {
               r = (Row)iterator.next();
            }

            String language = (String)r.get("LANGUAGE");
            String country = (String)r.get("COUNTRY");
            if (country != null && !country.equals("")) {
               locale = new Locale(language, country);
            } else {
               locale = new Locale(language);
            }
         } else {
            locale = getProductLocale();
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting supported locale: ", (Throwable)var6);
      }

      return locale;
   }

   public static ADSResourceBundle getCustomBundle(ADSResourceBundle rb, String propType, Locale locale) {
      try {
         locale = locale != null ? locale : (rb != null ? rb.getLocale() : getDefaultLocale());
         JSONObject typeProperties = parseConfigXML(propType);
         if (typeProperties.has("SUB_TYPES")) {
            typeProperties = typeProperties.getJSONObject("SUB_TYPES");
            Iterator iter = typeProperties.keys();

            while (iter.hasNext()) {
               String key = (String)iter.next();
               JSONObject subProperties = typeProperties.getJSONObject(key);
               subProperties.put("TYPE", key);
               rb = loadCustomBundle(rb, subProperties, locale);
            }
         } else {
            typeProperties.put("TYPE", propType);
            rb = loadCustomBundle(rb, typeProperties, locale);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while generating custom bundle:", (Throwable)var7);
      }

      return rb;
   }

   public static ADSResourceBundle loadCustomBundle(ADSResourceBundle rb, JSONObject typeProperties, Locale locale) {
      try {
         for (int j = typeProperties.length(); j >= 1; j--) {
            if (typeProperties.has(String.valueOf(j))) {
               String baseName = typeProperties.optString(String.valueOf(j), null);
               if (propFileExists(baseName, locale)) {
                  rb = new ADSResourceBundle(
                     baseName,
                     locale,
                     new URLClassLoader(new URL[]{new File(System.getProperty("server.home") + File.separator + "resources").toURI().toURL()}),
                     getDefaultLocale(),
                     rb
                  );
               } else if (propFileExists(baseName, Locale.US)) {
                  rb = new ADSResourceBundle(
                     baseName,
                     Locale.US,
                     new URLClassLoader(new URL[]{new File(System.getProperty("server.home") + File.separator + "resources").toURI().toURL()}),
                     getDefaultLocale(),
                     rb
                  );
               }
            }
         }

         String propType = typeProperties.optString("TYPE", null);
         String customerExtBN = typeProperties.optString("CUSTOMER_BASE_NAME", getCustomerExtendedBN(propType));
         if (propFileExists(customerExtBN, locale)) {
            rb = new ADSResourceBundle(customerExtBN, locale, getDefaultLocale(), rb);
         }

         I18NBundleAdapter bundleAdapter = (I18NBundleAdapter)ObjectFactory.getInstance().getImpl("I18N_BUNDLE_ADAPTER");
         if (bundleAdapter != null) {
            rb = bundleAdapter.getAdditionalBundles(rb, locale);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while loading custombundle: ", (Throwable)var6);
      }

      return rb;
   }

   public static boolean hasCustomBundle(String propType) {
      try {
         JSONObject json = parseConfigXML(propType);
         if (json.length() != 0) {
            return true;
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while checking custom bundle availability: ", (Throwable)var2);
      }

      return false;
   }

   public static String getCustomerExtendedBN(String type) {
      String baseName = null;

      try {
         JSONObject json = parseConfigXML(type);
         baseName = json.optString("CUSTOMER_BASE_NAME");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting customer properties baseName: ", (Throwable)var3);
      }

      return baseName;
   }

   public static JSONObject parseConfigXML(String propType) {
      String xmlFilePath = System.getProperty("server.home") + File.separator + "conf" + File.separator + "i18n-config.xml";
      return typeVsBaseName.computeIfAbsent(propType, typeProperty -> {
         JSONObject typeProperties = new JSONObject();

         try {
            File fXmlFile = new File(xmlFilePath);
            if (!fXmlFile.exists()) {
               LOGGER.log(Level.FINE, "File i18n-config.xml does not exist");
               return typeProperties;
            }

            DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
            DocumentBuilder dBuilder = dbFactory.newDocumentBuilder();
            Document doc = dBuilder.parse(fXmlFile);
            doc.getDocumentElement().normalize();
            NodeList translationTag = doc.getElementsByTagName("resourcebundle");
            if (translationTag.getLength() <= 0) {
               LOGGER.log(Level.INFO, "resourcebundle not configured in i18n-config.xml");
               return typeProperties;
            }

            Node translationNode = translationTag.item(0);
            NodeList nList = ((Element)translationNode).getElementsByTagName("properties");

            for (int temp = 0; temp < nList.getLength(); temp++) {
               Node nNode = nList.item(temp);
               if (nNode.getAttributes().getNamedItem("type").getNodeValue().equals(propType)) {
                  NodeList subNodes = ((Element)nNode).getElementsByTagName("subtype");
                  if (subNodes.getLength() > 0) {
                     JSONObject subProperties = new JSONObject();

                     for (int j = 0; j < subNodes.getLength(); j++) {
                        String type = subNodes.item(j).getTextContent();
                        subProperties.put(type, parseConfigXML(type));
                     }

                     typeProperties.put("SUB_TYPES", subProperties);
                     return typeProperties;
                  }

                  NodeList baseNodes = ((Element)nNode).getElementsByTagName("basename");

                  for (int i = 0; i < baseNodes.getLength(); i++) {
                     Node baseNode = baseNodes.item(i);
                     String baseName = baseNode.getAttributes().getNamedItem("path").getNodeValue();
                     String priority = baseNode.getAttributes().getNamedItem("priority").getNodeValue();
                     typeProperties.put(priority, baseName);
                  }

                  NodeList custNode = ((Element)nNode).getElementsByTagName("customer-extended");
                  if (custNode.getLength() > 0) {
                     String customerExtendedBN = custNode.item(0).getTextContent();
                     typeProperties.put("CUSTOMER_BASE_NAME", customerExtendedBN);
                  }
               }
            }
         } catch (Exception var19) {
            LOGGER.log(Level.SEVERE, "Exception while parsing i18n-config.xml for type:" + propType, (Throwable)var19);
         }

         return typeProperties;
      });
   }

   public static String getMessage(String key, String... params) {
      String value;
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         value = rb.handleGetObject(key, params);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting I18N Message", (Throwable)var5);
         value = key;
      }

      return value;
   }
}
