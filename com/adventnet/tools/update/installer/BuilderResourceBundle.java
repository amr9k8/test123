package com.adventnet.tools.update.installer;

import java.applet.Applet;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.net.URL;
import java.util.MissingResourceException;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

public class BuilderResourceBundle {
   ResourceBundle localBundle = null;
   ResourceBundle parentBundle = null;
   String key;

   public BuilderResourceBundle(ResourceBundle bundle) {
      if (bundle != null) {
         this.localBundle = bundle;
      }
   }

   public BuilderResourceBundle(String directory, String localfileArg, String localeArg, String parentClassArg, Applet appletArg) {
      this.key = directory + ":" + localfileArg + ":" + localeArg + ":" + parentClassArg;
      String resourceFile = "";
      if (directory != null) {
         localfileArg = directory + "/" + localfileArg;
      }

      if (localfileArg != null && !localfileArg.trim().isEmpty()) {
         localfileArg = localfileArg.endsWith(".properties") ? localfileArg.substring(0, localfileArg.lastIndexOf(".properties")) : localfileArg;
      }

      if (localeArg != null && localfileArg != null) {
         resourceFile = localfileArg.endsWith("_" + localeArg) ? localfileArg + ".properties" : localfileArg + "_" + localeArg + ".properties";
         this.localBundle = this.getPropertyResourceBundle(resourceFile, appletArg);
      }

      if (this.localBundle == null) {
         resourceFile = localfileArg + ".properties";
         this.localBundle = this.getPropertyResourceBundle(resourceFile, appletArg);
      }

      if (parentClassArg != null) {
         Object bundleObj = null;

         try {
            Class parentBundleClass = Class.forName(parentClassArg);
            if (appletArg != null) {
               try {
                  Constructor appletConstructor = parentBundleClass.getConstructor(Applet.class);
                  bundleObj = appletConstructor.newInstance(appletArg);
               } catch (NoSuchMethodException var10) {
                  bundleObj = parentBundleClass.newInstance();
               }
            }

            if (bundleObj != null) {
               this.parentBundle = (ResourceBundle)bundleObj;
            }
         } catch (Throwable var11) {
            ConsoleOut.println(
               "Unable to create an instance of parent class : "
                  + parentClassArg
                  + ". "
                  + var11.getClass().getName()
                  + " occured.Message :"
                  + var11.getMessage()
            );
         }
      }
   }

   public String getIdKey() {
      return this.key;
   }

   public String getString(String key) {
      String finalValue = null;
      if (this.localBundle != null) {
         try {
            finalValue = this.localBundle.getString(key);
         } catch (MissingResourceException var5) {
         }
      }

      if ((finalValue == null || finalValue.equals("")) && this.parentBundle != null) {
         try {
            finalValue = this.parentBundle.getString(key);
         } catch (MissingResourceException var4) {
            ConsoleOut.println("MissingResourceException in parent for key :" + key + ".Reason : " + var4.getMessage());
         }
      }

      if (finalValue == null || finalValue.equals("")) {
         finalValue = key;
      }

      return finalValue;
   }

   private PropertyResourceBundle getPropertyResourceBundle(URL url) {
      PropertyResourceBundle propResourceBundle = null;
      InputStream is = null;

      PropertyResourceBundle ioe;
      try {
         if (url == null) {
            return propResourceBundle;
         }

         is = url.openStream();
         propResourceBundle = new PropertyResourceBundle(is);
         ioe = propResourceBundle;
      } catch (Exception var15) {
         return propResourceBundle;
      } finally {
         if (is != null) {
            try {
               is.close();
            } catch (IOException var14) {
            }
         }
      }

      return ioe;
   }

   private PropertyResourceBundle getPropertyResourceBundle(String localfileArg, Applet appletArg) {
      PropertyResourceBundle propResourceBundle = null;
      URL url = null;
      url = Utility.getURLFromGetResource("/" + localfileArg);
      propResourceBundle = this.getPropertyResourceBundle(url);
      if (propResourceBundle == null && appletArg == null) {
         url = Utility.getURLFromAbsolutePath(localfileArg);
         propResourceBundle = this.getPropertyResourceBundle(url);
      }

      if (appletArg != null) {
         if (propResourceBundle == null) {
            url = Utility.getURLFromDocumentBase(localfileArg, appletArg);
            propResourceBundle = this.getPropertyResourceBundle(url);
         }

         if (propResourceBundle == null) {
            url = Utility.getURLFromCodeBase(localfileArg, appletArg);
            propResourceBundle = this.getPropertyResourceBundle(url);
         }

         if (propResourceBundle == null) {
            url = Utility.getURLFromWebServerBase(localfileArg, appletArg);
            propResourceBundle = this.getPropertyResourceBundle(url);
         }
      }

      return propResourceBundle;
   }
}
